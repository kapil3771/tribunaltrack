package com.tribunaltrack.reference.domain.model;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class ReferenceCatalogueTest {

 private static final CatalogueCode CODE = CatalogueCode.of("SAMPLE");

 @Test void constructsEveryCatalogueEntry() {
  assertNotNull(new VehicleType(1L, CODE, "Bus", 1));
  assertNotNull(new RoadClassification(1L, CODE, "National Highway", 1));
  assertNotNull(new InjuryNature(1L, CODE, "Simple", 1));
  assertNotNull(new OffenceSection(1L, CODE, "Indian Penal Code, 1860", "a", "Section 279",
    "Rash driving or riding on a public way", 1));
  assertNotNull(new DirectionCatalogue(1L, CODE, "i", "The Hospital", "has not given the MLC report", 1));
  assertNotNull(new DocumentChecklistItem(1L, CODE, "i", "General", "FIR", 1));
  assertNotNull(new MacadFeature(1L, CODE, 1, "Purpose", "One time lump sum amount.", 1));
 }

 @Test void offenceSectionAllowsOnlyTheTwoPrintedPlaceholderRowsToOmitDescription() {
  OffenceSection placeholder = new OffenceSection(5L, CatalogueCode.of("IPC_1860_E"),
    "Indian Penal Code, 1860", "e", "Any other offence", null, 5);
  assertNull(placeholder.offenceDescription());
 }

 @Test void rejectsMissingIdentityOrCode() {
  assertThrows(ValidationException.class, () -> new VehicleType(null, CODE, "Bus", 1));
  assertThrows(ValidationException.class, () -> new VehicleType(1L, null, "Bus", 1));
  assertThrows(ValidationException.class, () -> new RoadClassification(1L, null, "Village Road", 1));
  assertThrows(ValidationException.class, () -> new InjuryNature(null, CODE, "Simple", 1));
  assertThrows(ValidationException.class, () -> new OffenceSection(1L, null, "Indian Penal Code, 1860", "a",
    "Section 279", "Rash driving", 1));
  assertThrows(ValidationException.class, () -> new DirectionCatalogue(null, CODE, "i", "The Hospital", "text", 1));
  assertThrows(ValidationException.class, () -> new DocumentChecklistItem(1L, null, "i", "General", "FIR", 1));
  assertThrows(ValidationException.class, () -> new MacadFeature(null, CODE, 1, "Purpose", "text", 1));
 }

 @Test void rejectsBlankAuthoritativeText() {
  assertThrows(ValidationException.class, () -> new VehicleType(1L, CODE, "  ", 1));
  assertThrows(ValidationException.class, () -> new RoadClassification(1L, CODE, "", 1));
  assertThrows(ValidationException.class, () -> new InjuryNature(1L, CODE, " ", 1));
  assertThrows(ValidationException.class, () -> new OffenceSection(1L, CODE, "", "a", "Section 279", "text", 1));
  assertThrows(ValidationException.class, () -> new OffenceSection(1L, CODE, "Indian Penal Code, 1860", "a", " ",
    "text", 1));
  assertThrows(ValidationException.class, () -> new DirectionCatalogue(1L, CODE, "i", " ", "text", 1));
  assertThrows(ValidationException.class, () -> new DirectionCatalogue(1L, CODE, "i", "The Hospital", " ", 1));
  assertThrows(ValidationException.class, () -> new DocumentChecklistItem(1L, CODE, "i", "", "FIR", 1));
  assertThrows(ValidationException.class, () -> new DocumentChecklistItem(1L, CODE, "i", "General", " ", 1));
  assertThrows(ValidationException.class, () -> new MacadFeature(1L, CODE, 1, " ", "text", 1));
  assertThrows(ValidationException.class, () -> new MacadFeature(1L, CODE, 1, "Purpose", " ", 1));
 }

 @Test void rejectsNonPositiveItemNumberAndNegativeSortOrder() {
  assertThrows(ValidationException.class, () -> new MacadFeature(1L, CODE, 0, "Purpose", "text", 1));
  assertThrows(ValidationException.class, () -> new MacadFeature(1L, CODE, -1, "Purpose", "text", 1));
  assertThrows(ValidationException.class, () -> new VehicleType(1L, CODE, "Bus", -1));
  assertThrows(ValidationException.class, () -> new RoadClassification(1L, CODE, "Local Road", -1));
  assertThrows(ValidationException.class, () -> new InjuryNature(1L, CODE, "Simple", -1));
  assertThrows(ValidationException.class, () -> new OffenceSection(1L, CODE, "Indian Penal Code, 1860", "a",
    "Section 279", "Rash driving", -1));
  assertThrows(ValidationException.class, () -> new DirectionCatalogue(1L, CODE, "i", "The Hospital", "text", -1));
  assertThrows(ValidationException.class, () -> new DocumentChecklistItem(1L, CODE, "i", "General", "FIR", -1));
  assertThrows(ValidationException.class, () -> new MacadFeature(1L, CODE, 1, "Purpose", "text", -1));
 }
}
