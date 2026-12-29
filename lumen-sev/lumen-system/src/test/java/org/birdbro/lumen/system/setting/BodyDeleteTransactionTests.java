package org.birdbro.lumen.system.setting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.system.manage.mapper.OrgDeviceMapper;
import org.birdbro.lumen.system.setting.mapper.ExamBodyMapper;
import org.birdbro.lumen.system.setting.service.ExamBodyService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

/**
 * Proves the body delete and stage-D config cascade share one transaction.
 *
 * @author birdbro
 */
class BodyDeleteTransactionTests extends SettingIntegrationTestBase {

    @SpyBean
    private ExamBodyMapper examBodyMapper;

    @Autowired
    private ExamBodyService examBodyService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void resetSpyAndSweep() {
        reset(examBodyMapper);
    }

    @Test
    void midMethodFailureRollsBackBodyAndConfigCascadeTogether() {
        long ts = System.currentTimeMillis();
        int bodyId = seedBody(ts);
        seedMap(bodyId, "rollback.png");
        int tagId = seedTag(bodyId);

        doThrow(new IllegalStateException("injected after-cascade failure"))
                .when(examBodyMapper).deleteById(bodyId);

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> examBodyService.delete(bodyId));
        assertEquals("injected after-cascade failure", failure.getMessage());
        assertEquals(1, liveCount("system.exam_body", bodyId),
                "the body stays live");
        assertEquals(1, liveMapCount(bodyId), "the config cascade rolls back");
        assertEquals(1, liveTagCount(tagId), "the config cascade rolls back");

        cleanFixture(bodyId, tagId);
    }

    private int seedBody(long ts) {
        String code = "ut_bd_tx_" + ts;
        jdbcTemplate.update("INSERT INTO system.exam_body "
                + "(modality, up_id, name, code, sort, enable) "
                + "VALUES ('ENDO', NULL, ?, ?, 1, 1)", code, code);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.exam_body WHERE code = ?", Integer.class, code);
    }

    private void seedMap(int bodyId, String imageUrl) {
        jdbcTemplate.update("INSERT INTO system.exam_body_map (body_id, image_url) "
                + "VALUES (?, ?)", bodyId, imageUrl);
    }

    private int seedTag(int bodyId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO system.exam_body_lesion_tag "
                + "(body_id, tag_name, tag_color, coord_x, coord_y, sort_no) "
                + "VALUES (?, ?, 'BLUE', 10, 20, 1) RETURNING id", Integer.class,
                bodyId, "回滚标签");
    }

    private int liveCount(String table, int id) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE id = ? AND deleted = 0",
                Integer.class, id);
        return count == null ? 0 : count;
    }

    private int liveMapCount(int bodyId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_map WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
        return count == null ? 0 : count;
    }

    private int liveTagCount(int tagId) {
        return liveCount("system.exam_body_lesion_tag", tagId);
    }

    private void cleanFixture(int bodyId, int tagId) {
        jdbcTemplate.update("DELETE FROM system.exam_body_lesion_tag WHERE id = ?", tagId);
        jdbcTemplate.update("DELETE FROM system.exam_body_map WHERE body_id = ?", bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", bodyId);
    }
}
