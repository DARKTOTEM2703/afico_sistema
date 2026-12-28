package com.afico.infrastructure.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Las firmas esperadas se calcularon aparte con: printf 'texto' | openssl dgst -sha256 -hmac 'clave-de-ejemplo' */
class WebhookSignatureValidatorTest {

    private static final String WITH_REQUEST_ID = "0f262843d7f2d878c80f8351569f40baa017aea8757a6a2c098538fd2606246f";
    private static final String WITHOUT_REQUEST_ID = "1321ab84da5613e7c300f959d6790f55c0495100f827839604332f505ba5b1a7";

    private final WebhookSignatureValidator validator = new WebhookSignatureValidator("clave-de-ejemplo");

    @Test
    void aceptaLaFirmaCorrecta() {
        assertThat(validator.isValid("ts=1700000000,v1=" + WITH_REQUEST_ID, "req-1", "123456")).isTrue();
        assertThat(validator.isValid("ts=1700000000, v1=" + WITHOUT_REQUEST_ID, null, "123456")).isTrue();
    }

    @Test
    void rechazaSiCambiaCualquierDatoFirmado() {
        assertThat(validator.isValid("ts=1700000001,v1=" + WITH_REQUEST_ID, "req-1", "123456")).isFalse();
        assertThat(validator.isValid("ts=1700000000,v1=" + WITH_REQUEST_ID, "req-2", "123456")).isFalse();
        assertThat(validator.isValid("ts=1700000000,v1=" + WITH_REQUEST_ID, "req-1", "123457")).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "basura", "ts=1700000000", "v1=" + WITH_REQUEST_ID, "ts=,v1="})
    void rechazaEncabezadosIncompletos(String header) {
        assertThat(validator.isValid(header, "req-1", "123456")).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void sinSecretoConfiguradoRechazaTodo(String secret) {
        assertThat(new WebhookSignatureValidator(secret)
                .isValid("ts=1700000000,v1=" + WITH_REQUEST_ID, "req-1", "123456")).isFalse();
    }
}
