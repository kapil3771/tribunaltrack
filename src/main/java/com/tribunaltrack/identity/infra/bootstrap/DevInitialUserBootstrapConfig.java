package com.tribunaltrack.identity.infra.bootstrap;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Wires the development-only initial-user bootstrap (see
 * {@link InitialUserProvisioner}). Gated behind the {@code dev} profile so the
 * runner bean is absent from every production context.
 */
@Configuration
@Profile("dev")
@EnableConfigurationProperties(InitialUserBootstrapProperties.class)
public class DevInitialUserBootstrapConfig {

    @Bean
    public ApplicationRunner initialUserBootstrapRunner(InitialUserProvisioner provisioner) {
        return args -> provisioner.provisionIfConfigured();
    }
}
