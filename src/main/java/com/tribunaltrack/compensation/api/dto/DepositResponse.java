package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.model.AwardDeposit;
public record DepositResponse(Long id,Long awardId,String amount,String depositedAt,String status){public static DepositResponse from(AwardDeposit d){return new DepositResponse(d.id(),d.awardId(),d.amount().amount().toPlainString(),d.depositedAt().toString(),d.status().name());}}
