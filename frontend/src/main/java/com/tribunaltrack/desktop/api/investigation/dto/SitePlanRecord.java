package com.tribunaltrack.desktop.api.investigation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Site-plan snapshot returned by {@code GET /api/v1/cases/{caseId}/site-plan}. Field names
 * mirror the backend {@code investigation.domain.model.SitePlan} record exactly. The backend
 * omits null fields (Jackson {@code non_null} inclusion).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SitePlanRecord(
        Long id,
        Long caseId,
        LocalDate preparationDate,
        String collisionFromType,
        String roadDirection,
        Integer numberOfLanes,
        String roadWidth,
        String areaType,
        String roadOwningAgency,
        String structureType,
        String roadSurfaceType,
        String surfaceCondition,
        String carriagewayType,
        String accidentLocation,
        String horizontalCurve,
        String verticalCurve,
        String junctionType,
        String junctionControl,
        String sightDistance,
        String speedLimit,
        String roadMargins,
        String terrainType,
        String surfaceGradientType,
        Boolean physicalDividerBarrier,
        String medianType,
        String pedestrianInfrastructure,
        Boolean ongoingRoadWork,
        String roadMarkings,
        String roadSignBoard,
        String roadAccidentFactors,
        String detailedSitePlan) {
}
