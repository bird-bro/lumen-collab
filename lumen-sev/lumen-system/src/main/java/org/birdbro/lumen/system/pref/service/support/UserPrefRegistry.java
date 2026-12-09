package org.birdbro.lumen.system.pref.service.support;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The SERVER-SIDE preference key registry (report-print-template task 2.1, design
 * D6): every readable/writable key must be a member here, and writes must stay
 * inside the key's allowed set. Adding a preference is ONE map entry - no schema,
 * no endpoint, no new table (the store is generic per design D6). Values compare in
 * their string form.
 *
 * @author birdbro
 */
public final class UserPrefRegistry {

    /** key -> allowed values (string forms); insertion order keeps the ladder shape. */
    private static final Map<String, Set<String>> ALLOWED;

    static {
        Map<String, Set<String>> registry = new LinkedHashMap<>();
        // the editor font-size ladder (absent = 14, the client's documented default)
        registry.put("us.report.editorFontSize",
                new LinkedHashSet<>(Arrays.asList("13", "15", "16", "18")));
        ALLOWED = Collections.unmodifiableMap(registry);
    }

    private UserPrefRegistry() {
    }

    /** True when the key is a registry member (the GET/PUT gate). */
    public static boolean isRegistered(String key) {
        return key != null && ALLOWED.containsKey(key);
    }

    /** The key's allowed values; null when the key is unregistered. */
    public static Set<String> allowedValues(String key) {
        return ALLOWED.get(key);
    }
}
