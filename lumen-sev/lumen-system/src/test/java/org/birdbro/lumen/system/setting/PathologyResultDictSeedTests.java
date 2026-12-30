package org.birdbro.lumen.system.setting;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the converted pathology result catalogues and their replay-safe seed state.
 *
 * @author birdbro
 */
class PathologyResultDictSeedTests extends SettingIntegrationTestBase {

    private static final String MIGRATION = "/db/migration/V84__pathology_result_dict.sql";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void resultCataloguesConvertToStoredTokensAndLabels() {
        assertEquals(1, catalogueCount(1036, "感染筛查定性"),
                "screens stay on the V78 catalogue id 1036");
        assertEquals(1, catalogueCount(1037, "幽门螺杆菌定性"),
                "HP stays on the V78 catalogue id 1037");
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_catal WHERE id IN (1039, 1040)",
                Integer.class).intValue(), "the aborted catalogue band is absent");
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id IN (1039, 1040)",
                Integer.class).intValue(), "the aborted detail band is absent");

        assertEquals(List.of(1037001, 1037002, 1037003),
                ids(1037), "HP detail ids are unchanged");
        assertEquals(List.of(103701, 103702, 103703),
                codes(1037), "HP detail codes are unchanged");
        assertEquals(List.of("NEGATIVE", "POSITIVE", "NOT_TESTED"),
                values(1037), "HP stores stable enum-style tokens");
        assertEquals(List.of("阴性", "阳性", "未测"),
                tags(1037), "HP carries Chinese labels after conversion");

        assertEquals(List.of(1036001, 1036002, 1036003),
                ids(1036), "screen detail ids are unchanged");
        assertEquals(List.of(103601, 103602, 103603),
                codes(1036), "screen detail codes are unchanged");
        assertEquals(List.of("NEGATIVE", "POSITIVE", "NOT_CHECKED"),
                values(1036), "screens store stable enum-style tokens");
        assertEquals(List.of("阴性", "阳性", "未查"),
                tags(1036), "screens carry Chinese labels after conversion");

        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail "
                        + "WHERE ca_id IN (1036, 1037) "
                        + "AND (enable <> 1 OR deleted <> 0 OR tag IS NULL OR tag = '')",
                Integer.class).intValue(), "every converted result row is live and labelled");
    }

    @Test
    void seedReRunsAsARowCountNoOp() throws Exception {
        List<Map<String, Object>> beforeCatalogues = catalogueState();
        List<Map<String, Object>> beforeDetails = detailState();

        for (String sql : migrationStatements(MIGRATION)) {
            jdbcTemplate.execute(sql);
        }

        assertEquals(beforeCatalogues, catalogueState(), "the catalogue replay changes no row");
        assertEquals(beforeDetails, detailState(), "the detail replay changes no row");
    }

    private int catalogueCount(int id, String name) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_catal WHERE id = ? AND name = ? "
                        + "AND enable = 1 AND deleted = 0",
                Integer.class, id, name).intValue();
    }

    private List<Integer> ids(int caId) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM public.dict_detail WHERE ca_id = ? AND deleted = 0 ORDER BY id",
                Integer.class, caId);
    }

    private List<Integer> codes(int caId) {
        return jdbcTemplate.queryForList(
                "SELECT code FROM public.dict_detail WHERE ca_id = ? AND deleted = 0 ORDER BY id",
                Integer.class, caId);
    }

    private List<String> values(int caId) {
        return jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = ? AND deleted = 0 ORDER BY id",
                String.class, caId);
    }

    private List<String> tags(int caId) {
        return jdbcTemplate.queryForList(
                "SELECT COALESCE(tag, '') FROM public.dict_detail WHERE ca_id = ? AND deleted = 0 ORDER BY id",
                String.class, caId);
    }

    private List<Map<String, Object>> catalogueState() {
        return jdbcTemplate.queryForList(
                "SELECT id, name, enable, sort, remark, deleted FROM public.dict_catal "
                        + "WHERE id IN (1036, 1037, 1039, 1040) ORDER BY id");
    }

    private List<Map<String, Object>> detailState() {
        return jdbcTemplate.queryForList(
                "SELECT id, ca_id, code, value, sort, enable, tag, deleted "
                        + "FROM public.dict_detail WHERE ca_id IN (1036, 1037, 1039, 1040) "
                        + "ORDER BY ca_id, id");
    }

    private static List<String> migrationStatements(String classPathFile) throws Exception {
        String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                .readAllBytes(), StandardCharsets.UTF_8);
        StringBuilder stripped = new StringBuilder();
        for (String line : raw.split("\n", -1)) {
            if (!line.trim().startsWith("--")) {
                stripped.append(line).append('\n');
            }
        }
        return java.util.Arrays.stream(stripped.toString().split(";"))
                .map(String::trim).filter(sql -> !sql.isEmpty())
                .collect(java.util.stream.Collectors.toList());
    }
}
