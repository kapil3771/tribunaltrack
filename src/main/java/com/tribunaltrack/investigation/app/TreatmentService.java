package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.HospitalDetails;
import com.tribunaltrack.investigation.app.InvestigationCommands.TreatmentDetails;
import com.tribunaltrack.investigation.domain.model.Hospital;
import com.tribunaltrack.investigation.domain.model.TreatmentRecord;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.HospitalRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.TreatmentRecordRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TreatmentService {
    private final CaseAccessService caseAccess; private final PersonRepository persons; private final HospitalRepository hospitals; private final TreatmentRecordRepository treatments;
    public TreatmentService(CaseAccessService caseAccess, PersonRepository persons, HospitalRepository hospitals, TreatmentRecordRepository treatments) { this.caseAccess=caseAccess; this.persons=persons; this.hospitals=hospitals; this.treatments=treatments; }
    @Transactional public Hospital createHospital(HospitalDetails d) { return hospitals.save(Hospital.record(d.name(), d.address(), d.doctorName(), d.pmjayEmpanelled(), d.state(), d.district(), d.pincode(), d.hospitalType(), d.mobile(), d.email(), d.policeDistrict(), d.policeStation())); }
    @Transactional(readOnly=true) public List<Hospital> listHospitals() { return hospitals.findAll(); }
    @Transactional public TreatmentRecord create(Long caseId, TreatmentDetails d) {
        InvestigationGuard.requireCase(caseAccess, caseId); InvestigationGuard.requirePerson(persons, d.personId(), caseId);
        if (d.hospitalId()!=null && hospitals.findById(d.hospitalId()).isEmpty()) throw ResourceNotFoundException.of("Hospital", d.hospitalId());
        InvestigationGuard.requireJson(d.clinicalFindingsJson(), "clinicalFindingsJson");
        return treatments.save(TreatmentRecord.record(caseId, d.personId(), d.hospitalId(), d.patientType(), d.patientName(), d.patientAge(), d.gender(), d.accidentRegisterNumber(), d.injurySeverity(), d.treatmentDate(), d.clinicalFindingsJson(), d.injuryHistory(), d.injuryDetails(), d.doctorName(), d.doctorRegistrationNo(), d.conditionAtAdmission(), d.treatmentGiven(), d.conditionAtDischarge(), d.dischargeAdvice(), d.remarks()));
    }
    @Transactional(readOnly=true) public List<TreatmentRecord> list(Long caseId) { InvestigationGuard.requireCase(caseAccess, caseId); return treatments.findTreatmentByCaseId(caseId); }
}
