package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.reference.domain.model.DirectionCatalogue;
import com.tribunaltrack.reference.domain.model.DocumentChecklistItem;
import com.tribunaltrack.reference.domain.model.InjuryNature;
import com.tribunaltrack.reference.domain.model.MacadFeature;
import com.tribunaltrack.reference.domain.model.OffenceSection;
import com.tribunaltrack.reference.domain.model.RoadClassification;
import com.tribunaltrack.reference.domain.model.VehicleType;
import com.tribunaltrack.reference.domain.repository.ReferenceDataRepository;
import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA adapter for the reference catalogues (V10). Read-only: no save, update or
 * delete path exists, matching the read-only domain port.
 *
 * <p>The catalogue is small, fixed master data, so each method loads the whole
 * table in printed order and maps it to framework-free domain models.
 */
@Repository
public class ReferenceDataPersistenceAdapter implements ReferenceDataRepository {

    private final VehicleTypeJpaRepository vehicleTypes;
    private final RoadClassificationJpaRepository roadClassifications;
    private final InjuryNatureJpaRepository injuryNatures;
    private final OffenceSectionJpaRepository offenceSections;
    private final DirectionCatalogueJpaRepository directions;
    private final DocumentChecklistItemJpaRepository documentChecklistItems;
    private final MacadFeatureJpaRepository macadFeatures;

    public ReferenceDataPersistenceAdapter(VehicleTypeJpaRepository vehicleTypes,
            RoadClassificationJpaRepository roadClassifications, InjuryNatureJpaRepository injuryNatures,
            OffenceSectionJpaRepository offenceSections, DirectionCatalogueJpaRepository directions,
            DocumentChecklistItemJpaRepository documentChecklistItems, MacadFeatureJpaRepository macadFeatures) {
        this.vehicleTypes = vehicleTypes;
        this.roadClassifications = roadClassifications;
        this.injuryNatures = injuryNatures;
        this.offenceSections = offenceSections;
        this.directions = directions;
        this.documentChecklistItems = documentChecklistItems;
        this.macadFeatures = macadFeatures;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleType> vehicleTypes() {
        return vehicleTypes.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new VehicleType(row.getId(), CatalogueCode.of(row.code), row.name, row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoadClassification> roadClassifications() {
        return roadClassifications.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new RoadClassification(row.getId(), CatalogueCode.of(row.code), row.name,
                        row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InjuryNature> injuryNatures() {
        return injuryNatures.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new InjuryNature(row.getId(), CatalogueCode.of(row.code), row.name, row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OffenceSection> offenceSections() {
        return offenceSections.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new OffenceSection(row.getId(), CatalogueCode.of(row.code), row.statute, row.itemLabel,
                        row.sectionReference, row.offenceDescription, row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DirectionCatalogue> directions() {
        return directions.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new DirectionCatalogue(row.getId(), CatalogueCode.of(row.code), row.itemLabel,
                        row.defaultingParty, row.documentSought, row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentChecklistItem> documentChecklistItems() {
        return documentChecklistItems.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new DocumentChecklistItem(row.getId(), CatalogueCode.of(row.code), row.itemLabel,
                        row.grouping, row.documentName, row.sortOrder))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MacadFeature> macadFeatures() {
        return macadFeatures.findAllByOrderBySortOrderAsc().stream()
                .map(row -> new MacadFeature(row.getId(), CatalogueCode.of(row.code), row.itemNo,
                        row.schemeFeature, row.particularsDetails, row.sortOrder))
                .toList();
    }
}
