package com.lab.fleet.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SerialNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"VT-00001234", "VT-99999999"})
    void shouldAcceptVtFollowedByEightDigits(String value) {
        assertThat(new SerialNumber(value).value()).isEqualTo(value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "VT-1234", "VT-000012345", "vt-00001234", "XX-00001234", "VT-0000123A"})
    void shouldRejectAnyOtherFormat(String value) {
        assertThatThrownBy(() -> new SerialNumber(value)).isInstanceOf(IllegalArgumentException.class);
    }
}
