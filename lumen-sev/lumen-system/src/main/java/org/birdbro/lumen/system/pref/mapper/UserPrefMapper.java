package org.birdbro.lumen.system.pref.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.birdbro.lumen.system.pref.entity.UserPref;

/**
 * MyBatis-Plus mapper for the per-user preference table (report-print-template task
 * 2.1). BASE-MAPPER ONLY - every access is uid-scoped at the service layer; the
 * (user_id, pref_key) unique index backstops the upsert.
 *
 * @author birdbro
 */
public interface UserPrefMapper extends BaseMapper<UserPref> {
}
