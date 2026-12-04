package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;

@Entity @Table(name="hospitals")
public class HospitalJpaEntity extends BaseEntity {
    @Column(nullable=false) String name; @Column(columnDefinition="text") String address; @Column(name="doctor_name") String doctorName;
    @Column(name="pmjay_empanelled") Boolean pmjayEmpanelled; String state; String district; String pincode;
    @Column(name="hospital_type") String hospitalType; String mobile; String email;
    @Column(name="police_district") String policeDistrict; @Column(name="police_station") String policeStation;
}
