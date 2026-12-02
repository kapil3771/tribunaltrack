CREATE TABLE document_objects (
    object_key VARCHAR(500) PRIMARY KEY,
    content BYTEA NOT NULL,
    CONSTRAINT fk_document_object_version FOREIGN KEY (object_key)
        REFERENCES document_versions (object_key) ON DELETE CASCADE
        DEFERRABLE INITIALLY DEFERRED
);
