package org.birdbro.lumen.feign.system;

import org.birdbro.common.core.R;

import org.springframework.stereotype.Component;

/**
 * The fallback of the print-template internal contract (report-print-template batch
 * 3): BOTH reads degrade to null data - never a fabricated config or shell. The print
 * VIEW degrades to config-less report data (the renderer reads defensively); the PDF
 * archive fail-closes on the omission and records the failure state on the print log
 * (print itself never refuses - the pipeline is runtime-optional, design D2).
 *
 * @author birdbro
 */
@Component
public class SettingPrintTemplateApiFallback implements SettingPrintTemplateApi {

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(SettingPrintTemplateApiFallback.class);

    @Override
    public R<PrintTemplateResolved> resolveInternal(Integer repTempId) {
        log.warn("打印模板解析内部读降级为 null（lumen-system 设置域不可达）: repTempId={}",
                repTempId);
        return R.ofSuccess(null);
    }

    @Override
    public R<String> getRendererShell() {
        log.warn("渲染器资产内部读降级为 null（lumen-system 设置域不可达，PDF 归档降级）");
        return R.ofSuccess(null);
    }
}
