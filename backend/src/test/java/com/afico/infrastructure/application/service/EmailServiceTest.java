package com.afico.infrastructure.application.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Envía de verdad por SMTP a un servidor local: así se detecta si falta o choca una librería de correo. */
class EmailServiceTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
            .withUserConfiguration(EmailService.class);

    @Test
    void enviaElEnlacePorSmtp() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            server.setSoTimeout(10_000);
            CompletableFuture<String> received = CompletableFuture.supplyAsync(() -> receive(server));
            context.withPropertyValues("spring.mail.host=127.0.0.1", "spring.mail.port=" + server.getLocalPort(),
                    "app.email.from=soporte@prueba.local").run(app -> {
                assertThat(app.getBean(EmailService.class)
                        .sendPasswordResetEmail("persona@prueba.local", "<b>Persona</b> $1", "enlace-de-prueba")).isTrue();
                assertThat(received.get(10, TimeUnit.SECONDS))
                        .contains("RCPT TO:<persona@prueba.local>", "From: AFICO <", "enlace-de-prueba",
                                "text/plain", "&lt;b&gt;Persona&lt;/b&gt; $1", "Content-ID: <logo>")
                        .doesNotContain("{{");
            });
        }
    }

    @Test
    void sinServidorConfiguradoAvisaQueNoSalio() {
        context.run(app -> assertThat(app.getBean(EmailService.class)
                .sendPasswordResetEmail("persona@prueba.local", "Persona", "enlace-de-prueba")).isFalse());
    }

    /** SMTP mínimo: acepta un mensaje y devuelve todo lo que recibió. */
    private static String receive(ServerSocket server) {
        try (Socket socket = server.accept();
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            OutputStream out = socket.getOutputStream();
            StringBuilder transcript = new StringBuilder();
            boolean data = false;
            reply(out, "220 prueba");
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                transcript.append(line).append('\n');
                if (data) {
                    if (line.equals(".")) {
                        data = false;
                        reply(out, "250 OK");
                    }
                } else if (line.equals("DATA")) {
                    data = true;
                    reply(out, "354 OK");
                } else if (line.equals("QUIT")) {
                    reply(out, "221 OK");
                    break;
                } else {
                    reply(out, "250 OK");
                }
            }
            // quoted-printable corta las líneas largas con "="
            return transcript.toString().replace("=\n", "");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void reply(OutputStream out, String line) throws IOException {
        out.write((line + "\r\n").getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }
}
