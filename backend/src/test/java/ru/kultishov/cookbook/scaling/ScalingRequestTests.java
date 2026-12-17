package ru.kultishov.cookbook.scaling;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.kultishov.cookbook.scaling.dto.ScalingRequest;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ScalingRequestTests {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @ParameterizedTest
    @CsvSource({
            "6, , , ",
            " , 15, 2, KG",
            " , 15, 0.5, PCS",
            " , 15, 999999999.123456, G"
    })
    void acceptsOneCompleteSelection(Integer servings, Integer ingredientId, BigDecimal amount, Unit unit) {
        var request = new ScalingRequest(servings, ingredientId, amount, unit);
        assertThat(VALIDATOR.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            " ,   ,   ,   , selectionValid",
            "6, 15,  2, KG, selectionValid",
            "6, 15,   ,   , selectionValid",
            "6,   ,  2,   , selectionValid",
            "6,   ,   , KG, selectionValid",
            " ,   ,  2, KG, selectionValid",
            " , 15,   , KG, selectionValid",
            " , 15,  2,   , selectionValid",
            "0,   ,   ,   , servings",
            "-1,  ,   ,   , servings",
            " ,  0,  2, KG, ingredientId",
            " , -1,  2, KG, ingredientId",
            " , 15,  0, KG, amount",
            " , 15, -1, KG, amount",
            " , 15, 0.0000001, KG, amount",
            " , 15, 1000000000, G, amount"
    })
    void rejectsInvalidSelection(Integer servings, Integer ingredientId, BigDecimal amount, Unit unit, String field) {
        var request = new ScalingRequest(servings, ingredientId, amount, unit);
        assertThat(VALIDATOR.validate(request))
                .extracting(error -> error.getPropertyPath().toString())
                .containsExactly(field);
    }
}
