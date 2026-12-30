package org.birdbro.lumen.system.manage.controller;

import java.util.List;

import org.birdbro.lumen.system.manage.dto.UserInternalSummary;
import org.birdbro.lumen.system.manage.service.UserInfoService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL user-directory read (us-order-registrar-column task 1.2; spec delta
 * us-station "Registration Surface" registrarName) - the machine-facing users family
 * for service-to-service consumers (the US station's 检查医生 column reads the order's
 * create_by registrar name). Sits OUTSIDE the JWT permission gates (the permit-all
 * list) and behind the shared {@code X-Internal-Key} interceptor (the
 * {@code InternalRoomController} family precedent - registered by the NEW
 * {@code InternalUserApiWebConfig}, a MANAGE-DOMAIN configurer, NOT an edit of the
 * room configurer nor the copied framework WebMvcConfig); the console user endpoints
 * are UNTOUCHED and stay JWT + perm gated. Payloads ride the unified envelope via the
 * copied {@code GlobalResponseAdvice} (the {@code R<...>} wire shape the Feign clients
 * read).
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/system/internal/users")
public class InternalUserController {

    private final UserInfoService userInfoService;

    public InternalUserController(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

    @ApiOperation("用户姓名批量解析（内部服务专用，X-Internal-Key 门控；缺失/已删 uid 省略）")
    @GetMapping("/list")
    public List<UserInternalSummary> list(@RequestParam("ids") List<Integer> ids) {
        return userInfoService.listInternalByIds(ids);
    }

    /**
     * The enabled user directory (us-report-record-doctor-sev task 2.1): the report
     * workbench's picker source. Stays behind the SAME X-Internal-Key gate as the
     * by-id resolution; the console user endpoints are untouched.
     *
     * @return enabled users ordered by id
     */
    @ApiOperation("启用用户目录（内部服务专用，X-Internal-Key 门控）")
    @GetMapping("/enabled")
    public List<UserInternalSummary> listEnabled() {
        return userInfoService.listInternalEnabled();
    }
}
