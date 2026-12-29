package org.birdbro.lumen.system.setting.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import org.birdbro.lumen.system.setting.dto.BodyMapItem;
import org.birdbro.lumen.system.setting.dto.LesionTagItem;
import org.birdbro.lumen.system.setting.dto.LesionTagSaveRequest;

/**
 * Body base-map and lesion-tag configuration. Deletes ride soft-delete, and a body
 * delete cascades both config families in the caller's transaction.
 *
 * @author birdbro
 */
public interface BodyMapConfigService {

    /** Live base maps and tags for the modality, body anchors included. */
    List<BodyMapItem> list(String modality);

    /** Upserts the one live base-map url for the body. */
    Boolean upsertMap(Integer bodyId, MultipartFile file);

    /** Soft-deletes the body's live base-map row; tags remain configured. */
    Boolean deleteMap(Integer bodyId);

    /** Live tags for one body, sortNo/id ascending. */
    List<LesionTagItem> listTags(Integer bodyId);

    /** Creates a tag after the body, palette and live-name guards. */
    LesionTagItem createTag(LesionTagSaveRequest request);

    /** Full-replaces a tag after the body, palette and live-name guards. */
    LesionTagItem updateTag(Integer id, LesionTagSaveRequest request);

    /** Soft-deletes one tag. */
    Boolean deleteTag(Integer id);

    /** Soft-deletes both config families for the body (body-delete cascade). */
    Boolean deleteByBodyId(Integer bodyId);
}
