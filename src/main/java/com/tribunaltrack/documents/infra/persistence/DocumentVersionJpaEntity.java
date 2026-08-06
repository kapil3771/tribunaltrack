package com.tribunaltrack.documents.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity @Table(name="document_versions")
public class DocumentVersionJpaEntity extends BaseEntity {
 @Column(name="document_id",nullable=false) Long documentId; @Column(name="version_no",nullable=false) int versionNumber;
 @Column(name="original_filename",nullable=false,length=255) String originalFilename; @Column(name="mime_type",nullable=false,length=100) String mimeType;
 @Column(name="size_bytes",nullable=false) long sizeBytes; @Column(name="object_key",nullable=false,length=500,unique=true) String objectKey;
 @Column(name="sha256_hash",nullable=false,length=64) String hash; @Column(name="uploaded_by",nullable=false) Long uploadedBy;
 @Column(name="uploaded_at",nullable=false) Instant uploadedAt;
}
