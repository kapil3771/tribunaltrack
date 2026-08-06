package com.tribunaltrack.workflow.domain.repository;
import com.tribunaltrack.workflow.domain.model.ComplianceLog; import java.util.List;
public interface ComplianceLogRepository { ComplianceLog save(ComplianceLog log); List<ComplianceLog> findByCaseId(Long caseId); }
