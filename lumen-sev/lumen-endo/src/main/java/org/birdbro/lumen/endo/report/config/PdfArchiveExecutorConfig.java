package org.birdbro.lumen.endo.report.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The PDF archive's dedicated single worker (2026-12-10: the sign/compound-print
 * response must not wait for the render chain - the image embedding + the sidecar
 * roundtrip are heavyweight). Archives serialize one-at-a-time on this worker; a
 * saturated queue falls back to CALLER-RUNS (the response waits again - bounded
 * backpressure, never a dropped archive).
 *
 * @author birdbro
 */
@Configuration
public class PdfArchiveExecutorConfig {

    @Bean(name = "pdfArchiveExecutor")
    public Executor pdfArchiveExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("pdf-archive-");
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(32);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
