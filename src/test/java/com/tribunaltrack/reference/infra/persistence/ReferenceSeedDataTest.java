package com.tribunaltrack.reference.infra.persistence;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Guards the V10 seed: row counts, printed order, code determinism and the two
 * printed "Any other offence" rows whose description is deliberately NULL.
 *
 * <p>Reads the migration from the classpath instead of a database, so the check
 * is a plain unit test (CLAUDE.md cost-optimised testing) yet still fails if the
 * authoritative catalogue is truncated, reordered or re-coded.
 */
class ReferenceSeedDataTest {

 private static final String MIGRATION = "db/migration/V10__reference.sql";
 private static final Pattern SEED_MARKER = Pattern.compile("-- SEED: (\\w+)");
 private static final Pattern CODE = Pattern.compile("^\\s*\\('([A-Z0-9_]+)'", Pattern.MULTILINE);
 private static final Pattern LABEL_ROW = Pattern.compile("^\\s*\\('([A-Z0-9_]+)',\\s*'([^']*)',", Pattern.MULTILINE);
 private static final Pattern MACAD_ROW = Pattern.compile("^\\s*\\('([A-Z0-9_]+)',\\s*\\d+,\\s*'([^']*)',",
   Pattern.MULTILINE);

 private static String migration() {
  try (InputStream in = ReferenceSeedDataTest.class.getClassLoader().getResourceAsStream(MIGRATION)) {
   assertNotNull(in, MIGRATION + " must be on the test classpath");
   return new String(in.readAllBytes(), StandardCharsets.UTF_8);
  } catch (IOException exception) {
   throw new IllegalStateException(exception);
  }
 }

 private static String seedBlock(String sql, String catalogue) {
  Matcher marker = SEED_MARKER.matcher(sql);
  while (marker.find()) {
   if (marker.group(1).equals(catalogue)) {
    int start = marker.end();
    Matcher next = SEED_MARKER.matcher(sql);
    int end = next.find(start) ? next.start() : sql.length();
    int permission = sql.indexOf("-- REFERENCE_READ is convention-derived", start);
    return sql.substring(start, permission >= 0 && permission < end ? permission : end);
   }
  }
  return fail("No seed block for catalogue " + catalogue);
 }

 private static List<String> codes(String block) {
  List<String> found = new ArrayList<>();
  Matcher matcher = CODE.matcher(block);
  while (matcher.find()) {
   found.add(matcher.group(1));
  }
  return found;
 }

 private static long rows(String block) {
  return block.lines().filter(line -> line.stripLeading().startsWith("('")).count();
 }

 /** The approved technical rule: UPPER_SNAKE of the authoritative printed label. */
 private static String normalise(String label) {
  String snake = label.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
  return snake.replaceAll("^_+|_+$", "");
 }

 private static void assertCodesFollowLabelConvention(String block, Pattern rowPattern) {
  Matcher matcher = rowPattern.matcher(block);
  int seen = 0;
  while (matcher.find()) {
   seen++;
   assertEquals(normalise(matcher.group(2)), matcher.group(1),
     "code must be derived from the printed label: " + matcher.group(2));
  }
  assertTrue(seen > 0, "expected at least one seeded row");
 }

 @Test void seedsExactlySevenCataloguesWithTheDocumentedRowCounts() {
  String sql = migration();
  assertEquals(14, rows(seedBlock(sql, "vehicle_types")));
  assertEquals(10, rows(seedBlock(sql, "road_classifications")));
  assertEquals(2, rows(seedBlock(sql, "injury_natures")));
  assertEquals(37, rows(seedBlock(sql, "offence_sections")));
  assertEquals(5, rows(seedBlock(sql, "direction_catalogue")));
  assertEquals(27, rows(seedBlock(sql, "document_checklist_items")));
  assertEquals(12, rows(seedBlock(sql, "macad_features")));
 }

