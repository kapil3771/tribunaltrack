package com.tribunaltrack.reference.api;

import com.tribunaltrack.reference.api.dto.DirectionCatalogueResponse;
import com.tribunaltrack.reference.api.dto.DocumentChecklistItemResponse;
import com.tribunaltrack.reference.api.dto.InjuryNatureResponse;
import com.tribunaltrack.reference.api.dto.MacadFeatureResponse;
import com.tribunaltrack.reference.api.dto.OffenceSectionResponse;
import com.tribunaltrack.reference.api.dto.RoadClassificationResponse;
import com.tribunaltrack.reference.api.dto.VehicleTypeResponse;
import java.util.List;

/**
 * Read-only reference-data surface (Blueprint §2 {@code ReferenceApi}, §7
 * {@code Reference/* GET}, §6 {@code ReferenceDataService}).
 *
 * <p>Every catalogue is returned in its authoritative printed order, so clients
 * may rely on array order; no sort parameter and no filter parameters exist.
 * There is no write operation: the Blueprint defines no administrative
 * master-data endpoint.
 */
public interface ReferenceApi {

    List<VehicleTypeResponse> vehicleTypes();

    List<RoadClassificationResponse> roadClassifications();

    List<OffenceSectionResponse> offenceSections();

    List<InjuryNatureResponse> injuryNatures();

    List<DirectionCatalogueResponse> directions();

    List<DocumentChecklistItemResponse> documentChecklistItems();

    List<MacadFeatureResponse> macadFeatures();
}
