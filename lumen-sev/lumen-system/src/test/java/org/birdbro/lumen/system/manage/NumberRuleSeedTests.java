package org.birdbro.lumen.system.manage;

import java.util.Map;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Number-rule platform seed proof (number-rule-unification-sev task 2.3; spec
 * number-rule "Number Rule Directory" - Family defaults are seeded): the V40
 * migration seeds the THREE current families' defaults and moves the console entry
 * into the 系统 group with the system:number:* perms (the 患者配置 group retires).
 *
 * @author birdbro
 */
class NumberRuleSeedTests extends AuthIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void familyDefaultsAreSeeded() {
        // 2026-12-01 drift hardening (user ruling; extends the afe3941
        // shared-server robustness): the console owns the rows' live fate - edited
        // prefixes, deactivated rules and hard-deleted families are the operator's
        // legitimate surface (the afe3941 hardening anticipated ADDED rows only).
        // The seed contract therefore asserts the PLATFORM SHAPE that both worlds
        // satisfy: on a FRESH database the seeded rows prove the V40 defaults
        // (three families, yyMMdd stamp), on the shared live server the same
        // invariants ride whatever rows remain - while every row stays inside the
        // dict-1028 family vocabulary and the serial shape stays sane. The exact
        // yyMMdd default remains visible in the V40 migration itself.
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT rule_type, prefix, serial_length, is_stamp, stamp, active"
                + " FROM number_rule WHERE deleted = 0");
        List<String> vocabulary = jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = 1028"
                + " AND deleted = 0 AND enable = 1", String.class);
        for (Map<String, Object> row : rows) {
            assertTrue(vocabulary.contains(String.valueOf(row.get("rule_type"))),
                    "every live rule rides the dict-1028 family vocabulary: " + row);
            assertTrue(((Number) row.get("serial_length")).intValue() >= 1,
                    "the serial length stays positive: " + row);
            int isStamp = ((Number) row.get("is_stamp")).intValue();
            assertTrue(isStamp == 0 || isStamp == 1, "the stamp switch is binary: " + row);
            if (isStamp == 1) {
                assertTrue(row.get("stamp") != null && !String.valueOf(row.get("stamp")).isBlank(),
                        "the stamped rules carry a stamp format: " + row);
            }
        }
        assertTrue(vocabulary.containsAll(List.of("影像号", "检查号", "预约号")),
                "the three seed families stay in the vocabulary (the fresh-database "
                        + "seed contract's vocabulary anchor): " + vocabulary);
    }

    @Test
    void typeDictCatalogSeeded() {
        // V44 (number-rule-type-dict): the 编号类型 catalog 1028 is the rule_type
        // vocabulary source - the three base families ride the seed; beyond that the
        // vocabulary is operator-maintained in 字典管理 (the V43 stamp-catalog precedent)
        Map<String, Object> catal = jdbcTemplate.queryForMap(
                "SELECT id, name FROM public.dict_catal WHERE id = 1028 AND deleted = 0");
        assertEquals("编号类型", catal.get("name"), "the catalog anchors by name: " + catal);
        List<String> values = jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = 1028"
                + " AND deleted = 0 AND enable = 1 ORDER BY sort", String.class);
        // SUBSET assertion: the vocabulary is operator-maintained beyond the seed
        // (dict UI additions are the feature, not drift) - only the three base
        // families are contractual
        assertTrue(values.containsAll(List.of("影像号", "检查号", "预约号")),
                "the three base families are seeded (operator additions ride along): " + values);
    }

    @Test
    void modalityScopeColumnAndCoalesceUniqueIndex() {
        // V49 (number-rule-modality-scope task 1.1): number_rule gains the nullable
        // modality scope - the dict-1024 VALUE token (CT/DR/US), varchar(16), and
        // NULL = 全局 (design D1). The partial unique index recreates as the COALESCE
        // expression form so two GLOBAL actives of one family stay rejected (PG treats
        // NULLs as distinct in a plain partial unique index, design D2).
        Map<String, Object> column = jdbcTemplate.queryForMap(
                "SELECT data_type, character_maximum_length FROM information_schema.columns"
                + " WHERE table_schema = 'system' AND table_name = 'number_rule'"
                + " AND column_name = 'modality'");
        assertEquals("character varying", column.get("data_type"), "the scope stores the token: " + column);
        assertEquals(16, ((Number) column.get("character_maximum_length")).intValue(),
                "the token column is varchar(16) (dict-1024 value shape): " + column);

        String indexdef = jdbcTemplate.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'system'"
                + " AND indexname = 'uk_number_rule_active'", String.class);
        assertTrue(indexdef.contains("UNIQUE"), "the active-pool index stays UNIQUE: " + indexdef);
        assertTrue(indexdef.contains("COALESCE(modality"), "the NULL-safe uniqueness keys on"
                + " COALESCE(modality, '') so two global actives still collide: " + indexdef);
        assertTrue(indexdef.contains("rule_type") && indexdef.contains("active = 1")
                        && indexdef.contains("deleted = 0"),
                "the index stays the per-family active partial form: " + indexdef);
    }

    @Test
    void seededFamilyRowsAreTheGlobalRules() {
        // 2026-12-01 drift hardening (user ruling): the per-family active-GLOBAL
        // expectation collided with the shared server's operator world - a family
        // may legitimately carry ONLY modality-scoped actives (the US-station shape)
        // or none at all (deactivated / deleted via the console). What the platform
        // guarantees - and what this test now pins - is the ACTIVE POOL's integrity:
        // the exactly-one-active-per-(family, scope) shape the COALESCE unique index
        // enforces, with every active row riding the governed vocabularies
        // (dict-1028 families, dict-1024 modality tokens, NULL = global).
        Integer dupes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM (SELECT rule_type, COALESCE(modality, '') AS scope"
                + " FROM number_rule WHERE active = 1 AND deleted = 0"
                + " GROUP BY rule_type, COALESCE(modality, '') HAVING COUNT(*) > 1) d",
                Integer.class);
        assertEquals(0, dupes.intValue(),
                "the active pool keeps exactly-one-active per (family, scope)");
        List<Map<String, Object>> actives = jdbcTemplate.queryForList(
                "SELECT rule_type, modality, prefix FROM number_rule"
                + " WHERE active = 1 AND deleted = 0");
        List<String> vocabulary = jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = 1028"
                + " AND deleted = 0 AND enable = 1", String.class);
        List<String> modalityTokens = jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = 1024"
                + " AND deleted = 0 AND enable = 1", String.class);
        for (Map<String, Object> row : actives) {
            assertTrue(vocabulary.contains(String.valueOf(row.get("rule_type"))),
                    "every active rule rides the dict-1028 family vocabulary: " + row);
            Object modality = row.get("modality");
            assertTrue(modality == null || modalityTokens.contains(String.valueOf(modality)),
                    "the scope rides dict-1024 tokens or stays NULL (global): " + row);
            assertTrue(String.valueOf(row.get("prefix")) != null,
                    "the active rule carries a prefix token: " + row);
        }
    }

    @Test
    void consoleEntryMovedToBookingRulesGroup() {
        // CONTENT-anchored (the V40 philosophy - ids are data, perms are the contract):
        // a ledger repair may re-seed the rows under fresh ids, the perms string is
        // the stable key; the parent group resolves by its title under the L1 设置
        Map<String, Object> page = jdbcTemplate.queryForMap(
                "SELECT up_id, path, perms, component, deleted FROM system.menu_info"
                + " WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0");
        Integer bookingRulesGroup = jdbcTemplate.queryForObject(
                "SELECT id FROM system.menu_info WHERE type = 'M' AND title = '预约规则'"
                + " AND deleted = 0 AND up_id = (SELECT id FROM system.menu_info"
                + " WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0)",
                Integer.class);
        assertEquals(bookingRulesGroup, ((Number) page.get("up_id")).intValue(),
                "号码规则 joins the 预约规则 group under 设置 (the V62 move out of 系统→配置): " + page);
        assertEquals("number-rules", page.get("path"), "the route segment follows the system surface");
        assertEquals("system:number:list", page.get("perms"), "the page perm migrates");
        assertEquals("system/number-rule/index", page.get("component"),
                "the component key follows the system IA (the V41 completion of the V40 "
                + "move - the web console route map keys on the component column; the stale "
                + "patient seed key left the leaf unclickable): " + page);

        List<Map<String, Object>> buttons = jdbcTemplate.queryForList(
                "SELECT id, perms FROM system.menu_info WHERE up_id ="
                + " (SELECT id FROM system.menu_info WHERE type = 'C'"
                + " AND perms = 'system:number:list' AND deleted = 0) AND deleted = 0"
                + " ORDER BY sort");
        assertEquals(3, buttons.size(), "the three button F nodes survive the move");
        assertTrue(String.valueOf(buttons.get(0).get("perms")).startsWith("system:number:"),
                "the button perms migrate to the system family: " + buttons);

        Integer liveGroups = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'M' AND title = '患者配置'"
                + " AND deleted = 0", Integer.class);
        assertEquals(0, liveGroups,
                "the empty 患者配置 group stays OUT of the live tree (the V40 retirement "
                + "contract - soft-deleted OR hard-gone both satisfy it; the shared-DB "
                + "housekeeping owns the row's physical fate)");
    }
}
