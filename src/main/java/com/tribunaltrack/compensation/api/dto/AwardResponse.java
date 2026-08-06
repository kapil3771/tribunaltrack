package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.model.Award; import java.time.LocalDate;
public record AwardResponse(Long id,Long caseId,Long computationId,String basis,String amount,String interest,String status,LocalDate awardDate,String reasons){public static AwardResponse from(Award a){return new AwardResponse(a.id(),a.caseId(),a.computationId(),a.basis().name(),a.awardedAmount().amount().toPlainString(),a.interest().amount().toPlainString(),a.status().name(),a.awardDate(),a.reasons());}}
