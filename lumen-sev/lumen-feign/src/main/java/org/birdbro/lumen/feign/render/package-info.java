/**
 * The renderer-sidecar contract home (report-print-template design D2): the
 * headless-Chromium HTML→PDF service consumed for PDF archive generation - self-
 * contained HTML in, PDF bytes out. The sidecar is RUNTIME-OPTIONAL: the url rides
 * {@code pdf.render.url}; a dead/unset target degrades through the fallback (archive
 * FAILED on the print log, print itself never refuses).
 *
 * @author birdbro
 */
package org.birdbro.lumen.feign.render;
