package org.birdbro.lumen.core.report.service;

import org.springframework.web.multipart.MultipartFile;

import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.dto.ReportScopeDeviceResult;
import org.birdbro.lumen.core.report.dto.ReportSketchSnapshotResult;

/**
 * The stage-D special-content kernel seams: the sketch snapshot and 镜号 write both
 * ride the draft-save envelope; the department host supplies the HTTP face.
 *
 * @author birdbro
 */
public interface ReportSpecialContentService {

    /**
     * Stores the composited body-map image through the capture file-storage seam and
     * its url on the instance in one call.
     *
     * @param orderId the order id whose report stores the sketch
     * @param file    the multipart composited snapshot
     * @return the stored url face
     */
    ReportSketchSnapshotResult uploadSketch(Integer orderId, MultipartFile file);

    /**
     * Validates and stores the selected endoscope, or clears both columns when the id
     * is null. The order's registered device is never touched.
     *
     * @param orderId  the order id whose report stores 镜号
     * @param deviceId the ENDO device id, or null to clear
     * @return the stored snapshot face
     */
    ReportScopeDeviceResult setScopeDevice(Integer orderId, Integer deviceId);
}
