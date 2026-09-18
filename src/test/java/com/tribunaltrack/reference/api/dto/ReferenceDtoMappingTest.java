package com.tribunaltrack.reference.api.dto;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.reference.domain.model.DirectionCatalogue;
import com.tribunaltrack.reference.domain.model.DocumentChecklistItem;
import com.tribunaltrack.reference.domain.model.InjuryNature;
import com.tribunaltrack.reference.domain.model.MacadFeature;
import com.tribunaltrack.reference.domain.model.OffenceSection;
import com.tribunaltrack.reference.domain.model.RoadClassification;
import com.tribunaltrack.reference.domain.model.VehicleType;
import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import org.junit.jupiter.api.Test;

class ReferenceDtoMappingTest {

 @Test void mapsVehicleTypeWithoutExposingSortOrder() {
  VehicleTypeResponse response = VehicleTypeResponse.from(
    new VehicleType(7L, CatalogueCode.of("MOTORISED_2_WHEELER"), "Motorised 2-wheeler", 1));
  assertEquals(new VehicleTypeResponse(7L, "MOTORISED_2_WHEELER", "Motorised 2-wheeler"), response);
 }

 @Test void mapsRoadClassification() {
  assertEquals(new RoadClassificationResponse(2L, "NATIONAL_HIGHWAY", "National Highway"),
    RoadClassificationResponse.from(new RoadClassification(2L, CatalogueCode.of("NATIONAL_HIGHWAY"),
      "National Highway", 2)));
 }

 @Test void mapsInjuryNature() {
  assertEquals(new InjuryNatureResponse(2L, "GRIEVOUS", "Grievous"),
    InjuryNatureResponse.from(new InjuryNature(2L, CatalogueCode.of("GRIEVOUS"), "Grievous", 2)));
 }

 @Test void mapsOffenceSectionIncludingNullDescription() {
  OffenceSectionResponse printed = OffenceSectionResponse.from(new OffenceSection(23L,
    CatalogueCode.of("MV_ACT_1988_R"), "Motor Vehicles Act, 1988", "r", "Section 184", "Driving dangerously", 23));
  assertEquals(new OffenceSectionResponse(23L, "MV_ACT_1988_R", "Motor Vehicles Act, 1988", "r", "Section 184",
    "Driving dangerously"), printed);
  OffenceSectionResponse placeholder = OffenceSectionResponse.from(new OffenceSection(37L,
    CatalogueCode.of("MV_ACT_1988_FF"), "Motor Vehicles Act, 1988", "f.f", "Any other offence", null, 37));
  assertNull(placeholder.offenceDescription());
 }

 @Test void mapsDirectionCataloguePreservingPartyAndDocumentSought() {
  DirectionCatalogueResponse response = DirectionCatalogueResponse.from(new DirectionCatalogue(5L,
    CatalogueCode.of("DIRECTION_V"), "v", "The Hospital", "has not given the MLC/ Post Mortem report", 5));
  assertEquals("The Hospital", response.defaultingParty());
  assertEquals("has not given the MLC/ Post Mortem report", response.documentSought());
  assertEquals("DIRECTION_V", response.code());
 }

 @Test void mapsDocumentChecklistItemPreservingGroupingAndName() {
  DocumentChecklistItemResponse response = DocumentChecklistItemResponse.from(new DocumentChecklistItem(19L,
    CatalogueCode.of("DOC_XIX"), "xix", "DEATH CASE", "Post-Mortem Report", 19));
  assertEquals("DEATH CASE", response.grouping());
  assertEquals("Post-Mortem Report", response.documentName());
 }

 @Test void mapsMacadFeaturePreservingPrintedNumbering() {
  MacadFeatureResponse response = MacadFeatureResponse.from(new MacadFeature(11L,
    CatalogueCode.of("PREMATURE_PAYMENT"), 11, "Premature Payment", "i. Premature closure ...", 11));
  assertEquals(11, response.itemNo());
  assertEquals("Premature Payment", response.schemeFeature());
 }
}
