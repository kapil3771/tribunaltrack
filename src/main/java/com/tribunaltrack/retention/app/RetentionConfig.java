package com.tribunaltrack.retention.app;

import com.tribunaltrack.retention.app.port.RetentionExecutionPort;
import com.tribunaltrack.retention.infra.NoOpRetentionExecutionPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the retention policy engine and its no-op default execution port (SEC-004). */
@Configuration
@EnableConfigurationProperties(RetentionProperties.class)
public class RetentionConfig {

    @Bean
    public RetentionPolicyEngine retentionPolicyEngine(RetentionProperties properties) {
        return new RetentionPolicyEngine(properties);
    }

    @Bean
    @ConditionalOnMissingBean(RetentionExecutionPort.class)
    public RetentionExecutionPort retentionExecutionPort() {
        return new NoOpRetentionExecutionPort();
    }
}
