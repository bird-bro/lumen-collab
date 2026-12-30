package org.birdbro.lumen.us.report;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.birdbro.lumen.us.UsIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the US ledger copy of the stage-D kernel anchors.
 *
 * @author birdbro
 */
class UsSpecialContentSchemaTests extends UsIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void additiveColumnsExistOnTheUsLedger() {
        for (String tableColumn : List.of(
                "exam_report_document|sketch_url",
                "exam_report_document|scope_device_id",
                "exam_report_document|scope_device_text",
                "exam_report_image|lesion_tag_name",
                "exam_report_image|lesion_tag_color",
                "exam_report_image|lesion_coord_x",
                "exam_report_image|lesion_coord_y")) {
            String[] parts = tableColumn.split("\\|");
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = 'us' AND table_name = ? "
                            + "AND column_name = ?", Integer.class, parts[0], parts[1]);
            assertEquals(1, found.intValue(), "us." + parts[0] + " must add " + parts[1]);
        }
    }

    @Test
    void pdfTriggerSourceAcceptsPathologyBackfill() {
        Integer type = jdbcTemplate.queryForObject(
                "SELECT character_maximum_length FROM information_schema.columns "
                        + "WHERE table_schema = 'us' AND table_name = "
                        + "'exam_report_pdf_version' AND column_name = 'trigger_source'",
                Integer.class);
        assertTrue(type >= "PATHOLOGY_BACKFILL".length(),
                "trigger_source must fit PATHOLOGY_BACKFILL");
    }
}
