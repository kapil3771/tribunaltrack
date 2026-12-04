package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;

/** Road geometry, scene classification and the detailed site-plan snapshot. */
public record SitePlan(Long id, Long caseId, LocalDate preparationDate, String collisionFromType,
        String roadDirection, Integer numberOfLanes, String roadWidth, String areaType,
        String roadOwningAgency, String structureType, String roadSurfaceType,
        String surfaceCondition, String carriagewayType, String accidentLocation,
        String horizontalCurve, String verticalCurve, String junctionType, String junctionControl,
        String sightDistance, String speedLimit, String roadMargins, String terrainType,
        String surfaceGradientType, Boolean physicalDividerBarrier, String medianType,
        String pedestrianInfrastructure, Boolean ongoingRoadWork, String roadMarkings,
        String roadSignBoard, String roadAccidentFactors, String detailedSitePlan) {
    public SitePlan {
        if (caseId == null) throw new ValidationException("A site plan must belong to a case");
    }
    public static SitePlan record(Long caseId, LocalDate preparationDate, String collisionFromType,
            String roadDirection, Integer numberOfLanes, String roadWidth, String areaType,
            String roadOwningAgency, String structureType, String roadSurfaceType,
            String surfaceCondition, String carriagewayType, String accidentLocation,
            String horizontalCurve, String verticalCurve, String junctionType, String junctionControl,
            String sightDistance, String speedLimit, String roadMargins, String terrainType,
            String surfaceGradientType, Boolean physicalDividerBarrier, String medianType,
            String pedestrianInfrastructure, Boolean ongoingRoadWork, String roadMarkings,
            String roadSignBoard, String roadAccidentFactors, String detailedSitePlan) {
        return new SitePlan(null, caseId, preparationDate, collisionFromType, roadDirection,
                numberOfLanes, roadWidth, areaType, roadOwningAgency, structureType,
                roadSurfaceType, surfaceCondition, carriagewayType, accidentLocation,
                horizontalCurve, verticalCurve, junctionType, junctionControl, sightDistance,
                speedLimit, roadMargins, terrainType, surfaceGradientType, physicalDividerBarrier,
                medianType, pedestrianInfrastructure, ongoingRoadWork, roadMarkings, roadSignBoard,
                roadAccidentFactors, detailedSitePlan);
    }
}
