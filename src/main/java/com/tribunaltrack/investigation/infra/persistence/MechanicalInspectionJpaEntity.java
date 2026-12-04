package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="mechanical_inspections")
public class MechanicalInspectionJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false) Long caseId; @Column(name="vehicle_id",nullable=false,unique=true) Long vehicleId;
    @Column(name="inspection_date") LocalDate inspectionDate; @Column(name="inspector_name") String inspectorName;
    @Column(name="inspector_registration_no") String inspectorRegistrationNo; @Column(name="signature_date") LocalDate signatureDate;
    @Column(name="inspection_location") String inspectionLocation; @Column(name="paint_transfer_found") Boolean paintTransferFound;
    @Column(name="paint_transfer_colour") String paintTransferColour; @Column(name="paint_transfer_location") String paintTransferLocation;
    @Column(name="scratch_type") String scratchType; @Column(name="scratch_location") String scratchLocation;
    @Column(name="point_of_impact") String pointOfImpact; @Column(name="steering_condition") String steeringCondition;
    @Column(name="wheels_condition") String wheelsCondition; @Column(name="damage_description",columnDefinition="text") String damageDescription;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name="findings_json",columnDefinition="jsonb") String findingsJson;
}
