package com.afico.infrastructure.application.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/** Correos de acceso. Nunca incluyen contraseñas: solo un enlace de un uso para que cada quien cree la suya. */
@Slf4j
@Service
public class EmailService {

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
        return send(email, "Activa tu cuenta de AFICO", page(fullName,
                "Tu cuenta de cobrador ya está creada. Para entrar, elige tu contraseña:", "Activar mi cuenta", token));
    }

    /** @return false si el correo no salió, para que quien lo pidió pueda enterarse */
    public boolean sendPasswordResetEmail(String email, String fullName, String token) {
        return send(email, "Crea una nueva contraseña de AFICO", page(fullName,
                "Recibimos una solicitud para cambiar tu contraseña:", "Crear nueva contraseña", token));
    }

    private boolean send(String to, String subject, String html) {
        if (mailSender == null) {
            log.warn("Correo sin configurar (MAIL_HOST): no se envió \"{}\"", subject);
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            return true;
        } catch (Exception e) {
            log.error("No se pudo enviar \"{}\": {}", subject, e.getMessage());
            return false;
        }
    }

    private String page(String fullName, String intro, String action, String token) {
        return """
            <!DOCTYPE html>
            <html lang="es">
            <body style="font-family: Arial, sans-serif; color: #0F172A; line-height: 1.6;">
                <div style="max-width: 560px; margin: 0 auto; padding: 24px;">
                    <p>Hola, <strong>%s</strong>:</p>
                    <p>%s</p>
                    <p><a href="%s/activar?token=%s" style="display: inline-block; background: #0B2B48; color: #FFFFFF; \
            padding: 12px 24px; text-decoration: none; border-radius: 8px;">%s</a></p>
                    <p>El enlace vence en 24 horas y solo sirve una vez. No lo compartas.</p>
                    <p style="font-size: 12px; color: #64748B;">Si no esperabas este correo, avisa a tu administrador.</p>
                </div>
            </body>
            </html>
            """.formatted(HtmlUtils.htmlEscape(fullName), intro, frontendUrl, token, action);
    }
}
