package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="site_plans")
public class SitePlanJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false,unique=true) Long caseId; @Column(name="preparation_date") LocalDate preparationDate;
    @Column(name="collision_from_type") String collisionFromType; @Column(name="road_direction") String roadDirection;
    @Column(name="number_of_lanes") Integer numberOfLanes; @Column(name="road_width") String roadWidth; @Column(name="area_type") String areaType;
    @Column(name="road_owning_agency") String roadOwningAgency; @Column(name="structure_type") String structureType;
    @Column(name="road_surface_type") String roadSurfaceType; @Column(name="surface_condition") String surfaceCondition;
    @Column(name="carriageway_type") String carriagewayType; @Column(name="accident_location") String accidentLocation;
    @Column(name="horizontal_curve") String horizontalCurve; @Column(name="vertical_curve") String verticalCurve;
    @Column(name="junction_type") String junctionType; @Column(name="junction_control") String junctionControl;
    @Column(name="sight_distance") String sightDistance; @Column(name="speed_limit") String speedLimit;
    @Column(name="road_margins",columnDefinition="text") String roadMargins; @Column(name="terrain_type") String terrainType;
    @Column(name="surface_gradient_type") String surfaceGradientType; @Column(name="physical_divider_barrier") Boolean physicalDividerBarrier;
    @Column(name="median_type") String medianType; @Column(name="pedestrian_infrastructure") String pedestrianInfrastructure;
    @Column(name="ongoing_road_work") Boolean ongoingRoadWork; @Column(name="road_markings") String roadMarkings;
    @Column(name="road_sign_board") String roadSignBoard; @Column(name="road_accident_factors",columnDefinition="text") String roadAccidentFactors;
    @Column(name="detailed_site_plan",columnDefinition="text") String detailedSitePlan;
}
