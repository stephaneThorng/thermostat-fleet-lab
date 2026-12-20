package com.lab.fleet.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TemperatureTest {

    @ParameterizedTest
    @ValueSource(strings = {"7.0", "7", "19.5", "21", "27.5", "28.0"})
    void shouldAcceptFrom7To28DegreesInHalfDegreeSteps(String value) {
        assertThat(new Temperature(new BigDecimal(value)).value()).isEqualByComparingTo(value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"6.5", "28.5", "-1", "19.3", "19.25", "0"})
    void shouldRejectAnySetpointOutOfRangeOrOffStep(String value) {
        assertThatThrownBy(() -> new Temperature(new BigDecimal(value))).isInstanceOf(IllegalArgumentException.class);
    }

    /** BigDecimal.equals compares the scale: 21 and 21.0 would be two different setpoints without normalizing. */
    @ParameterizedTest
    @ValueSource(strings = {"21", "21.0", "21.00"})
    void shouldBeEqualWhateverTheNumberOfDecimalsWritten(String value) {
        assertThat(new Temperature(new BigDecimal(value))).isEqualTo(new Temperature(new BigDecimal("21.0")));
    }
}
