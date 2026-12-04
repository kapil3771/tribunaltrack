package com.tribunaltrack.workflow.domain.repository;
import com.tribunaltrack.workflow.domain.model.ExtensionRequest; import java.util.List; import java.util.Optional;
public interface ExtensionRequestRepository { ExtensionRequest save(ExtensionRequest request); Optional<ExtensionRequest> findById(Long id); List<ExtensionRequest> findByCaseId(Long caseId); }
