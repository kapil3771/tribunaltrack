package com.tribunaltrack.compensation.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Record a MACAD/Form XIX instrument and its ordered schedule (Decision C,
 * first phase). Amounts, dates and terms are supplied from the applicable order;
 * nothing is defaulted by the server.
 */
public record CreateMacadInstrumentRequest(
        @NotBlank @Size(max = 500) String orderReference,
        @NotBlank @Size(max = 120) String instrument,
        @NotNull @DecimalMin("0.00") BigDecimal principalAmount,
        LocalDate openedOn,
        @NotEmpty @Valid List<TermRequest> terms) {

    /** One ordered instalment/term of the schedule. */
    public record TermRequest(
            int sequenceNo,
            @NotNull LocalDate dueDate,
            @NotNull @DecimalMin("0.00") BigDecimal amount,
            @Size(max = 255) String description) {
    }
}
