package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.Award; import java.util.*;
public interface AwardRepository {Award save(Award award);Optional<Award> findById(Long id);Optional<Award> findByCaseId(Long caseId);List<Award> findAll();}
