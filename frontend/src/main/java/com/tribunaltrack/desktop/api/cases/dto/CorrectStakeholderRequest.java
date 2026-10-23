package com.tribunaltrack.desktop.api.cases.dto;

public record CorrectStakeholderRequest(String name, String address, String mobile, String email,
                                       String reason, Long evidenceDocumentId) {}
