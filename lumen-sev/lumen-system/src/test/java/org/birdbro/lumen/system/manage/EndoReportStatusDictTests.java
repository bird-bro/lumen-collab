package org.birdbro.lumen.system.manage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V74 one-level 1033 vocabulary and dormant-audit-row guard.
 *
 * @author birdbro
 */
class EndoReportStatusDictTests extends AuthIntegrationTestBase {

    private static final List<String> LIVE_CHAIN = List.of(
            "待诊断", "诊断中", "已审核", "已打印", "已取消");
    private static final List<String> LIVE_TAGS = List.of(
            "blue", "amber", "green", "green", "gray");
    private static final String[] DORMANT_CODES = {"103303", "103304", "103305", "103308"};

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void oneLevelChainIsCompleteAndLive() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT code, value, tag, sort, enable FROM public.dict_detail "
                + "WHERE ca_id = 1033 AND enable = 1 ORDER BY sort, id");
        assertEquals(LIVE_CHAIN.size(), rows.size(), "1033 carries only the one-level chain");
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            assertEquals(List.of(103301, 103302, 103306, 103307, 103309).get(i),
                    ((Number) row.get("code")).intValue(),
                    "the chain code order must stay stable: " + row);
            assertEquals(LIVE_CHAIN.get(i), row.get("value"), "the chain label: " + row);
            assertEquals(LIVE_TAGS.get(i), row.get("tag"), "the chain tag: " + row);
        }
    }

    @Test
    void dormantAuditRowsStayDormant() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT code, value, enable FROM public.dict_detail WHERE ca_id = 1033 "
                + "AND code IN (103303, 103304, 103305, 103308) ORDER BY code");
        assertEquals(DORMANT_CODES.length, rows.size(), "the audit rows are preserved");
        for (Map<String, Object> row : rows) {
            assertEquals(0, ((Number) row.get("enable")).intValue(),
                    "the dormant audit row must stay disabled: " + row);
        }
    }

    @Test
    void v74ReRunsAsARowCountNoOp() throws Exception {
        List<Map<String, Object>> before = dictState();
        for (String sql : migrationStatements("/db/migration/V74__endo_report_status_one_level.sql")) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
        assertEquals(before, dictState(), "re-running V74 must not add or change dict rows");
    }

    @Test
    void flywayRecordsV74() {
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.flyway_schema_history WHERE version = '74'",
                Integer.class);
        assertEquals(1, rows.intValue(), "the system ledger records V74");
    }

    private List<Map<String, Object>> dictState() {
        return jdbcTemplate.queryForList(
                "SELECT id, code, value, tag, sort, enable FROM public.dict_detail "
                + "WHERE ca_id = 1033 ORDER BY id");
    }

    private static List<String> migrationStatements(String classPathFile) {
        try {
            String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                    .readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            StringBuilder stripped = new StringBuilder();
            for (String line : raw.split("\n", -1)) {
                if (!line.trim().startsWith("--")) stripped.append(line).append('\n');
            }
            return java.util.Arrays.stream(stripped.toString().split(";"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(classPathFile + " must stay on classpath", e);
        }
    }

    private static Connection openMigrationConnection() throws SQLException {
        AuthTestEnv env = AuthTestEnv.load();
        Map<String, String> required = env.require(AuthTestEnv.PG_HOST, AuthTestEnv.PG_PORT,
                AuthTestEnv.PG_USER, AuthTestEnv.PG_PASSWORD);
        String database = env.optional(AuthTestEnv.DB, AuthTestEnv.DEFAULT_DB);
        return DriverManager.getConnection("jdbc:postgresql://"
                + required.get(AuthTestEnv.PG_HOST) + ":" + required.get(AuthTestEnv.PG_PORT)
                + "/" + database + "?currentSchema=system,public",
                required.get(AuthTestEnv.PG_USER), required.get(AuthTestEnv.PG_PASSWORD));
    }
}
