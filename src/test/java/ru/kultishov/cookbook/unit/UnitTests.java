package ru.kultishov.cookbook.unit;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UnitTests {

    @ParameterizedTest(name = "{0} {1} → {3} {2}")
    @CsvSource({
            "2.5,      KG, G,  2500",
            "500,      G,  KG, 0.5",
            "1.25,     L,  ML, 1250",
            "375,      ML, L,  0.375",
            "0,        KG, G,  0",
            "0.000001, G,  KG, 0.000000001"
    })
    void convertsWithoutRounding(BigDecimal amount, Unit source, Unit target, BigDecimal expected) {
        BigDecimal result = source.convertTo(amount, target);

        assertThat(result).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @EnumSource(Unit.class)
    void preservesAmountWhenUnitIsUnchanged(Unit unit) {
        BigDecimal amount = new BigDecimal("2.5");

        assertThat(unit.convertTo(amount, unit)).isEqualByComparingTo(amount);
    }

    @ParameterizedTest(name = "{0} ↔ {1}")
    @CsvSource({
            "G,  ML",
            "G,  L",
            "KG, ML",
            "KG, L",
            "G,  PCS",
            "KG, PCS",
            "ML, PCS",
            "L,  PCS"
    })
    void rejectsIncompatibleUnitsInBothDirections(Unit first, Unit second) {
        assertThrows(IllegalArgumentException.class, () -> first.convertTo(BigDecimal.ONE, second));
        assertThrows(IllegalArgumentException.class, () -> second.convertTo(BigDecimal.ONE, first));
    }
}
