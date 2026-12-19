package com.lab.installation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SerialNumberTest {

    @Test
    void shouldAcceptVtFollowedByEightDigits() {
        assertThat(new SerialNumber("VT-00001234").value()).isEqualTo("VT-00001234");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"", " ", "XX-00001234", "VT-1234", "VT-000012345", "VT-0000123A", "vt-00001234", "VT00001234"})
    void shouldRejectMalformedSerialNumber(String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> new SerialNumber(value));
    }
}
