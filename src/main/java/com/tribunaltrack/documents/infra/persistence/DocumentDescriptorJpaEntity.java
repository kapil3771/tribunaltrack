package com.tribunaltrack.documents.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity @Table(name="documents")
public class DocumentDescriptorJpaEntity extends BaseEntity {
 @Column(name="case_id",nullable=false) Long caseId; @Column(name="document_category",nullable=false,length=50) String category;
 @Column(nullable=false,length=200) String title; @Column(name="uploaded_by",nullable=false) Long uploadedBy;
 @Column(nullable=false,length=20) String status; @Column(name="latest_version_no",nullable=false) int latestVersionNumber;
 @Column(name="created_at_domain",nullable=false) Instant createdAtDomain;
 @Column(nullable=false,length=40) String visibility;
 @Column(name="insurance_policy_id") Long insurancePolicyId;
}
