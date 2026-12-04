package com.tribunaltrack.workflow.app;
import com.tribunaltrack.workflow.domain.vo.UrgencyTier; import java.time.LocalDate; import java.time.temporal.ChronoUnit; import org.springframework.stereotype.Service;
@Service public class UrgencyTierService { public UrgencyTier classify(LocalDate dueDate, LocalDate today) {
 if (dueDate.isBefore(today)) return UrgencyTier.RED;
 return ChronoUnit.DAYS.between(today,dueDate)<=7 ? UrgencyTier.YELLOW : UrgencyTier.GREEN;
}}
