package com.zeronotzeroit.zcommerce.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class AuthenticationConfigurationTest {
    @Test
    void explicitKeysMustBeBase64AndAtLeast256Bits() {
        var config = new AuthenticationConfiguration();
        assertThrows(IllegalStateException.class, () -> config.staffJwtAlgorithm("not base64"));
        assertThrows(IllegalStateException.class, () -> config.staffJwtAlgorithm(Base64.getEncoder().encodeToString(new byte[16])));
        assertEquals("HS256", config.staffJwtAlgorithm(Base64.getEncoder().encodeToString(new byte[32])).getName());
    }
}
