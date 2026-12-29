package org.birdbro.lumen.endo.report.service;

import org.birdbro.lumen.endo.report.dto.PathologyBackfillRequest;
import org.birdbro.lumen.endo.report.dto.PathologyFace;
import org.birdbro.lumen.endo.report.dto.PathologySaveRequest;

/**
 * The ENDO pathology record service: diagnosis-window full saves and the post-sign
 * result-only backfill with one PATHOLOGY_BACKFILL log row and one PDF version row.
 *
 * @author birdbro
 */
public interface PathologyService {

    /** Reads the face without creating a row; no record answers every field null. */
    PathologyFace read(Integer orderId);

    /** Saves the full record under IN_DIAGNOSIS + lock owner. */
    PathologyFace save(Integer orderId, PathologySaveRequest request);

    /** Saves only the result section on COMPLETED/PRINTED and re-archives the PDF. */
    PathologyFace backfill(Integer orderId, PathologyBackfillRequest request);
}
