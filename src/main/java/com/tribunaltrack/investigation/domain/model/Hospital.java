package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;

/** Hospital/facility register used by treatment records. */
public record Hospital(Long id, String name, String address, String doctorName, Boolean pmjayEmpanelled,
        String state, String district, String pincode, String hospitalType, String mobile,
        String email, String policeDistrict, String policeStation) {
    public Hospital {
        if (name == null || name.isBlank()) throw new ValidationException("Hospital name is required");
    }
    public static Hospital record(String name, String address, String doctorName,
            Boolean pmjayEmpanelled, String state, String district, String pincode,
            String hospitalType, String mobile, String email, String policeDistrict,
            String policeStation) {
        return new Hospital(null, name, address, doctorName, pmjayEmpanelled, state, district,
                pincode, hospitalType, mobile, email, policeDistrict, policeStation);
    }
}
