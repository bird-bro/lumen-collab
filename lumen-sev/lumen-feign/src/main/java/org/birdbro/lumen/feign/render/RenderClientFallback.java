package org.birdbro.lumen.feign.render;

import org.springframework.stereotype.Component;

/**
 * The renderer-sidecar fallback (report-print-template design D2): answers
 * {@code null} = ARCHIVE-UNAVAILABLE - the production degrade point. The print
 * already succeeded (log row + status transition committed); the archive pipeline
 * records the failure state on the log row and a later print regenerates.
 *
 * @author birdbro
 */
@Component
public class RenderClientFallback implements RenderClient {

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(RenderClientFallback.class);

    @Override
    public byte[] render(String html) {
        log.warn("PDF 渲染服务不可达，归档降级（打印已成功，日志行记失败态，可重打印再生）");
        return null;
    }
}
