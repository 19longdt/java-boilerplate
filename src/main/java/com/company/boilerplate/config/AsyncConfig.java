package com.company.boilerplate.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Configures named {@link TaskExecutor} beans for I/O-bound and CPU-bound async work.
 *
 * <p>Annotate {@code @Async("ioTaskExecutor")} for network/database calls and
 * {@code @Async("cpuTaskExecutor")} for computation-heavy operations. The I/O pool is sized for
 * high concurrency; the CPU pool is bounded to {@code availableProcessors + 1} to avoid
 * context-switch overhead.
 *
 * <p>Virtual threads (Java 21): enable {@code spring.threads.virtual.enabled=true} in {@code
 * application.yml} to let Spring MVC and {@code @Async} default to virtual thread executors without
 * needing named beans.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    private static final int IO_CORE_POOL_SIZE = 10;
    private static final int IO_MAX_POOL_SIZE = 50;
    private static final int IO_QUEUE_CAPACITY = 100;
    private static final int CPU_QUEUE_CAPACITY = 50;
    private static final int CPU_POOL_OVERHEAD = 1;

    /**
     * I/O-bound thread pool for external API calls, messaging, and database I/O.
     *
     * @return configured task executor with {@code io-} prefixed thread names
     */
    @Bean("ioTaskExecutor")
    public TaskExecutor ioTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(IO_CORE_POOL_SIZE);
        executor.setMaxPoolSize(IO_MAX_POOL_SIZE);
        executor.setQueueCapacity(IO_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("io-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * CPU-bound thread pool sized to {@code availableProcessors + 1} to minimise context switching.
     *
     * @return configured task executor with {@code cpu-} prefixed thread names
     */
    @Bean("cpuTaskExecutor")
    public TaskExecutor cpuTaskExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        int poolSize = cores + CPU_POOL_OVERHEAD;
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(poolSize);
        executor.setMaxPoolSize(poolSize);
        executor.setQueueCapacity(CPU_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("cpu-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
