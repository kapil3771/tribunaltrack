package com.tribunaltrack.reference.app;

import com.tribunaltrack.reference.api.ReferenceApi;
import com.tribunaltrack.reference.api.dto.DirectionCatalogueResponse;
import com.tribunaltrack.reference.api.dto.DocumentChecklistItemResponse;
import com.tribunaltrack.reference.api.dto.InjuryNatureResponse;
import com.tribunaltrack.reference.api.dto.MacadFeatureResponse;
import com.tribunaltrack.reference.api.dto.OffenceSectionResponse;
import com.tribunaltrack.reference.api.dto.RoadClassificationResponse;
import com.tribunaltrack.reference.api.dto.VehicleTypeResponse;
import com.tribunaltrack.reference.domain.repository.ReferenceDataRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only reference-data service backing {@link ReferenceApi} (Blueprint §6
 * {@code ReferenceDataService}, §7 {@code Reference/* GET}).
 *
 * <p>Pure pass-through: the port already returns each catalogue in printed
 * order, so the service only maps domain models to response DTOs. No event is
 * published and no other bounded context is called — Reference/Master-Data is
 * an independent context in Sprint 11.
 */
@Service
public class ReferenceDataService implements ReferenceApi {

    private final ReferenceDataRepository reference;

    public ReferenceDataService(ReferenceDataRepository reference) {
        this.reference = reference;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleTypeResponse> vehicleTypes() {
        return reference.vehicleTypes().stream().map(VehicleTypeResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoadClassificationResponse> roadClassifications() {
        return reference.roadClassifications().stream().map(RoadClassificationResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OffenceSectionResponse> offenceSections() {
        return reference.offenceSections().stream().map(OffenceSectionResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InjuryNatureResponse> injuryNatures() {
        return reference.injuryNatures().stream().map(InjuryNatureResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DirectionCatalogueResponse> directions() {
        return reference.directions().stream().map(DirectionCatalogueResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentChecklistItemResponse> documentChecklistItems() {
        return reference.documentChecklistItems().stream().map(DocumentChecklistItemResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MacadFeatureResponse> macadFeatures() {
        return reference.macadFeatures().stream().map(MacadFeatureResponse::from).toList();
    }
}
