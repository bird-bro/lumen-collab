package org.birdbro.lumen.endo;

import java.util.Map;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Abstract base for lumen-endo integration tests against the TEAM TEST SERVER
 * (endo-station-registration-sev task 1.1, design D8 - mirrors lumen-patient's
 * PatientIntegrationTestBase shape against the shared team server). PostgreSQL + Redis
 * are externally provisioned - NO Testcontainers. The base:
 *
 * <ol>
 *   <li>resolves the {@code AUTH_TEST_*} connection variables from the gitignored
 *       {@code lumen-sev/.env-test.local} (see {@link EndoTestEnv}) - the SAME file and
 *       the SAME key names every lumen module endoes (the platform-wide test contract);
 *       missing required variables fail the context EXPLICITLY, never a silent
 *       skip;</li>
 *   <li>bootstraps the server at most once per JVM: {@code CREATE DATABASE} guarded by
 *       a {@code pg_database} existence check, then {@code CREATE SCHEMA IF NOT EXISTS
 *       endo} ({@link EndoTestServerBootstrap});</li>
 *   <li>injects the application datasource ({@code currentSchema=endo,public} +
 *       {@code tcpKeepAlive=true}, the shared-server transport resilience convention),
 *       Redis, and Flyway properties via {@code @DynamicPropertySource} - so Flyway
 *       executes the endo ledger migrations against the real database and the token
 *       state lands in the server's Redis.</li>
 * </ol>
 *
 * <p>{@code @ActiveProfiles("test")} overrides the dev default of application.yml, so
 * the gitignored application-dev.yml is not loaded in tests - the dynamic properties
 * below are the ONLY datasource source of truth. {@code RANDOM_PORT} web environment
 * (batch 3, endo-station-registration-sev task 3.2 - the {@code
 * PatientIntegrationTestBase} precedent): the registration surface is REAL HTTP under
 * the real security chain, proven through {@code TestRestTemplate}.</p>
 *
 * <p>The Feign seam stubs (batch 3, design D8 - the patient base precedent): the
 * lumen-feign clients this service consumes ({@code PatientApi} / {@code NumberApi}) are
 * {@code @MockBean}'d HERE so EVERY suite shares ONE context - no counterpart service
 * runs in this JVM, and the adapters must never fabricate an identity or a number, so
 * the seam is stubbed with LENIENT unique-band defaults (distinctive {@code endo3} bands
 * that never collide with real patient rows); scenario suites override in their own
 * {@code @BeforeEach}, which runs after this base method. The platform MECHANISM is
 * proven patient-side/system-side (PatientInternalApiTests / NumberIssuerServiceTests).</p>
 *
 * <p>Deliberately MINIMAL (batch 1): no run-admin cloning and no residue sweep - the
 * boot/schema suites need no authenticated identity and write no fixtures. The base is
 * extensible: {@code EndoApiTestBase} layers the run-scoped identity + hard-DELETE sweep
 * for the HTTP suites (user ruling 2026-11-07).</p>
 *
 * @author birdbro
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class EndoIntegrationTestBase {

    /**
     * The stub identity band (batch 3): the stubbed {@code patUid} values live in a
     * distinctive per-JVM band (973000+, never a real patient_master.id) so the
     * order-linkage assertions and the residue sweep key on values no other suite can
     * write. The jsonb/uid references are LOGICAL (no FK) - no patient row needs to
     * exist behind a stubbed uid.
     */
    public static final int STUB_UID_BASE = 973000 + (int) (System.currentTimeMillis() % 25000);

    /** The stub accession prefix (batch 3) - a distinctive sweep key too. */
    public static final String STUB_ACCESSION_PREFIX = "ENDO3-";

    private static final java.util.concurrent.atomic.AtomicInteger STUB_SEQ =
            new java.util.concurrent.atomic.AtomicInteger(0);

    /**
     * The minimal renderer shell stub (report-print-template batch 3): carries the
     * SAME payload seam the real print-shell.html does - the archive injects the
     * {@code window.__PRINT_DATA__} literal into this line.
     */
    public static final String PRINT_SHELL_STUB = "<!DOCTYPE html><html><head>"
            + "<meta charset=\"UTF-8\"></head><body><div id=\"print-root\"></div>"
            + "<script>window.__PRINT_DATA__ = window.__PRINT_DATA__ || null;</script>"
            + "</body></html>";

    /**
     * The capture staging pool's test storage root (endo-report-workflow-sev batch 3): a
     * per-JVM temp dir injected as {@code upload.home} so the capture uploads land
     * outside the module tree (the OrgLogoUploadTests storage precedent, shared HERE so
     * the ONE-context family keeps a single context instead of a dedicated per-suite
     * boot; the files live in java.io.tmpdir - swept by the OS, never the repo).
     */
    private static final java.nio.file.Path UPLOAD_TEST_HOME = createUploadTestHome();

    /**
     * The Feign seam stubs (design D8): lenient unique-band defaults every suite
     * inherits - the adapters' counterparties never answer in this JVM.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.patient.PatientApi patientApi;

    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.number.NumberApi numberApi;

    /**
     * The system rooms seam (endo-order-exam-room-sev task 2.3): the room directory +
     * validation read the station consumes - room tests override per-case; the default
     * stub answers an EMPTY directory (the honest no-rooms band).
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SystemRoomApi systemRoomApi;
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SystemDepartmentApi systemDepartmentApi;

    /** The user-directory internal client (endo-order-registrar-column): the registrar
     * name read joins the ONE-context seam family - every suite shares the mock. */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SystemUserApi systemUserApi;

    /**
     * The device-directory internal seam (endo-special-content-sev): the report
     * 镜号 validation read joins the ONE-context mock family; suites override per-case.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SystemDeviceApi systemDeviceApi;

    /**
     * The setting exam-item catalog seam (endo-order-type-body-projection): the order
     * page's 检查类型/检查部位 read joins the ONE-context seam family - every suite
     * shares the mock. WITHOUT it the real Feign factory bean (an explicit
     * {@code @EnableFeignClients} client, empty direct-URL default in tests) would
     * route load-balanced at bean creation and fail EVERY suite's context (no
     * loadbalancer on the classpath). The default stub answers the HONEST EMPTY
     * catalog (the fallback shape - the page read degrades to null projections);
     * catalog-join tests override per-case in their own {@code @BeforeEach}.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SettingExamItemApi settingExamItemApi;

    /** The report partition strategy map (report-partition-sev task 3.1). */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SettingPartitionStrategyApi
            settingPartitionStrategyApi;
    @org.junit.jupiter.api.BeforeEach
    void defaultPartitionStrategyAbsent() {
        // the unstubbed mock answers null -> the fail-closed port refuses every
        // registration - the base default is the NO-CONFIGURATION map (absent = the
        // split default); partition-specific tests override this stub per scenario
        org.mockito.Mockito.when(settingPartitionStrategyApi.strategyMap())
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.Collections.emptyMap()));
    }

    /**
     * The report-template internal seam (endo-report-workflow-sev batch 4, task 4.1):
     * the writing workbench's template tree + apply content read joins the ONE-context
     * seam family - every suite shares the mock (the same FeignAutoConfiguration
     * classpath trap as the exam-item seam above). The default stub answers the
     * HONEST EMPTY tree (the fallback shape - the panel degrades to an empty tree) and
     * a null content; template tests override per-case in their own
     * {@code @BeforeEach}.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SettingRepTempApi settingRepTempApi;

    /**
     * The print-template internal seam (report-print-template batch 3): the print
     * surface's resolve + renderer-shell reads join the ONE-context seam family (the
     * same FeignAutoConfiguration classpath trap). The default stub answers the
     * HONEST DEFAULT-TEMPLATE resolution (the seeded default shape the print log
     * records) and a MINIMAL renderer shell carrying the payload seam.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.system.SettingPrintTemplateApi settingPrintTemplateApi;

    /**
     * The renderer-sidecar seam (report-print-template batch 3, design D2): the PDF
     * archive's render call joins the ONE-context seam family. The default stub
     * answers NULL = ARCHIVE-UNAVAILABLE (the honest fallback shape - the sidecar is
     * runtime-optional and the suites assert the FAILED degrade); success-path suites
     * override with real bytes in their own {@code @BeforeEach}.
     */
    @org.springframework.boot.test.mock.mockito.MockBean
    protected org.birdbro.lumen.feign.render.RenderClient renderClient;

    /**
     * The PDF archive's executor seam (2026-12-10 async face): the ONE-context mock
     * replaces the prod single-thread pool and RUNS INLINE (stub below) so the
     * archive suites keep their synchronoendo assertions - the endpoint response sees
     * the settled row exactly as before the async flip. The NAME is mandatory: the
     * context holds FOUR Executor beans (framework ThreadPoolConfig's trio + this
     * one) - a type-only mock cannot pick its replace target.
     */
    @org.springframework.boot.test.mock.mockito.MockBean(name = "pdfArchiveExecutor")
    protected java.util.concurrent.Executor pdfArchiveExecutor;

    @org.junit.jupiter.api.BeforeEach
    void stubFeignCounterparties() {
        java.util.concurrent.atomic.AtomicInteger seq = STUB_SEQ;
        org.mockito.Mockito.when(patientApi.resolveOrRegister(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult.builder()
                                .result(org.birdbro.lumen.feign.patient
                                        .PatientResolveOrRegisterResult.RESULT_MATCHED)
                                .identity(org.birdbro.lumen.feign.patient
                                        .PatientIdentityResponse.builder()
                                        .patUid(STUB_UID_BASE + seq.incrementAndGet())
                                        .patId(STUB_ACCESSION_PREFIX + "PAT" + seq.get())
                                        .name("endo3默认档案" + seq.get())
                                        .gender(1)
                                        .state("RESOLVED")
                                        .build())
                                .build()));
        org.mockito.Mockito.when(patientApi.lookup(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        org.birdbro.lumen.feign.patient.PatientLookupResult.builder()
                                .result(org.birdbro.lumen.feign.patient
                                        .PatientLookupResult.RESULT_NONE)
                                .build()));
        org.mockito.Mockito.when(numberApi.issue(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        org.birdbro.lumen.feign.number.NumberIssueResponse.builder()
                                .number(STUB_ACCESSION_PREFIX + seq.incrementAndGet())
                                .build()));
        // the system user seam default (endo-report-record-doctor-sev): the HONEST EMPTY
        // directory (both the picker source and name-resolution read) - name joins
        // degrade to null names, never a fabricated identity
        org.mockito.Mockito.when(systemUserApi.listInternalEnabled())
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        java.util.Collections.emptyList()));
        org.mockito.Mockito.when(systemUserApi.listInternalByIds(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        java.util.Collections.emptyList()));
        // the system rooms seam defaults (endo-order-exam-room-sev): a VALID room for
        // any id (did 307 = the suite's station binding below, enable 1 - the create
        // gate passes for bodies carrying roomId) and an EMPTY directory (the page's
        // read-time name join degrades to null names = the honest '—' band)
        org.mockito.Mockito.when(systemRoomApi.getInternalRoom(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        org.birdbro.lumen.feign.system.RoomDetailDto.builder()
                                .id((Integer) inv.getArgument(0))
                                .oid(885000).did(307).name("307 诊室").enable(1)
                                .build()));
        org.mockito.Mockito.when(systemRoomApi.listInternal(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        java.util.Collections.emptyList()));
        // the setting exam-item catalog defaults (endo-order-type-body-projection): an
        // HONEST EMPTY answer (the fallback shape) - the page's read-time 检查类型/
        // 检查部位 join degrades to null projections (the UI renders '—'), never a
        // fabricated column
        org.mockito.Mockito.when(settingExamItemApi.listInternalByIds(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        java.util.Collections.emptyList()));
        // the report-template seam defaults (endo-report-workflow-sev batch 4): the
        // HONEST EMPTY tree (the fallback shape) + a null content (the apply read
        // fail-closes downstream on the omission - never a fabricated skeleton)
        org.mockito.Mockito.when(settingRepTempApi.listInternalTree(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        java.util.Collections.emptyList()));
        org.mockito.Mockito.when(settingRepTempApi.getInternalContent(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(null));
        // the print-template seam defaults (report-print-template batch 3): the
        // honest unbound-fallback resolution (the seeded shape the print log's
        // template_id records) + a minimal shell carrying the payload seam the
        // archive injects into
        org.mockito.Mockito.when(settingPrintTemplateApi.resolveInternal(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(
                        org.birdbro.lumen.feign.system.PrintTemplateResolved.builder()
                                .id(1).name("标准版式").title("超声检查报告单")
                                .enable(1)
                                .config(printTemplateConfigStub())
                                .build()));
        org.mockito.Mockito.when(settingPrintTemplateApi.getRendererShell())
                .thenReturn(PRINT_SHELL_STUB);
        // the renderer-sidecar seam default (report-print-template batch 3): NULL =
        // ARCHIVE-UNAVAILABLE - the honest fallback shape the FAILED-degrade suites
        // assert; success suites override with real bytes per-case
        org.mockito.Mockito.when(renderClient.render(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> null);
        // the archive executor runs its task INLINE (the deterministic test face)
        org.mockito.Mockito.doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(pdfArchiveExecutor)
          .execute(org.mockito.ArgumentMatchers.any(Runnable.class));
    }

    /** The stub print-template config (the renderer's knob object, verbatim map). */
    private static java.util.Map<String, Object> printTemplateConfigStub() {
        java.util.Map<String, Object> config = new java.util.LinkedHashMap<>();
        config.put("version", 1);
        return config;
    }

    /** The test upload root (the capture storage + the print-pdf archive tree). */
    public static java.nio.file.Path uploadTestHome() {
        return UPLOAD_TEST_HOME;
    }

    /**
     * Registers the test-server properties. Runs during context creation, BEFORE the
     * context refreshes - so an unconfigured or unreachable server fails the context
     * right here, with the explicit signal.
     */
    @DynamicPropertySource
    static void teamTestServerProperties(DynamicPropertyRegistry registry) {
        EndoTestEnv env = EndoTestEnv.load();
        Map<String, String> required = env.require(
                EndoTestEnv.PG_HOST, EndoTestEnv.PG_PORT, EndoTestEnv.PG_USER,
                EndoTestEnv.PG_PASSWORD, EndoTestEnv.REDIS_HOST, EndoTestEnv.REDIS_PORT);
        String database = env.optional(EndoTestEnv.DB, EndoTestEnv.DEFAULT_DB);
        // the suite's station department binding (endo-order-exam-room-sev): the create
        // gate + the directory scope anchor - the base room stub answers did=307
        registry.add("lumen.endo.department-id", () -> "307");
        // the capture upload root (endo-report-workflow-sev batch 3) - see UPLOAD_TEST_HOME
        registry.add("upload.home", () -> UPLOAD_TEST_HOME.toString());
        registry.add("upload.capture", () -> "/profile/captures");
        String redisPassword = env.optional(EndoTestEnv.REDIS_PASSWORD, null);

        String pgHost = required.get(EndoTestEnv.PG_HOST);
        int pgPort = parseIntPort(EndoTestEnv.PG_PORT, required.get(EndoTestEnv.PG_PORT));
        String pgUser = required.get(EndoTestEnv.PG_USER);
        String pgPassword = required.get(EndoTestEnv.PG_PASSWORD);
        String redisHost = required.get(EndoTestEnv.REDIS_HOST);
        int redisPort = parseIntPort(EndoTestEnv.REDIS_PORT, required.get(EndoTestEnv.REDIS_PORT));

        EndoTestServerBootstrap.ensureDatabaseAndSchema(pgHost, pgPort, pgUser, pgPassword, database);

        // Application datasource: the lumen database through the endo schema first, then
        // the shared public schema. tcpKeepAlive rides the URL (the 2026-11-18
        // shared-server transport convention). NO stringtype=unspecified: the jsonb
        // writes (kernel patient snapshot / exam items) go through the kernel's
        // Types.OTHER handler - a URL flag here would mask a handler-route regression.
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://" + pgHost + ":"
                + pgPort + "/" + database + "?currentSchema=endo,public&tcpKeepAlive=true");
        registry.add("spring.datasource.username", () -> pgUser);
        registry.add("spring.datasource.password", () -> pgPassword);

        // Redis on the test server: framework shared beans (token state et al.) are real.
        registry.add("spring.redis.host", () -> redisHost);
        registry.add("spring.redis.port", () -> String.valueOf(redisPort));
        // Set ONLY when non-empty (empty/optional per the env contract).
        if (redisPassword != null) {
            registry.add("spring.redis.password", () -> redisPassword);
        }

        // Flyway migrates the endo schema of the test server's database (V1 vendored
        // kernel DDL, V2 extension table, V3 cross-schema menu seed). Flyway 7.x (the
        // Boot-managed train) requires default-schema to be a member of schemas.
        registry.add("spring.flyway.schemas", () -> EndoTestServerBootstrap.ENDO_SCHEMA);
        registry.add("spring.flyway.default-schema", () -> EndoTestServerBootstrap.ENDO_SCHEMA);

        // The snapshot poller's scheduler (task 4.1) must never fire inside a suite: a
        // mid-suite pollOnce() would race a suite's stubbed outbox batch. One hour -
        // the suites drive pollOnce() directly and deterministically.
        registry.add("lumen.endo.snapshot-poll-delay-ms", () -> "3600000");
    }

    private static int parseIntPort(String name, String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(name + " must be an integer, but was: '"
                    + raw + "'", e);
        }
    }

    private static java.nio.file.Path createUploadTestHome() {
        try {
            return java.nio.file.Files.createTempDirectory("endo-upload-home");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot create the test upload.home temp dir", e);
        }
    }
}
