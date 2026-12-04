package com.tribunaltrack.reference.domain.repository;

import com.tribunaltrack.reference.domain.model.DirectionCatalogue;
import com.tribunaltrack.reference.domain.model.DocumentChecklistItem;
import com.tribunaltrack.reference.domain.model.InjuryNature;
import com.tribunaltrack.reference.domain.model.MacadFeature;
import com.tribunaltrack.reference.domain.model.OffenceSection;
import com.tribunaltrack.reference.domain.model.RoadClassification;
import com.tribunaltrack.reference.domain.model.VehicleType;
import java.util.List;

/**
 * Read port for the seven controlled vocabularies owned by Reference/Master-Data
 * (Blueprint §2/§4, §15 item 18 — master data as data, not code).
 *
 * <p>Every method returns its catalogue in the authoritative printed order.
 * There is deliberately no write, update or delete operation: Sprint 11 exposes
 * read-only master data and the Blueprint defines no administrative write API.
 */
public interface ReferenceDataRepository {

    /** DD §48 — 14 printed vehicle types. */
    List<VehicleType> vehicleTypes();

    /** DD §10.xiv — 10 printed road classifications. */
    List<RoadClassification> roadClassifications();

    /** DD §79 — 2 statutory injury natures (Simple / Grievous). */
    List<InjuryNature> injuryNatures();

    /** DD §80.1 — 37 printed offences across the IPC 1860 and MV Act 1988 lists. */
    List<OffenceSection> offenceSections();

    /** DD §81.1.1 — 5 printed Tribunal directions. */
    List<DirectionCatalogue> directions();

    /** DD §81.2.1 — 27 printed DAR attachment checklist entries. */
    List<DocumentChecklistItem> documentChecklistItems();

    /** DD §100.1 — 12 printed MACAD scheme features. */
    List<MacadFeature> macadFeatures();
}
