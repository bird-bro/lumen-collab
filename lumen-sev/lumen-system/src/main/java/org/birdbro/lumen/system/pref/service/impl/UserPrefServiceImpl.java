package org.birdbro.lumen.system.pref.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import cn.hutool.core.util.StrUtil;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.system.pref.dto.UserPrefView;
import org.birdbro.lumen.system.pref.entity.UserPref;
import org.birdbro.lumen.system.pref.mapper.UserPrefMapper;
import org.birdbro.lumen.system.pref.service.UserPrefService;
import org.birdbro.lumen.system.pref.service.support.UserPrefRegistry;
import org.springframework.stereotype.Service;

/**
 * Per-user preference implementation (report-print-template task 2.1, design D6).
 * Recorded decisions:
 *
 * <ol>
 *   <li>The registry gates BOTH directions: an unregistered key rejects on read too
 *       (a mistyped key must surface as A0400, never silently read as the default).</li>
 *   <li>Values compare in their exact string form - no trimming, no coercion beyond
 *       the JSON-number-to-string shape the DTO already carries.</li>
 *   <li>Save is an upsert (select-then-insert/update); the (user_id, pref_key) unique
 *       index backstops any concurrent double-insert.</li>
 * </ol>
 *
 * @author birdbro
 */
@Service
public class UserPrefServiceImpl implements UserPrefService {

    private final UserPrefMapper userPrefMapper;

    public UserPrefServiceImpl(UserPrefMapper userPrefMapper) {
        this.userPrefMapper = userPrefMapper;
    }

    @Override
    public UserPrefView get(Integer uid, String key) {
        requireRegistered(key);
        UserPref row = userPrefMapper.selectOne(new LambdaQueryWrapper<UserPref>()
                .eq(UserPref::getUserId, uid)
                .eq(UserPref::getPrefKey, key));
        return toView(key, row == null ? null : row.getPrefValue());
    }

    @Override
    public UserPrefView save(Integer uid, String key, String value) {
        requireRegistered(key);
        if (StrUtil.isBlank(value)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "pref value is required");
        }
        if (!UserPrefRegistry.allowedValues(key).contains(value)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "pref value not allowed for key " + key + ": " + value);
        }
        UserPref row = userPrefMapper.selectOne(new LambdaQueryWrapper<UserPref>()
                .eq(UserPref::getUserId, uid)
                .eq(UserPref::getPrefKey, key));
        if (row == null) {
            row = UserPref.builder().userId(uid).prefKey(key).prefValue(value).build();
            userPrefMapper.insert(row);
        } else {
            row.setPrefValue(value);
            userPrefMapper.updateById(row);
        }
        return toView(key, value);
    }

    // ---------------------------------------------------------------- helpers

    private void requireRegistered(String key) {
        if (!UserPrefRegistry.isRegistered(key)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "unregistered pref key: " + key);
        }
    }

    private UserPrefView toView(String key, String value) {
        return UserPrefView.builder().key(key).value(value).build();
    }
}
