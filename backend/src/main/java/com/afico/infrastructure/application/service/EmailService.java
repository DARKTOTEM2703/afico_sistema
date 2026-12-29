package com.afico.infrastructure.application.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Correos de acceso. Nunca incluyen contraseñas: solo un enlace de un uso para que cada quien cree la suya. */
@Slf4j
@Service
public class EmailService {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
    private static final String HTML = read("acceso.html");
    private static final String TEXT = read("acceso.txt");

    private final JavaMailSender mailSender;
    private final String fromEmail;
    private final String frontendUrl;

    public EmailService(ObjectProvider<JavaMailSender> mailSender,
                        @Value("${app.email.from:}") String fromEmail,
                        @Value("${spring.mail.host:}") String host,
                        @Value("${app.frontend.url:http://localhost:3000}") String frontendUrl) {
        this.mailSender = host.isBlank() ? null : mailSender.getIfAvailable();
        this.fromEmail = fromEmail;
        this.frontendUrl = frontendUrl;
    }

    /** @return false si el correo no salió, para que quien lo pidió pueda enterarse */
    public boolean sendCollectorWelcomeEmail(String email, String fullName, String token) {
        return send(email, fullName, token, "Activa tu cuenta de AFICO",
                "Tu cuenta de cobrador ya está creada. Para entrar, elige tu contraseña.", "Activar mi cuenta");
    }

    /** @return false si el correo no salió, para que quien lo pidió pueda enterarse */
    public boolean sendPasswordResetEmail(String email, String fullName, String token) {
        return send(email, fullName, token, "Crea una nueva contraseña de AFICO",
                "Recibimos una solicitud para cambiar tu contraseña.", "Crear nueva contraseña");
    }

    private boolean send(String to, String fullName, String token, String subject, String intro, String action) {
        if (mailSender == null) {
            log.warn("Correo sin configurar (MAIL_HOST): no se envió \"{}\"", subject);
            return false;
        }
        try {
            Map<String, String> values = Map.of("titulo", subject, "nombre", fullName, "intro", intro,
                    "accion", action, "enlace", frontendUrl + "/activar?token=" + token);
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail, "AFICO");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(fill(TEXT, values, UnaryOperator.identity()), fill(HTML, values, HtmlUtils::htmlEscape));
            helper.addInline("logo", new ClassPathResource("email/logo.png"), "image/png");
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            log.error("No se pudo enviar \"{}\": {}", subject, e.getMessage());
            return false;
        }
    }

    private static String fill(String template, Map<String, String> values, UnaryOperator<String> escape) {
        return PLACEHOLDER.matcher(template)
                .replaceAll(match -> Matcher.quoteReplacement(escape.apply(values.get(match.group(1)))));
    }

    private static String read(String file) {
        try {
            return new ClassPathResource("email/" + file).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Falta la plantilla de correo " + file, e);
        }
    }
}
