package org.birdbro.lumen.system.setting;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.birdbro.common.core.pojo.user.UserLogin;
import org.birdbro.common.core.pojo.user.UserSign;
import org.birdbro.framework.security.TokenService;

/**
 * Abstract base for lumen-setting integration tests against the TEAM TEST SERVER (the
 * same externally provisioned PostgreSQL + Redis lumen-system's suites use - NO
 * Testcontainers). Clone of the {@code AuthIntegrationTestBase} pattern, narrowed to
 * what the setting service actually exercises:
 *
 * <ol>
 *   <li>resolves the {@code AUTH_TEST_*} connection variables from the gitignored
 *       {@code lumen-sev/.env-test.local} (see {@link SettingTestEnv}) - missing
 *       variables fail the context EXPLICITLY, never a silent skip;</li>
 *   <li>bootstraps the server at most once per JVM: {@code CREATE DATABASE} guarded by
 *       a {@code pg_database} existence check, then {@code CREATE SCHEMA IF NOT EXISTS
 *       system} ({@link SettingTestServerBootstrap}) - since the 2026-11-13 merge
 *       ruling the exam-setting tables live in the shared {@code system} schema under
 *       the ONE service Flyway ledger, exactly as {@code AuthIntegrationTestBase}
 *       targets;</li>
 *   <li>injects the application datasource ({@code currentSchema=system,public}),
 *       Redis, and Flyway properties via {@code @DynamicPropertySource} - Flyway
 *       executes the module's migrations against the real database.</li>
 * </ol>
 *
 * <p><b>Authentication is MINTED, not logged in:</b> this service issues no tokens (the
 * JWT issuer is lumen-system), so suites call {@link #mintToken} - a real
 * {@link TokenService#createToken(UserLogin)} against the test server's Redis - and
 * send the returned JWT as {@code Authorization: Bearer <jwt>}. The minted session
 * carries {@link #RUN_UID} + a run-scoped name, so the {@code UserHeaderBridgeFilter}
 * derives audit identities ({@code create_by}) from the session exactly as production
 * would; no {@code user_info} row is created and the system schema stays untouched.
 * Permissions come straight from the minted {@link UserLogin#getAuthorities()} - a
 * suite pins a perm by minting WITH it, and exercises a refusal by minting WITHOUT it
 * (the {@code hasAuthority} chain sees the same shapes production does).</p>
 *
 * <p>Shared-database hygiene (user rulings 2026-11-05 / 2026-11-07): suites hard-delete
 * their own fixtures inline; {@link #sweepSettingResidue} (@@AfterAll) is the SAFETY NET
 * - one JDBC transaction that PHYSICALLY deletes every live or soft-deleted fixture row
 * matching the {@link #EXAM_GROUP_NAME_PREFIXES} / {@link #EXAM_BODY_CODE_PREFIXES} /
 * {@link #EXAM_METHOD_CODE_PREFIXES} / {@link #EXAM_ITEM_CODE_PREFIXES} /
 * {@link #REP_TEMP_NAME_PREFIXES} families (bindings before owners). REAL catalog rows
 * must NEVER take these prefixes. New fixture families register their prefix HERE.</p>
 *
 * @author birdbro
 */
