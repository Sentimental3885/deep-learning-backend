package com.sentiexception.auth.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AuthProperties.class, EmailCodeProperties.class})
public class AuthConfiguration {
    @Bean(defaultCandidate = false)
    public ThreadPoolTaskExecutor recoveryExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("password-recovery-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(64);
        return executor;
    }

    @Bean
    public Clock authClock() {
        return Clock.systemUTC();
    }
}
