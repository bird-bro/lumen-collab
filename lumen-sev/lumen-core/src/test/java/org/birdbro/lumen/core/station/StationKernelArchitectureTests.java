package org.birdbro.lumen.core.station;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Station-kernel architecture guard (workstation-station-kernel-sev task 1.2; specs
 * station-kernel "Shared Station Kernel Ownership" / "Department Extension Boundary").
 * Static source-tree assertions, so they run in the normal test phase WITHOUT
 * packaging the jar (the {@code KernelModuleArchitectureTests} precedent):
 *
 * <ol>
 *   <li>{@code org.birdbro.lumen.core.station} main sources declare NO
 *       {@code @SpringBootApplication} and NO {@code @RestController}/{@code @Controller}
 *       - the station kernel stays a non-executable, controller-free library;</li>
 *   <li>NO core main source imports {@code org.birdbro.lumen.us} - the kernel never
 *       references a department namespace;</li>
 *   <li>the registration application domain (services, port adapters, poller) EXISTS
 *       under {@code core.station} - the single-owner assertion.</li>
 * </ol>
 *
 * <p>RED evidence (task 1.2): while the application domain still lives in
 * {@code lumen-us}, the single-owner assertion fails - the designed failing-first
 * signal; it goes green with the task-2.x move and keeps its teeth afterwards.</p>
 *
 * @author birdbro
 */
class StationKernelArchitectureTests {

    private static final Path MODULE_DIR = moduleDirectory();
    private static final Path STATION_DIR = MODULE_DIR
            .resolve("src/main/java/org/birdbro/lumen/core/station");
    private static final Pattern FORBIDDEN_ANNOTATIONS = Pattern.compile(
            "@SpringBootApplication|@RestController|@Controller\\b");

    /** Resolves lumen-sev/lumen-core walking up from the surefire working directory. */
    private static Path moduleDirectory() {
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null) {
            if (dir.getFileName() != null && "lumen-core".equals(dir.getFileName().toString())
                    && dir.resolve("pom.xml").toFile().exists()) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "lumen-core module directory not found walking up from "
                + Paths.get("").toAbsolutePath());
    }

    @Test
    void stationSourcesDeclareNoEntryPointAndNoControllers() throws IOException {
        assertTrue(Files.isDirectory(STATION_DIR),
                "the station kernel package must exist under lumen-core main sources");
        try (Stream<Path> sources = Files.walk(STATION_DIR)) {
            List<Path> javaFiles = sources
                    .filter(p -> p.toString().endsWith(".java"))
                    .collect(java.util.stream.Collectors.toList());
            for (Path source : javaFiles) {
                String text = new String(Files.readAllBytes(source));
                assertFalse(FORBIDDEN_ANNOTATIONS.matcher(text).find(),
                        "station-kernel main source must not declare a boot entry point "
                        + "or a controller: " + source);
            }
        }
    }

    @Test
    void coreMainSourcesImportNoDepartmentNamespace() throws IOException {
        Path mainJava = MODULE_DIR.resolve("src/main/java");
        try (Stream<Path> sources = Files.walk(mainJava)) {
            List<Path> javaFiles = sources
                    .filter(p -> p.toString().endsWith(".java"))
                    .collect(java.util.stream.Collectors.toList());
            for (Path source : javaFiles) {
                String text = new String(Files.readAllBytes(source));
                // strip comments first - a javadoc {@code} mention is documentation,
                // not an import (the frontend station-boundary strip precedent)
                String code = text.replaceAll("/\\*[\\s\\S]*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                assertFalse(code.contains("org.birdbro.lumen.us"),
                        "the shared kernel must never import the department namespace: "
                        + source);
            }
        }
    }

    @Test
    void stationKernelOwnsTheRegistrationDomain() {
        List<String> singleOwnerFiles = List.of(
                "service/RegistrationOrderService.java",
                "service/impl/RegistrationOrderServiceImpl.java",
                "service/SlotConfigService.java",
                "service/impl/SlotConfigServiceImpl.java",
                "service/StationRoomService.java",
                "service/impl/StationRoomServiceImpl.java",
                "adapter/PatientRegistryPortAdapter.java",
                "adapter/NumberIssuerPortAdapter.java",
                "poller/PatientSnapshotPoller.java");
        for (String relative : singleOwnerFiles) {
            assertTrue(Files.isRegularFile(STATION_DIR.resolve(relative)),
                    "the registration application domain must live ONCE under "
                    + "org.birdbro.lumen.core.station - missing: " + relative);
        }
    }
}
