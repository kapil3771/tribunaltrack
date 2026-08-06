package com.tribunaltrack.compensation.app;
import static org.junit.jupiter.api.Assertions.*; import com.tribunaltrack.compensation.domain.vo.*; import com.tribunaltrack.shared.vo.Money; import java.math.BigDecimal; import java.util.Map; import org.junit.jupiter.api.Test;
class CompensationCalculatorsTest {
 @Test void deathFormulaUsesProspectsDeductionAndMultiplier(){var c=new DeathCompensationCalculator().calculate(1L,2L,new BigDecimal("10000"),30,new BigDecimal("0.40"),new BigDecimal("0.25"),Money.inr(1000),Money.inr(2000),Money.inr(3000),Money.inr(4000),Money.inr(5000));assertEquals(CompensationCaseType.DEATH,c.caseType());assertEquals(new BigDecimal("2361000.00"),c.total().amount());}
 @Test void multiplierBoundariesAreDeterministic(){var c=new DeathCompensationCalculator();assertEquals(new BigDecimal("18"),c.multiplier(20));assertEquals(new BigDecimal("17"),c.multiplier(30));assertEquals(new BigDecimal("9"),c.multiplier(60));assertEquals(new BigDecimal("5"),c.multiplier(70));}
 @Test void injurySumsTypedHeadsAndIgnoresProvidedTotal(){var c=new InjuryCompensationCalculator().calculate(1L,2L,Map.of(CompensationHead.TREATMENT_EXPENSES,Money.inr(100),CompensationHead.PAIN_AND_SUFFERING,Money.inr(50),CompensationHead.TOTAL,Money.inr(999)));assertEquals(new BigDecimal("150.00"),c.total().amount());}
}
