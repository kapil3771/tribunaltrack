package com.tribunaltrack.postaward.domain.repository;

import com.tribunaltrack.postaward.domain.model.PostAwardObligation;
import java.util.List;
import java.util.Optional;

public interface PostAwardObligationRepository {

    PostAwardObligation save(PostAwardObligation obligation);

    Optional<PostAwardObligation> findById(Long id);

    List<PostAwardObligation> findByCaseId(Long caseId);

    List<PostAwardObligation> findByAwardId(Long awardId);
}
