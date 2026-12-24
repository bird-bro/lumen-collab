package org.birdbro.lumen.system.pref.dto;

import lombok.Data;

/**
 * The preference save body (report-print-template task 2.1): the value rides as its
 * string form - Jackson coerces a JSON number (16) into "16" - and the key's
 * registry allowed set validates it (A0400 outside).
 *
 * @author birdbro
 */
@Data
public class UserPrefSaveRequest {

    /** 偏好值 (must sit inside the key's registry allowed set). */
    private String value;
}