// Boot discovers the @SpringBootConfiguration by walking UP from the test package
// one DIRECT-package level at a time (the AnnotatedClassFinder scan pattern is
// "*.class" - non-recursive, 2.5.15): from org.birdbro.lumen.system.setting the walk
// hits org.birdbro.lumen.system, where SystemApplication sits - so this class needs
// NO explicit classes= pin. INVARIANT: the shell must sit EXACTLY at an ancestor
// package of every domain test package (org.birdbro.lumen.system for the
// system.{manage,search,setting} mirrors, 2026-12-03 package alignment); a shell at
// a SIBLING subtree breaks hosted-domain suites at discovery.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class SettingIntegrationTestBase {

    /**
     * Run-scoped identity minted into every session: a synthetic uid in a dedicated
     * band (990000+) that real users never reach, stable for the whole JVM so audit
     * assertions can compare against it.
     */
    public static final Integer RUN_UID = 990000 + (int) (System.currentTimeMillis() % 100000);

    /** Run-scoped display name the bridge puts into {@code UserHeader.name}. */
    public static final String RUN_NAME = "it-setting run fixture";

    /** Header name every authenticated call carries. */
    public static final String AUTH_HEADER = "Authorization";

    // ===================== fixture namespaces (sweep-targetable) =====================

    /**
     * Fixture body-group NAMES (exam-setting suites - the group table carries no code
     * column, the NAME is the operational key). REAL groups must NEVER take these.
     */
    public static final String[] EXAM_GROUP_NAME_PREFIXES = { "ut组_" };

    /** Fixture body codes (exam-setting suites). REAL bodies must NEVER take these. */
    public static final String[] EXAM_BODY_CODE_PREFIXES = { "ut_exb_" };

    /** Fixture method codes (exam-setting suites). REAL methods must NEVER take these. */
    public static final String[] EXAM_METHOD_CODE_PREFIXES = { "ut_exm_" };

    /** Fixture item codes (exam-setting suites). REAL items must NEVER take these. */
    public static final String[] EXAM_ITEM_CODE_PREFIXES = { "ut_exi_" };

    /** Fixture template/folder names (rep_temp has no code column - the name is the key). */
    public static final String[] REP_TEMP_NAME_PREFIXES = { "ut模板目录_", "ut模板_" };

    /**
     * Fixture print-template names (report-print-template batch 1 suites; the
     * bindings table carries no name - swept through their owning template).
     */
    public static final String[] PRINT_TEMPLATE_NAME_PREFIXES = { "ut打印模板_" };

    /**
     * Fixture user_pref rows sweep by the SYNTHETIC uid band (report-print-template
     * task 2.1 suites; the pref table carries no name/code column and its keys are
     * registry-validated, so the uid floor is the family discriminator - real users
     * never reach 990000+, the {@link #RUN_UID} band).
     */
    public static final int USER_PREF_FIXTURE_UID_FLOOR = 990000;

    /**
     * Per-class entry: idempotently ensures the ONE external dependency this domain
     * reads - the dict 1024 modality vocabulary (「设备类型」, the SINGLE modality
     * catalog since the V27 unification) - exists exactly as V27 seeded it. The
     * shared test database is LONG-LIVED and parallel sessions' suites have been
     * observed physically purging dict rows mid-flight (1021/1023/1027 all vanished
     * between runs on 2026-11-12), so every class restores the spec-defined rows
     * ON CONFLICT-guarded (deterministic ids, the V27 values verbatim) before
     * testing - additive no-op when present, spec-true restore when purged. No other
     * platform data is touched.
     *
     * <p><b>Repointed to the id anchor (modality-dict-id-anchor-sev, ruling
     * 2026-11-19):</b> the guard heals the deterministic 1024 band directly - no
     * name resolution, NO retired-catalog creation. The former behavior (self-healing
     * a 「检查类型」 catalog into existence, historically id 1027) kept the
     * name-anchored {@code requireModality} alive on a spec-false catalog while the
     * real one was dead; with validation anchored to 1024 the retired name must stay
     * absent (AuthDeviceRoomSeedTests guards exactly that).</p>
     */
    @org.junit.jupiter.api.BeforeAll
    static void ensureModalityVocabulary() {
        String[] modalities = {"DR", "CT", "MR", "DSA", "US", "ENDO"};
        try (Connection connection = openTestServerConnection();
             Statement statement = connection.createStatement()) {
            // The catalog itself: deterministic id 1024 - ON CONFLICT heals a purged
            // or soft-deleted row back to the spec-true seed shape.
            statement.execute("INSERT INTO public.dict_catal (id, name, enable, "
                    + "sort, remark) VALUES (1024, '设备类型', 1, 99, "
                    + "'设备/检查类型共用模态词表(org-device-room-api,机器值=value模态串,"
                    + "新增模态直接在此维护)') ON CONFLICT (id) DO UPDATE SET "
                    + "enable = 1, deleted = 0");
            // Ensure every modality value exists under the catalog (id = 1024*1000+sort,
            // the V27 deterministic band). DO UPDATE heals drifted rows too: ca_id
            // squatting, a parallel seed once writing the sort value into enable
            // (CT landed enable=2 and the vocabulary check went blind), soft-deletes.
            for (int i = 0; i < modalities.length; i++) {
                statement.execute("INSERT INTO public.dict_detail (id, ca_id, code, "
                        + "value, sort, enable) VALUES (" + (1024 * 1000 + i + 1)
                        + ", 1024, " + (i + 1) + ", '" + modalities[i]
                        + "', " + (i + 1) + ", 1) "
                        + "ON CONFLICT (id) DO UPDATE SET ca_id = 1024, enable = 1, "
                        + "deleted = 0");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("the modality vocabulary guard failed: "
                    + e.getMessage(), e);
        }
    }

    @Autowired
    protected TokenService tokenService;

    /**
     * Registers the test-server properties. Runs during context creation, BEFORE the
     * context refreshes - an unconfigured or unreachable server fails the context right
     * here, with the explicit signal.
     */
    @DynamicPropertySource
    static void teamTestServerProperties(DynamicPropertyRegistry registry) {
        SettingTestEnv env = SettingTestEnv.load();
        Map<String, String> required = env.require(
                SettingTestEnv.PG_HOST, SettingTestEnv.PG_PORT, SettingTestEnv.PG_USER,
                SettingTestEnv.PG_PASSWORD, SettingTestEnv.REDIS_HOST, SettingTestEnv.REDIS_PORT);
        String database = env.optional(SettingTestEnv.DB, SettingTestEnv.DEFAULT_DB);
        String redisPassword = env.optional(SettingTestEnv.REDIS_PASSWORD, null);

        String pgHost = required.get(SettingTestEnv.PG_HOST);
        int pgPort = Integer.parseInt(required.get(SettingTestEnv.PG_PORT).trim());

        SettingTestServerBootstrap.ensureDatabaseAndSchema(pgHost, pgPort,
                required.get(SettingTestEnv.PG_USER), required.get(SettingTestEnv.PG_PASSWORD),
                database);

        // Application datasource: the lumen database through the hosting SYSTEM schema
        // first, then the shared public schema (the design-level dict/log exception) -
        // the SAME shape AuthIntegrationTestBase registers (2026-11-13 merge ruling).
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://" + pgHost + ":"
                + pgPort + "/" + database + "?currentSchema=system,public&tcpKeepAlive=true");
        registry.add("spring.datasource.username", () -> required.get(SettingTestEnv.PG_USER));
        registry.add("spring.datasource.password", () -> required.get(SettingTestEnv.PG_PASSWORD));

        // Redis on the test server: minted sessions land there for real.
        registry.add("spring.redis.host", () -> required.get(SettingTestEnv.REDIS_HOST));
        registry.add("spring.redis.port", () -> required.get(SettingTestEnv.REDIS_PORT));
        if (redisPassword != null) {
            registry.add("spring.redis.password", () -> redisPassword);
        }

        // Flyway migrates the SYSTEM schema of the test server's database - the one
        // service ledger V1..V29 (2026-11-13 merge ruling). Flyway 7.x requires
        // default-schema to be a member of schemas.
        registry.add("spring.flyway.schemas", () -> SettingTestServerBootstrap.SYSTEM_SCHEMA);
        registry.add("spring.flyway.default-schema",
                () -> SettingTestServerBootstrap.SYSTEM_SCHEMA);
        registry.add("spring.flyway.check-location", () -> "false");
    }

    // ===================== minted authentication =====================

    /**
     * Mints a JWT for the run identity carrying EXACTLY the given permissions (the
     * {@code hasAuthority} pins see the same shapes production does). The session lands
     * in the test server's Redis through the real {@link TokenService}; no user row is
     * created anywhere.
     *
     * <p>{@code createToken} resolves request-scoped state ({@code ServletUtils} for
     * the User-Agent block), so minting binds a {@code MockHttpServletRequest} to the
     * test thread first - the minted session's agent block is then exactly what a real
     * login would store.</p>
     */
    protected String mintToken(String... permissions) {
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "setting-integration-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        Set<String> perms = new LinkedHashSet<>();
        for (String permission : permissions) {
            perms.add(permission);
        }
        UserSign sign = new UserSign();
        sign.setUid(RUN_UID);
        sign.setAccount("it-setting_" + RUN_UID);
        sign.setName(RUN_NAME);
        sign.setEnable(1);
        UserLogin login = new UserLogin(RUN_UID, sign, perms);
        return tokenService.createToken(login);
    }

    /** Token carrying every setting perm (the all-granted administrator shape). */
    protected String fullPermToken() {
        return mintToken("setting:item:list", "setting:item:create", "setting:item:update",
                "setting:item:delete", "setting:body:list", "setting:body:create",
                "setting:body:update", "setting:body:delete", "setting:method:list",
                "setting:method:create", "setting:method:update", "setting:method:delete",
                "setting:temp:list", "setting:temp:create", "setting:temp:update",
                "setting:temp:delete",
                // rep-temp-scope-perms: the public family - the admin shape holds BOTH
                // families, so the legacy public-row fixtures keep flowing (design D5).
                "setting:temp:public:list", "setting:temp:public:create",
                "setting:temp:public:update", "setting:temp:public:delete");
    }

    /** Token carrying NO permissions (every perm-gated path must refuse it). */
    protected String noPermToken() {
        return mintToken();
    }

    @Autowired
    protected JdbcTemplate settingJdbc;

    /**
     * Frees the given modality tokens (清扫一律 DELETE - V68: the binding lives on
     * rep_print_template.modality, so freeing = a hard NULL-out of the column; the
     * shared test server may carry hand-made templates bound to real dict tokens;
     * the binding-conflict and resolution scenarios need their tokens free before
     * fixture writes).
     */
    protected void ensureModalityTokensFree(String... tokens) {
        for (String token : tokens) {
            settingJdbc.update("UPDATE system.rep_print_template "
                    + "SET modality = NULL WHERE modality = ?", token);
        }
    }

    // ===================== residue sweep (safety net) =====================

    /**
     * Per-class exit: one JDBC transaction that PHYSICALLY deletes the run's exam-
     * table residue in the system schema (user ruling 2026-11-07 - hard DELETE,
     * never soft), bindings
     * before owners: item_method joins, then items, the rep_temp family (before
     * bodies - its body_id FK lands first), bodies, groups, and methods. No {@code deleted = 0} filter - soft-deleted leftovers from an
     * interrupted run are exactly the pollution this purges. A failure fails the class
     * EXPLICITLY (never a silent skip).
     */
    @AfterAll
    static void sweepSettingResidue() {
        try {
            doSweepResidue();
        } catch (SQLException first) {
            // Transport resets / concurrent-suite races on the shared server are
            // transient (2026-11-18 verification history: 1-2 per WAN run) - one
            // retry before failing the class; the prefix-scoped deletes are
            // idempotent, so re-running the whole sweep is safe.
            try {
                Thread.sleep(2000);
                doSweepResidue();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("the shared-database residue sweep failed: "
                        + first.getMessage(), first);
            } catch (SQLException second) {
                throw new IllegalStateException("the shared-database residue sweep failed after retry: "
                        + second.getMessage(), second);
            }
        }
    }

    private static void doSweepResidue() throws SQLException {
        try (Connection connection = openTestServerConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                int itemMethodRows = statement.executeUpdate(
                        "DELETE FROM system.exam_item_method WHERE exam_id IN ("
                                + "SELECT id FROM system.exam_item WHERE ("
                                + prefixLike("code", EXAM_ITEM_CODE_PREFIXES) + "))");
                int itemRows = statement.executeUpdate(
                        "DELETE FROM system.exam_item WHERE ("
                                + prefixLike("code", EXAM_ITEM_CODE_PREFIXES) + ")");
                // rep_temp BEFORE exam_body: an anchored temp row (body_id FK) stranded
                // by a hard JVM kill must never FK-fail a later sweep's body delete
                int tempRows = statement.executeUpdate(
                        "DELETE FROM system.rep_temp WHERE ("
                                + prefixLike("name", REP_TEMP_NAME_PREFIXES) + ")");
                int bodyRows = statement.executeUpdate(
                        "DELETE FROM system.exam_body WHERE ("
                                + prefixLike("code", EXAM_BODY_CODE_PREFIXES) + ")");
                int groupRows = statement.executeUpdate(
                        "DELETE FROM system.exam_body_group WHERE ("
                                + prefixLike("name", EXAM_GROUP_NAME_PREFIXES) + ")");
                int methodRows = statement.executeUpdate(
                        "DELETE FROM system.exam_method WHERE ("
                                + prefixLike("code", EXAM_METHOD_CODE_PREFIXES) + ")");
                // print templates carry their modality on the row (V68) - the
                // hard delete frees the slot with the owner
                int printRows = statement.executeUpdate(
                        "DELETE FROM system.rep_print_template WHERE ("
                                + prefixLike("name", PRINT_TEMPLATE_NAME_PREFIXES) + ")");
                // the per-user pref family keys on the synthetic uid band (no name column)
                int prefRows = statement.executeUpdate("DELETE FROM system.user_pref "
                        + "WHERE user_id >= " + USER_PREF_FIXTURE_UID_FLOOR);
                connection.commit();
                System.out.println("[setting-test-hook] hard-swept run residue - "
                        + "item_method=" + itemMethodRows + " item=" + itemRows
                        + " body=" + bodyRows + " body_group=" + groupRows
                        + " method=" + methodRows + " rep_temp=" + tempRows
                        + " print_template=" + printRows
                        + " user_pref=" + prefRows);
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    /**
     * Plain-JDBC connection to the team test server's database ({@code
     * currentSchema=system,public}) - the same resolution as
     * {@code teamTestServerProperties}. Connects OUTSIDE Spring on purpose.
     */
    private static Connection openTestServerConnection() throws SQLException {
        SettingTestEnv env = SettingTestEnv.load();
        Map<String, String> required = env.require(
                SettingTestEnv.PG_HOST, SettingTestEnv.PG_PORT,
                SettingTestEnv.PG_USER, SettingTestEnv.PG_PASSWORD);
        String database = env.optional(SettingTestEnv.DB, SettingTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(SettingTestEnv.PG_HOST) + ":"
                + required.get(SettingTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=system,public";
        return DriverManager.getConnection(url, required.get(SettingTestEnv.PG_USER),
                required.get(SettingTestEnv.PG_PASSWORD));
    }

    /** LIKE prefix family fragment (escaped, OR-joined) over one column. */
    private static String prefixLike(String column, String[] prefixes) {
        StringBuilder predicate = new StringBuilder();
        for (int i = 0; i < prefixes.length; i++) {
            if (i > 0) {
                predicate.append(" OR ");
            }
            String pattern = prefixes[i]
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            predicate.append(column).append(" LIKE '").append(pattern)
                    .append("%' ESCAPE '\\'");
        }
        return predicate.toString();
    }
}
