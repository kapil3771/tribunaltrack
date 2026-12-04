package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.AwardDeposit; import java.util.Optional;
public interface AwardDepositRepository {AwardDeposit save(AwardDeposit deposit);Optional<AwardDeposit> findByAwardId(Long awardId);}
