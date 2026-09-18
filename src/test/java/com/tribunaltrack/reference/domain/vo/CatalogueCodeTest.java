package com.tribunaltrack.reference.domain.vo;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class CatalogueCodeTest {

 @Test void acceptsUpperSnakeCaseAndDigits() {
  assertEquals("MOTORISED_2_WHEELER", CatalogueCode.of("MOTORISED_2_WHEELER").value());
  assertEquals("MV_ACT_1988_AA", CatalogueCode.of("MV_ACT_1988_AA").value());
  assertEquals("DOC_XXVII", CatalogueCode.of("DOC_XXVII").value());
 }

 @Test void trimsSurroundingWhitespace() {
  assertEquals("SIMPLE", CatalogueCode.of("  SIMPLE  ").value());
 }

 @Test void rendersValueAsString() {
  assertEquals("GRIEVOUS", CatalogueCode.of("GRIEVOUS").toString());
 }

 @Test void rejectsMissingOrMalformedCodes() {
  assertThrows(ValidationException.class, () -> CatalogueCode.of(null));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("   "));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("lower_case"));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("KEBAB-CASE"));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("_LEADING"));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("TRAILING_"));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("DOUBLE__UNDERSCORE"));
  assertThrows(ValidationException.class, () -> CatalogueCode.of("A".repeat(81)));
 }
}
