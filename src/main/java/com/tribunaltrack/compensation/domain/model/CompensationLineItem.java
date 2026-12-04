package com.tribunaltrack.compensation.domain.model;
import com.tribunaltrack.compensation.domain.vo.CompensationHead; import com.tribunaltrack.shared.vo.Money; import java.util.Objects;
public record CompensationLineItem(CompensationHead head, Money amount) { public CompensationLineItem {Objects.requireNonNull(head);Objects.requireNonNull(amount);if(amount.isNegative())throw new IllegalArgumentException("Compensation amount cannot be negative");} }
