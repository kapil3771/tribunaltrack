package com.tribunaltrack.reference.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repositories for the seven reference catalogues. Each finder
 * returns the catalogue in authoritative printed order.
 */
interface VehicleTypeJpaRepository extends JpaRepository<VehicleTypeJpaEntity, Long> {

    List<VehicleTypeJpaEntity> findAllByOrderBySortOrderAsc();
}

interface RoadClassificationJpaRepository extends JpaRepository<RoadClassificationJpaEntity, Long> {

    List<RoadClassificationJpaEntity> findAllByOrderBySortOrderAsc();
}

interface InjuryNatureJpaRepository extends JpaRepository<InjuryNatureJpaEntity, Long> {

    List<InjuryNatureJpaEntity> findAllByOrderBySortOrderAsc();
}

interface OffenceSectionJpaRepository extends JpaRepository<OffenceSectionJpaEntity, Long> {

    List<OffenceSectionJpaEntity> findAllByOrderBySortOrderAsc();
}

interface DirectionCatalogueJpaRepository extends JpaRepository<DirectionCatalogueJpaEntity, Long> {

    List<DirectionCatalogueJpaEntity> findAllByOrderBySortOrderAsc();
}

interface DocumentChecklistItemJpaRepository extends JpaRepository<DocumentChecklistItemJpaEntity, Long> {

    List<DocumentChecklistItemJpaEntity> findAllByOrderBySortOrderAsc();
}

interface MacadFeatureJpaRepository extends JpaRepository<MacadFeatureJpaEntity, Long> {

    List<MacadFeatureJpaEntity> findAllByOrderBySortOrderAsc();
}
