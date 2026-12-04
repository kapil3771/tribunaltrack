package com.tribunaltrack.compensation.api.dto;

import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import com.tribunaltrack.compensation.domain.model.MacadInstrumentTerm;
import java.util.List;

public record MacadInstrumentResponse(
        Long id,
        Long caseId,
        Long awardId,
        String orderReference,
        String instrument,
        String principalAmount,
        String openedOn,
        List<TermResponse> terms) {

    public static MacadInstrumentResponse from(MacadInstrument instrument) {
        return new MacadInstrumentResponse(
                instrument.id(),
                instrument.caseId(),
                instrument.awardId(),
                instrument.orderReference(),
                instrument.instrument(),
                instrument.principalAmount().amount().toPlainString(),
                instrument.openedOn() == null ? null : instrument.openedOn().toString(),
                instrument.terms().stream().map(TermResponse::from).toList());
    }

    public record TermResponse(
            Long id, int sequenceNo, String dueDate, String amount, String description) {

        static TermResponse from(MacadInstrumentTerm term) {
            return new TermResponse(
                    term.id(),
                    term.sequenceNo(),
                    term.dueDate().toString(),
                    term.amount().amount().toPlainString(),
                    term.description());
        }
    }
}
