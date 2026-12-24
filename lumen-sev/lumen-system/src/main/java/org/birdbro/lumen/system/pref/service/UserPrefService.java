package org.birdbro.lumen.system.pref.service;

import org.birdbro.lumen.system.pref.dto.UserPrefView;

/**
 * The per-user preference service (report-print-template task 2.1, design D6):
 * every access is USER-SCOPED - the uid always derives from the session identity
 * (the controller passes the token-derived uid; no cross-user access exists). The
 * server-side registry ({@code UserPrefRegistry}) is the single authority: reads
 * and writes both target registered keys, writes stay inside the key's allowed set.
 *
 * @author birdbro
 */
public interface UserPrefService {

    /**
     * Reads the CALLER's stored value for the key; an absent row carries a null
     * value (the client applies the key's documented default, 14 for the editor
     * font size). Unregistered keys reject A0400.
     */
    UserPrefView get(Integer uid, String key);

    /**
     * Upserts the CALLER's value for the key: unregistered keys and values outside
     * the registry's allowed set reject A0400 (nothing stored), one row per
     * user+key (the unique index backstops).
     */
    UserPrefView save(Integer uid, String key, String value);
}
