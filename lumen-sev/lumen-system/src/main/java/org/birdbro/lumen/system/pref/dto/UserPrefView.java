package org.birdbro.lumen.system.pref.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The preference read/save payload (report-print-template task 2.1): {@code value}
 * is null when the user holds no row - the client applies the key's documented
 * default (14 for us.report.editorFontSize); null is NOT an error.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserPrefView {

    /** The preference key (echoed verbatim). */
    private String key;

    /** The stored value; null when the user has no row. */
    private String value;
}
