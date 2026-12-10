package org.birdbro.lumen.feign.system;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The resolved print template on the Feign wire (report-print-template batch 3 -
 * the internal resolve read the US print surface consumes): the flat row + the FULL
 * layout config as a VERBATIM jsonb map (the renderer consumes the config as an
 * opaque object, so the contract carries the map, never a typed knob face - the D3
 * unknown-key preservation rides untouched across the wire). {@code data = null}
 * answers the degrade: no binding matched and no 通用 unbound template exists
 * (print-template-unbound-fallback) - the consumer prints without a config.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrintTemplateResolved {

    /** Template id (the print log's template_id). */
    private Integer id;

    /** Template name. */
    private String name;

    /** Report title text rendered in the page header. */
    private String title;

    /** Enabled switch (0/1). */
    private Integer enable;

    /** The layout config jsonb, verbatim (the renderer's knob object). */
    private Map<String, Object> config;
}
