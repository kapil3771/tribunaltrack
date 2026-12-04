package com.tribunaltrack.reference.api;

import com.tribunaltrack.reference.api.dto.DirectionCatalogueResponse;
import com.tribunaltrack.reference.api.dto.DocumentChecklistItemResponse;
import com.tribunaltrack.reference.api.dto.InjuryNatureResponse;
import com.tribunaltrack.reference.api.dto.MacadFeatureResponse;
import com.tribunaltrack.reference.api.dto.OffenceSectionResponse;
import com.tribunaltrack.reference.api.dto.RoadClassificationResponse;
import com.tribunaltrack.reference.api.dto.VehicleTypeResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only reference resource (Blueprint §7: {@code Reference/* GET}).
 *
 * <p>Seven catalogues, one GET each, no filters, and no write verb: the Blueprint
 * defines no administrative master-data endpoint. {@code REFERENCE_READ} is
 * convention-derived (the {@code CONTEXT_ACTION} pattern used by every other
 * context); the Blueprint names no reference permission code.
 */
@RestController
@RequestMapping("/api/v1/reference")
public class ReferenceController {

    private final ReferenceApi reference;

    public ReferenceController(ReferenceApi reference) {
        this.reference = reference;
    }

    @GetMapping("/vehicle-types")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<VehicleTypeResponse> vehicleTypes() {
        return reference.vehicleTypes();
    }

    @GetMapping("/road-classifications")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<RoadClassificationResponse> roadClassifications() {
        return reference.roadClassifications();
    }

    @GetMapping("/offence-sections")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<OffenceSectionResponse> offenceSections() {
        return reference.offenceSections();
    }

    @GetMapping("/injury-natures")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<InjuryNatureResponse> injuryNatures() {
        return reference.injuryNatures();
    }

    @GetMapping("/directions")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<DirectionCatalogueResponse> directions() {
        return reference.directions();
    }

    @GetMapping("/document-checklist-items")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<DocumentChecklistItemResponse> documentChecklistItems() {
        return reference.documentChecklistItems();
    }

    @GetMapping("/macad-features")
    @PreAuthorize("hasAuthority('REFERENCE_READ')")
    public List<MacadFeatureResponse> macadFeatures() {
        return reference.macadFeatures();
    }
}
