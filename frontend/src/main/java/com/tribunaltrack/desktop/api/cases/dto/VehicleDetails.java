package com.tribunaltrack.desktop.api.cases.dto;

public record VehicleDetails(String registrationNumber, boolean offending,
                             Long driverPersonId, Long ownerPersonId) {}
