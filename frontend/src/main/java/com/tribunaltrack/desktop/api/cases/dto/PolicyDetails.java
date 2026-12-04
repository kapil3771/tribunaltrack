package com.tribunaltrack.desktop.api.cases.dto;

public record PolicyDetails(Long vehicleId, String policyNumber, String period,
                            String insurerName, String insurerAddress) {}
