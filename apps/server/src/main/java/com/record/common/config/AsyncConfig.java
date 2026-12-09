package com.record.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步执行配置。
 * <p>当前用途：提醒通道投递（IM webhook）在事务提交后异步发送，
 * 不阻塞定时任务主流程；发送失败只记日志+回写投递状态，不影响站内信。</p>
 * <p>线程池用有界队列 + CallerRunsPolicy：队列满时回退到调用线程执行，
 * 保证任务不静默丢失（个人项目流量低，回退可接受）。</p>
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /** 通知投递线程池（bean 名与 @Async 引用一致）。 */
    public static final String NOTIFY_EXECUTOR = "notifyExecutor";

    @Bean(NOTIFY_EXECUTOR)
    public Executor notifyExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("notify-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 关闭时等待在途任务完成，避免投递记录停在 PENDING
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
