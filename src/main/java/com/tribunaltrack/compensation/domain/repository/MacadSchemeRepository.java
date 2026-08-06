package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.MacadScheme; import java.util.Optional;
public interface MacadSchemeRepository {MacadScheme save(MacadScheme scheme);Optional<MacadScheme> findByAwardId(Long awardId);}
