package com.tribunaltrack.investigation.domain.repository;

import com.tribunaltrack.investigation.domain.model.*;
import java.util.*;

public final class InvestigationRepositories {
    private InvestigationRepositories() {}
    public interface AccidentDetailRepository { Optional<AccidentDetail> findAccidentByCaseId(Long caseId); AccidentDetail save(AccidentDetail value); }
    public interface SitePlanRepository { Optional<SitePlan> findSitePlanByCaseId(Long caseId); SitePlan save(SitePlan value); }
    public interface MechanicalInspectionRepository { Optional<MechanicalInspection> findMechanicalById(Long id); List<MechanicalInspection> findMechanicalByCaseId(Long caseId); MechanicalInspection save(MechanicalInspection value); }
    public interface HospitalRepository { Optional<Hospital> findById(Long id); List<Hospital> findAll(); Hospital save(Hospital value); }
    public interface TreatmentRecordRepository { Optional<TreatmentRecord> findTreatmentById(Long id); List<TreatmentRecord> findTreatmentByCaseId(Long caseId); TreatmentRecord save(TreatmentRecord value); }
    public interface VerificationReportRepository { Optional<VerificationReport> findVerificationById(Long id); List<VerificationReport> findVerificationByCaseId(Long caseId); VerificationReport save(VerificationReport value); }
}
