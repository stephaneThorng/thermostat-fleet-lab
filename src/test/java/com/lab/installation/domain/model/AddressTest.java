package com.lab.installation.domain.model;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AddressTest {

    private static final String STREET = "12 street des Lilas";
    private static final String POSTAL_CODE = "75011";
    private static final String CITY = "Paris";

    @Test
    void shouldAcceptCompleteAddress() {
        assertThatNoException().isThrownBy(() -> new Address(STREET, POSTAL_CODE, CITY));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void shouldRejectBlankStreet(String street) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Address(street, POSTAL_CODE, CITY));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void shouldRejectBlankCity(String city) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Address(STREET, POSTAL_CODE, city));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "7501", "750111", "75O11", "75 11"})
    void shouldRejectPostalCodeThatIsNotFiveDigits(String postalCode) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Address(STREET, postalCode, CITY));
    }
}
