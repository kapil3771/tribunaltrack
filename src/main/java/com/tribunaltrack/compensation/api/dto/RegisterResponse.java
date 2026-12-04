package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.model.AwardRegisterEntry;
public record RegisterResponse(Long id,Long awardId,String entryDate,String registerPageNo,String awardAmount){public static RegisterResponse from(AwardRegisterEntry e){return new RegisterResponse(e.id(),e.awardId(),e.entryDate().toString(),e.registerPageNo(),e.awardAmount().amount().toPlainString());}}
