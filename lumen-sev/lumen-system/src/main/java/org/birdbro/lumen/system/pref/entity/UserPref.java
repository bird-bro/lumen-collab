package org.birdbro.lumen.system.pref.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.birdbro.common.core.base.EntityBase;

/**
 * One per-user preference row (report-print-template task 2.1, design D6): the
 * generic KV store - (user_id, pref_key) is UNIQUE (PUT upserts; nothing in this
 * domain soft-deletes a row). The value rides as its string form; the server-side
 * registry ({@code UserPrefRegistry}) owns each key's allowed set.
 *
 * @author birdbro
 */
@TableName("user_pref")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UserPref extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** 归属用户 (user_info.uid 逻辑引用) - the row is invisible to every other uid. */
    private Integer userId;

    /** 偏好键 (e.g. us.report.editorFontSize - a registry member). */
    private String prefKey;

    /** 偏好值 (the registry's allowed-set string form). */
    private String prefValue;
}
