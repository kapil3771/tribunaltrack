package com.tribunaltrack.reference.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.tribunaltrack.reference.api.dto.DirectionCatalogueResponse;
import com.tribunaltrack.reference.api.dto.DocumentChecklistItemResponse;
import com.tribunaltrack.reference.api.dto.InjuryNatureResponse;
import com.tribunaltrack.reference.api.dto.MacadFeatureResponse;
import com.tribunaltrack.reference.api.dto.OffenceSectionResponse;
import com.tribunaltrack.reference.api.dto.RoadClassificationResponse;
import com.tribunaltrack.reference.api.dto.VehicleTypeResponse;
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
import org.junit.jupiter.api.Test;

class ReferenceDataServiceTest {

 private final ReferenceDataRepository reference = mock(ReferenceDataRepository.class);
 private final ReferenceDataService service = new ReferenceDataService(reference);

 @Test void returnsEmptyCataloguesWhenNoDataIsSeeded() {
  when(reference.vehicleTypes()).thenReturn(List.of());
  assertTrue(service.vehicleTypes().isEmpty());
  verify(reference).vehicleTypes();
 }

 @Test void mapsVehicleTypesPreservingPrintedOrder() {
  when(reference.vehicleTypes()).thenReturn(List.of(
    new VehicleType(1L, CatalogueCode.of("MOTORISED_2_WHEELER"), "Motorised 2-wheeler", 1),
    new VehicleType(2L, CatalogueCode.of("AUTO"), "Auto", 2)));
  List<VehicleTypeResponse> response = service.vehicleTypes();
  assertEquals(List.of("MOTORISED_2_WHEELER", "AUTO"), response.stream().map(VehicleTypeResponse::code).toList());
  assertEquals("Auto", response.get(1).name());
 }

 @Test void mapsRoadClassifications() {
  when(reference.roadClassifications()).thenReturn(List.of(
    new RoadClassification(1L, CatalogueCode.of("EXPRESSWAY"), "Expressway", 1)));
  assertEquals(List.of("Expressway"),
    service.roadClassifications().stream().map(RoadClassificationResponse::name).toList());
 }

 @Test void mapsInjuryNatures() {
  when(reference.injuryNatures()).thenReturn(List.of(
    new InjuryNature(1L, CatalogueCode.of("SIMPLE"), "Simple", 1),
    new InjuryNature(2L, CatalogueCode.of("GRIEVOUS"), "Grievous", 2)));
  assertEquals(List.of("SIMPLE", "GRIEVOUS"),
    service.injuryNatures().stream().map(InjuryNatureResponse::code).toList());
 }

 @Test void mapsOffenceSectionsKeepingStatuteAndLabelIdentity() {
  when(reference.offenceSections()).thenReturn(List.of(
    new OffenceSection(23L, CatalogueCode.of("MV_ACT_1988_R"), "Motor Vehicles Act, 1988", "r", "Section 184",
      "Driving dangerously", 23),
    new OffenceSection(24L, CatalogueCode.of("MV_ACT_1988_S"), "Motor Vehicles Act, 1988", "s", "Section 184",
      "Using mobile phone while driving", 24)));
  List<OffenceSectionResponse> response = service.offenceSections();
  assertEquals(2, response.size());
  assertEquals("Section 184", response.get(0).sectionReference());
  assertEquals("Section 184", response.get(1).sectionReference());
  assertNotEquals(response.get(0).code(), response.get(1).code());
 }

 @Test void mapsDirections() {
  when(reference.directions()).thenReturn(List.of(
    new DirectionCatalogue(1L, CatalogueCode.of("DIRECTION_I"), "i", "The driver of the offending vehicle",
      "has not furnished Form-III", 1)));
  List<DirectionCatalogueResponse> response = service.directions();
  assertEquals(1, response.size());
  assertEquals("The driver of the offending vehicle", response.get(0).defaultingParty());
 }

 @Test void mapsDocumentChecklistItems() {
  when(reference.documentChecklistItems()).thenReturn(List.of(
    new DocumentChecklistItem(1L, CatalogueCode.of("DOC_I"), "i", "General", "FIR", 1),
    new DocumentChecklistItem(19L, CatalogueCode.of("DOC_XIX"), "xix", "DEATH CASE", "Post-Mortem Report", 19)));
  List<DocumentChecklistItemResponse> response = service.documentChecklistItems();
  assertEquals(List.of("General", "DEATH CASE"), response.stream()
    .map(DocumentChecklistItemResponse::grouping).toList());
 }

 @Test void mapsMacadFeatures() {
  when(reference.macadFeatures()).thenReturn(List.of(
    new MacadFeature(1L, CatalogueCode.of("PURPOSE"), 1, "Purpose", "One time lump sum amount.", 1)));
  List<MacadFeatureResponse> response = service.macadFeatures();
  assertEquals(1, response.get(0).itemNo());
  assertEquals("Purpose", response.get(0).schemeFeature());
 }
}
