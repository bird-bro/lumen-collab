package org.birdbro.lumen.system.setting.entity;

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
 * The per-modality report partition strategy row (report-partition-sev task 2.1;
 * coordination doc 2026-12-30): the table holds MERGE rows ONLY - a modality with no
 * row resolves to SPLIT_ALL (the no-configuration default), so the switch-off path
 * soft-deletes the row.
 *
 * @author birdbro
 */
@TableName("report_partition_strategy")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportPartitionStrategy extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The dict-1024 modality token this row scopes (one live row per modality). */
    private String modality;

    /** The strategy token: MERGE_ALL | SPLIT_ALL (only MERGE_ALL rows persist). */
    private String strategy;
}
