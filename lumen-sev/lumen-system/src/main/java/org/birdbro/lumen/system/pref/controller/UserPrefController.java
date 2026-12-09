package org.birdbro.lumen.system.pref.controller;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.common.core.pojo.user.UserHeader;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;
import org.birdbro.lumen.system.pref.dto.UserPrefSaveRequest;
import org.birdbro.lumen.system.pref.dto.UserPrefView;
import org.birdbro.lumen.system.pref.service.UserPrefService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The per-user preference surface (report-print-template task 2.1, design D6):
 * SELF-SERVICE endpoints under {@code /api/v1/system/user-prefs/{key}} -
 * authenticated-only WITHOUT a permission family (the saved-search precedent:
 * personal data, no admin perms to invent). The uid comes ONLY from the session
 * identity (the UserHeaderBridgeFilter-derived header) - never the body, never the
 * path.
 *
 * @author birdbro
 */
@Api(tags = "用户偏好")
@RestController
@RequestMapping("/api/v1/system/user-prefs")
public class UserPrefController {

    private final UserPrefService userPrefService;

    public UserPrefController(UserPrefService userPrefService) {
        this.userPrefService = userPrefService;
    }

    /** Reads the current user's value; an absent row carries null (NOT an error). */
    @ApiOperation("读取当前用户的偏好值（无行时 value 为 null，客户端应用默认）")
    @GetMapping("/{key}")
    public UserPrefView get(@PathVariable String key) {
        return userPrefService.get(currentUid(), key);
    }

    /** Upserts the current user's value (the registry validates key + allowed set). */
    @ApiOperation("保存当前用户的偏好值（注册表校验键与允许集）")
    @PutMapping("/{key}")
    public UserPrefView save(@PathVariable String key,
            @RequestBody UserPrefSaveRequest request) {
        return userPrefService.save(currentUid(), key, request.getValue());
    }

    /** The session identity (the SearchFilterController precedent - fail loudly on
     *  a header-less session; the JWT filter guarantees it on authenticated routes). */
    private Integer currentUid() {
        UserHeader header = SecurityUtils.getUserHeader();
        if (header == null || header.getUid() == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "当前会话缺少用户身份");
        }
        return header.getUid();
    }
}
