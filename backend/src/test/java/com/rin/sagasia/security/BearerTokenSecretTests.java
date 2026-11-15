package com.rin.sagasia.security;

import com.rin.sagasia.config.AppProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The token secret has no built-in default any more, and a weak one stops the app from starting. */
class BearerTokenSecretTests {

    private static BearerTokenService withSecret(String secret) {
        AppProperties props = new AppProperties();
        props.getSecurity().getToken().setSecret(secret);
        return new BearerTokenService(props, null, null, null);
    }

    @Test
    void aMissingOrShortSecretIsRefused() {
        assertThatThrownBy(() -> withSecret(null).requireStrongSecret()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> withSecret("   ").requireStrongSecret()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> withSecret("too-short-secret").requireStrongSecret()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aLongEnoughSecretIsAccepted() {
        assertThatCode(() -> withSecret("x".repeat(BearerTokenService.MIN_SECRET_LENGTH)).requireStrongSecret())
                .doesNotThrowAnyException();
    }
}
