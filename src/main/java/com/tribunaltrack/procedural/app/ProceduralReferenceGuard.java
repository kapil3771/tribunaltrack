package com.tribunaltrack.procedural.app;

import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import com.tribunaltrack.procedural.domain.repository.HearingRepository;
import com.tribunaltrack.procedural.domain.repository.ReasonedOrderRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import org.springframework.stereotype.Component;

/**
 * Proves that a procedural record's cross-references (hearing, order, person,
 * document) belong to the same case. A foreign-case reference is hidden as a
 * 404 / rejected as a validation error so the API never confirms the existence
 * of a record in another case (cross-case isolation, Blueprint §9).
 */
@Component
class ProceduralReferenceGuard {

    private final HearingRepository hearings;
    private final ReasonedOrderRepository orders;
    private final PersonRepository persons;
    private final DocumentDescriptorRepository documents;

    ProceduralReferenceGuard(
            HearingRepository hearings,
            ReasonedOrderRepository orders,
            PersonRepository persons,
            DocumentDescriptorRepository documents) {
        this.hearings = hearings;
        this.orders = orders;
        this.persons = persons;
        this.documents = documents;
    }

    Hearing requireHearing(Long caseId, Long hearingId) {
        if (hearingId == null) {
            return null;
        }
        Hearing hearing = hearings.findById(hearingId)
                .orElseThrow(() -> ResourceNotFoundException.of("Hearing", hearingId));
        requireSameCase("Hearing", caseId, hearing.caseId());
        return hearing;
    }

    ReasonedOrder requireOrder(Long caseId, Long orderId) {
        if (orderId == null) {
            return null;
        }
        ReasonedOrder order = orders.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
        requireSameCase("Order", caseId, order.caseId());
        return order;
    }

    void requirePerson(Long caseId, Long personId) {
        if (personId == null) {
            return;
        }
        Person person = persons.findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
        requireSameCase("Person", caseId, person.caseId());
    }

    void requireDocument(Long caseId, Long documentId) {
        if (documentId == null) {
            return;
        }
        DocumentDescriptor document = documents.findById(documentId)
                .orElseThrow(() -> ResourceNotFoundException.of("Document", documentId));
        requireSameCase("Document", caseId, document.caseId());
    }

    private static void requireSameCase(String label, Long caseId, Long referencedCaseId) {
        if (!caseId.equals(referencedCaseId)) {
            throw new ValidationException(label + " does not belong to case " + caseId);
        }
    }
}
