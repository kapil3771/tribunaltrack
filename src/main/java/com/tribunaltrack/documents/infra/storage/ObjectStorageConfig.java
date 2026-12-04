package com.tribunaltrack.documents.infra.storage;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Selects exactly one {@link ObjectStorage} adapter from
 * {@code app.documents.storage.type}:
 *
 * <ul>
 *   <li>{@code memory} (default) — {@link InMemoryObjectStorage}, non-durable;
 *       intended for tests and local development.</li>
 *   <li>{@code filesystem} — {@link FilesystemObjectStorage} under
 *       {@code app.documents.storage.root}, durable across restarts.</li>
 *   <li>{@code postgresql} — {@link PostgresqlObjectStorage}, stored with the case database.</li>
 * </ul>
 *
 * <p>The adapters are gated on distinct values of the same property, so they
 * are mutually exclusive. Any other value activates neither bean and the context
 * fails fast on the missing {@code ObjectStorage} dependency instead of silently
 * falling back.
 */
@Configuration
public class ObjectStorageConfig {

    @Bean
    @ConditionalOnProperty(name = "app.documents.storage.type", havingValue = "filesystem")
    public ObjectStorage filesystemObjectStorage(Environment environment) {
        String root = environment.getProperty("app.documents.storage.root", "data/documents");
        return new FilesystemObjectStorage(Path.of(root));
    }

    @Bean
    @ConditionalOnProperty(name = "app.documents.storage.type", havingValue = "postgresql")
    public ObjectStorage postgresqlObjectStorage(JdbcTemplate jdbc) {
        return new PostgresqlObjectStorage(jdbc);
    }
}
