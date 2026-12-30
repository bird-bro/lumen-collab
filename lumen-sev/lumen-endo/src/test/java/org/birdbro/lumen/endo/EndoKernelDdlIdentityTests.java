package org.birdbro.lumen.endo;

import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * The vendored kernel ledger files must remain byte-identical to their canonical
 * kernel sources; a host-side DDL edit would silently fork the station schema.
 *
 * @author birdbro
 */
class EndoKernelDdlIdentityTests {

    @ParameterizedTest
    @ValueSource(strings = {
            "V1__exam_kernel_registration.sql",
            "V2__exam_kernel_pre_registration.sql",
            "V3__exam_order_registration_type.sql",
            "V4__exam_order_exam_room.sql",
            "V5__exam_order_device_snapshot.sql",
            "V6__exam_order_operation_log.sql"})
    void vendoredLedgerFileIsByteIdenticalToTheKernelSource(String fileName) throws IOException {
        assertArrayEquals(read("/db/kernel/" + fileName), read("/db/migration/" + fileName),
                fileName + " must be copied verbatim from lumen-core");
    }

    @org.junit.jupiter.api.Test
    void stageDLedgerCopyIsByteIdenticalToTheCanonicalSource() throws IOException {
        assertArrayEquals(read("/db/kernel/V8__report_special_content_anchors.sql"),
                read("/db/migration/V11__report_special_content_anchors.sql"),
                "endo V11 must copy the canonical kernel V8 verbatim");
    }

    private static byte[] read(String location) throws IOException {
        try (InputStream stream = new ClassPathResource(location).getInputStream()) {
            return stream.readAllBytes();
        }
    }
}
