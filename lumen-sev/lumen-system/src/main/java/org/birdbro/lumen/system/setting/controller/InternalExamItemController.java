package org.birdbro.lumen.system.setting.controller;

import java.util.List;

import org.birdbro.lumen.system.setting.dto.ExamItemInternalSummary;
import org.birdbro.lumen.system.setting.service.ExamItemService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL exam-item catalog read (us-order-type-body-projection task 1.3; design
 * D1; spec delta us-worklist "Order Surface" examType/examBody) - the machine-facing
 * exam-items family for service-to-service consumers (the US station's order page
 * projects 检查类型/检查部位 onto the order rows). Sits OUTSIDE the JWT permission
 * gates (the permit-all list) and behind the shared {@code X-Internal-Key}
 * interceptor (the {@code InternalUserController} family precedent - registered by
 * the NEW setting-domain {@code InternalExamItemApiWebConfig}, NOT an edit of the
 * manage configurers nor the copied framework WebMvcConfig); the console exam-item
 * endpoints are UNTOUCHED and stay JWT + perm gated. Payloads ride the unified
 * envelope via the copied {@code GlobalResponseAdvice} (the {@code R<...>} wire shape
 * the Feign clients read).
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/setting/internal/exam-items")
public class InternalExamItemController {

    private final ExamItemService examItemService;

    public InternalExamItemController(ExamItemService examItemService) {
        this.examItemService = examItemService;
    }

    @ApiOperation("检查项目批量解析（内部服务专用，X-Internal-Key 门控；缺失/已删 id 省略）")
    @GetMapping("/list")
    public List<ExamItemInternalSummary> list(@RequestParam("ids") List<Integer> ids) {
        return examItemService.listInternalByIds(ids);
    }
}
