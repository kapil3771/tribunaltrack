package com.tribunaltrack.compensation.domain.model;
import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.shared.vo.Money; import java.time.LocalDate;
public record AwardRegisterEntry(Long id,Long awardId,LocalDate entryDate,String registerPageNo,Money awardAmount){public AwardRegisterEntry{if(awardId==null||entryDate==null||registerPageNo==null||registerPageNo.isBlank()||awardAmount==null)throw new ValidationException("Award register fields are required");}}
