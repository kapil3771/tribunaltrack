package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;

@Entity @Table(name="accident_details")
public class AccidentDetailJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false,unique=true) Long caseId;
    String severity; @Column(name="collision_type") String collisionType; @Column(name="collision_nature") String collisionNature;
    @Column(name="initial_observation",columnDefinition="text") String initialObservation;
    @Column(name="weather_condition") String weatherCondition; @Column(name="light_condition") String lightCondition;
    @Column(name="accident_spot") String accidentSpot; String visibility;
    @Column(name="load_condition_1") String loadCondition1; @Column(name="load_condition_2") String loadCondition2;
    @Column(name="road_classification") String roadClassification; @Column(name="local_body") String localBody;
}
