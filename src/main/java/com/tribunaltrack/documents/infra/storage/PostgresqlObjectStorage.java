package com.tribunaltrack.documents.infra.storage;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import org.springframework.jdbc.core.JdbcTemplate;

/** Stores document bytes in the same transaction as their version metadata. */
final class PostgresqlObjectStorage implements ObjectStorage {

    private final JdbcTemplate jdbc;

    PostgresqlObjectStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void put(StorageKey key, byte[] content) {
        jdbc.update("""
                INSERT INTO document_objects (object_key, content) VALUES (?, ?)
                """, key.value(), content);
    }

    @Override
    public byte[] get(StorageKey key) {
        return jdbc.queryForObject("SELECT content FROM document_objects WHERE object_key = ?",
                (row, index) -> row.getBytes("content"), key.value());
    }
}