 @Test void seedsLabelCataloguesInPrintedOrder() {
  String sql = migration();
  assertEquals(List.of("MOTORISED_2_WHEELER", "AUTO", "CAR_JEEP_TAXI", "CYCLE", "RICKSHAW", "BICYCLE",
    "HAND_DRAWN_CART", "TEMPO_TRACTOR", "BUS", "TRUCK_LORRY", "ANIMAL_DRAWN_CART",
    "HEAVY_ARTICULATED_VEHICLE_TROLLEY", "NOT_KNOWN", "OTHER_SPECIFY"), codes(seedBlock(sql, "vehicle_types")));
  assertEquals(List.of("EXPRESSWAY", "NATIONAL_HIGHWAY", "STATE_HIGHWAY", "MAJOR_DISTRICT_ROAD",
    "OTHER_DISTRICT_ROAD", "VILLAGE_ROAD", "ARTERIAL_ROAD", "SUB_ARTERIAL_ROAD", "COLLECTOR_ROAD", "LOCAL_ROAD"),
    codes(seedBlock(sql, "road_classifications")));
  assertEquals(List.of("SIMPLE", "GRIEVOUS"), codes(seedBlock(sql, "injury_natures")));
  assertEquals(List.of("DIRECTION_I", "DIRECTION_II", "DIRECTION_III", "DIRECTION_IV", "DIRECTION_V"),
    codes(seedBlock(sql, "direction_catalogue")));
  assertEquals(27, codes(seedBlock(sql, "document_checklist_items")).size());
  assertEquals("DOC_I", codes(seedBlock(sql, "document_checklist_items")).get(0));
  assertEquals("DOC_XXVII", codes(seedBlock(sql, "document_checklist_items")).get(26));
  assertEquals(12, codes(seedBlock(sql, "macad_features")).size());
 }

 @Test void codesAreDeterministicUniqueAndDerivedFromPrintedLabels() {
  String sql = migration();
  for (String catalogue : List.of("vehicle_types", "road_classifications", "injury_natures", "offence_sections",
    "direction_catalogue", "document_checklist_items", "macad_features")) {
   List<String> catalogueCodes = codes(seedBlock(sql, catalogue));
   assertEquals(catalogueCodes.size(), catalogueCodes.stream().distinct().count(),
     catalogue + " codes must be unique");
  }
  assertCodesFollowLabelConvention(seedBlock(sql, "vehicle_types"), LABEL_ROW);
  assertCodesFollowLabelConvention(seedBlock(sql, "road_classifications"), LABEL_ROW);
  assertCodesFollowLabelConvention(seedBlock(sql, "injury_natures"), LABEL_ROW);
  assertCodesFollowLabelConvention(seedBlock(sql, "macad_features"), MACAD_ROW);
 }

 @Test void seedsBothPrintedAnyOtherOffenceRowsWithNullDescription() {
  String offences = seedBlock(migration(), "offence_sections");
  assertTrue(offences.contains("('IPC_1860_E', 'Indian Penal Code, 1860', 'e', 'Any other offence', NULL, 5)"));
  assertTrue(offences.contains(
    "('MV_ACT_1988_FF', 'Motor Vehicles Act, 1988', 'f.f', 'Any other offence', NULL, 37)"));
 }

 @Test void preservesTheThreeSectionOneEightyFourRowsAsDistinctEntries() {
  String offences = seedBlock(migration(), "offence_sections");
  assertEquals(3, offences.split("'Section 184", -1).length - 1,
    "DD §80.1 prints Section 184 at labels o, r and s; section alone is not the identity");
  assertTrue(offences.contains("'MV_ACT_1988_O'"));
  assertTrue(offences.contains("'MV_ACT_1988_R'"));
  assertTrue(offences.contains("'MV_ACT_1988_S'"));
 }

 @Test void createsNoForeignKeysIntoOtherBoundedContexts() {
  String sql = migration();
  assertFalse(sql.contains("FOREIGN KEY"), "Reference master data must not wire producer contexts in Sprint 11");
  assertFalse(sql.contains("REFERENCES"), "Reference master data must not wire producer contexts in Sprint 11");
 }

 @Test void seedsConventionDerivedReadPermissionForAdminOnly() {
  String sql = migration();
  assertTrue(sql.contains("('REFERENCE_READ','Read controlled vocabularies and master data','system','system')"));
  assertTrue(sql.contains("r.role_name='ADMIN' AND p.code='REFERENCE_READ'"));
 }
}
