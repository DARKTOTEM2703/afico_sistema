package com.afico.infrastructure.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import jakarta.mail.internet.MimeMessage;

@Slf4j
@Service
public class EmailService {
    
    @Autowired(required = false)
    private JavaMailSender mailSender;
    
    @Value("${app.email.from:soporte@example.com}")
    private String fromEmail;
    
    @Value("${app.frontend.url:http://localhost:3001}")
    private String frontendUrl;
    
    /**
     * Enviar email de bienvenida a nuevo cobrador
     */
    public void sendCollectorWelcomeEmail(String email, String fullName, 
                                         String temporaryPassword, String magicLinkToken) {
        try {
            if (mailSender == null) {
                log.warn("⚠️ EmailService no configurado. Saltando envío.");
                log.info("📧 [SIMULADO] Email a: {}", email);
                log.info("   - Nombre: {}", fullName);
                log.debug("   - Contraseña temporal generada");
                log.debug("   - Magic Link token generado");
                // NO loguear credenciales por seguridad
                return;
            }
            
            String magicLinkUrl = frontendUrl + "/cobrador/magic-link/" + magicLinkToken;
            
            String htmlContent = buildWelcomeEmailHtml(fullName, email, temporaryPassword, magicLinkUrl);
            
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("¡Bienvenido a Afico Sistema!");
            helper.setText(htmlContent, true); // true para HTML
            
            mailSender.send(message);
            log.info("✅ Email de bienvenida enviado a: {}", email);
            
        } catch (Exception e) {
            log.error("❌ Error enviando email de bienvenida: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Enviar email de recuperación de contraseña
     */
    public void sendPasswordResetEmail(String email, String fullName, String magicLinkToken) {
        try {
            if (mailSender == null) {
                log.warn("⚠️ EmailService no configurado. Saltando envío.");
                log.info("📧 [SIMULADO] Email de recuperación a: {}", email);
                log.debug("   - Magic Link token generado");
                // NO loguear credenciales por seguridad
                return;
            }
            
            String magicLinkUrl = frontendUrl + "/cobrador/magic-link/" + magicLinkToken;
            String htmlContent = buildPasswordResetEmailHtml(fullName, magicLinkUrl);
            
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("Recupera tu contraseña en Afico");
            helper.setText(htmlContent, true);
            
            mailSender.send(message);
            log.info("✅ Email de recuperación enviado a: {}", email);
            
        } catch (Exception e) {
            log.error("❌ Error enviando email de recuperación: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Construir HTML del email de bienvenida
     */
    private String buildWelcomeEmailHtml(String fullName, String email, 
                                        String temporaryPassword, String magicLinkUrl) {
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; color: #333; line-height: 1.6; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: #1e40af; color: white; padding: 20px; text-align: center; border-radius: 5px 5px 0 0; }
                    .content { background: #f9f9f9; padding: 20px; border: 1px solid #ddd; }
                    .footer { background: #f0f0f0; padding: 10px; text-align: center; font-size: 12px; border-radius: 0 0 5px 5px; }
                    .button { display: inline-block; background: #1976d2; color: white; padding: 12px 24px; text-decoration: none; border-radius: 5px; margin: 20px 0; }
                    .alert { background: #fff3cd; border: 1px solid #ffc107; padding: 15px; border-radius: 5px; margin: 20px 0; }
                    code { background: #f5f5f5; padding: 2px 6px; border-radius: 3px; font-family: monospace; }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <h1>¡Bienvenido a Afico Sistema!</h1>
                    </div>
                    <div class="content">
                        <p>Hola <strong>%s</strong>,</p>
                        
                        <p>Tu cuenta de cobrador ha sido creada en el sistema Afico. Aquí están tus datos de acceso:</p>
                        
                        <div class="alert">
                            <p><strong>📧 Email:</strong> <code>%s</code></p>
                            <p><strong>🔐 Contraseña temporal:</strong> <code>%s</code></p>
                        </div>
                        
                        <p><strong style="color: #d32f2f;">⚠️ Importante por seguridad:</strong></p>
                        <ul>
                            <li>✓ Guarda tu contraseña en un lugar seguro</li>
                            <li>✓ NO la compartas por WhatsApp, email o mensajes</li>
                            <li>✓ Cambia tu contraseña en el primer login</li>
                            <li>✓ El magic link expira en 24 horas</li>
                        </ul>
                        
                        <p style="margin-top: 30px;"><strong>🔗 Acceso rápido (Magic Link):</strong></p>
                        <p>Haz clic en el botón de abajo para acceder sin ingresar contraseña:</p>
                        
                        <center>
                            <a href="%s" class="button">Acceder ahora a Afico</a>
                        </center>
                        
                        <p style="font-size: 12px; color: #999;">
                            Si no solicitaste esta cuenta o tienes problemas, contacta con tu administrador.
                        </p>
                    </div>
                    <div class="footer">
                        <p>Afico Sistema - Sistema de Gestión de Cobranza</p>
                        <p>© 2026 Todos los derechos reservados</p>
                    </div>
                </div>
            </body>
            </html>
            """.formatted(fullName, email, temporaryPassword, magicLinkUrl);
    }
    
    /**
     * Construir HTML del email de recuperación de contraseña
     */
    private String buildPasswordResetEmailHtml(String fullName, String magicLinkUrl) {
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; color: #333; line-height: 1.6; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: #1e40af; color: white; padding: 20px; text-align: center; border-radius: 5px 5px 0 0; }
                    .content { background: #f9f9f9; padding: 20px; border: 1px solid #ddd; }
                    .footer { background: #f0f0f0; padding: 10px; text-align: center; font-size: 12px; border-radius: 0 0 5px 5px; }
                    .button { display: inline-block; background: #d32f2f; color: white; padding: 12px 24px; text-decoration: none; border-radius: 5px; margin: 20px 0; }
                    .alert { background: #f8d7da; border: 1px solid #f5c6cb; padding: 15px; border-radius: 5px; margin: 20px 0; }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <h1>Recupera tu contraseña</h1>
                    </div>
                    <div class="content">
                        <p>Hola <strong>%s</strong>,</p>
                        
                        <p>Tu administrador ha solicitado la recuperación de tu contraseña. Haz clic en el botón de abajo para establecer una nueva:</p>
                        
                        <center>
                            <a href="%s" class="button">Cambiar contraseña</a>
                        </center>
                        
                        <div class="alert">
                            <p><strong>⏰ Importante:</strong> Este enlace expira en <strong>24 horas</strong></p>
                        </div>
                        
                        <p><strong>Si no solicitaste recuperar tu contraseña:</strong></p>
                        <p>Ignora este email. Si tienes dudas, contacta con tu administrador.</p>
                        
                    </div>
                    <div class="footer">
                        <p>Afico Sistema - Sistema de Gestión de Cobranza</p>
                        <p>© 2026 Todos los derechos reservados</p>
                    </div>
                </div>
            </body>
            </html>
            """.formatted(fullName, magicLinkUrl);
    }
    
    /**
     * Enviar email de confirmación de pago al cliente
     */
    public void sendPaymentConfirmation(String email, String fullName, 
                                       double amount, double balance, String paymentCode) {
        try {
            if (mailSender == null) {
                log.warn("⚠️ EmailService no configurado. Saltando envío.");
                log.info("📧 [SIMULADO] Email de pago a: {}", email);
                log.info("   - Monto: ${}", amount);
                log.info("   - Saldo: ${}", balance);
                log.info("   - Código: {}", paymentCode);
                return;
            }
            
            String htmlContent = buildPaymentConfirmationHtml(fullName, amount, balance, paymentCode);
            
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("✅ Pago Registrado - Afico");
            helper.setText(htmlContent, true);
            
            mailSender.send(message);
            log.info("✅ Email de confirmación enviado a: {}", email);
            
        } catch (Exception e) {
            log.error("❌ Error enviando email de confirmación: {}", e.getMessage(), e);
        }
    }
    
    /**
     * Construir HTML del email de confirmación de pago
     */
    private String buildPaymentConfirmationHtml(String fullName, double amount, 
                                               double balance, String paymentCode) {
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <style>
                    body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: linear-gradient(135deg, #1e3a8a 0%%, #3b82f6 100%%); color: white; padding: 30px; text-align: center; border-radius: 10px 10px 0 0; }
                    .content { background: #f9fafb; padding: 30px; }
                    .payment-box { background: white; padding: 20px; border-radius: 8px; margin: 20px 0; border-left: 4px solid #10b981; }
                    .amount { font-size: 32px; font-weight: bold; color: #10b981; margin: 10px 0; }
                    .balance { font-size: 20px; color: #64748b; margin: 10px 0; }
                    .code { background: #f1f5f9; padding: 10px; border-radius: 5px; font-family: monospace; margin: 10px 0; }
                    .button { display: inline-block; padding: 12px 30px; background: #3b82f6; color: white; text-decoration: none; border-radius: 5px; margin: 20px 0; }
                    .footer { text-align: center; color: #64748b; margin-top: 30px; padding: 20px; font-size: 12px; }
                    .check-icon { font-size: 48px; }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="header">
                        <div class="check-icon">✅</div>
                        <h1>¡Pago Registrado!</h1>
                        <p>Tu pago ha sido procesado correctamente</p>
                    </div>
                    
                    <div class="content">
                        <p><strong>Hola %s,</strong></p>
                        
                        <p>Confirmamos que hemos recibido tu pago. Aquí están los detalles:</p>
                        
                        <div class="payment-box">
                            <p><strong>💰 Monto Pagado:</strong></p>
                            <div class="amount">$%.2f</div>
                            
                            <p><strong>📊 Saldo Restante:</strong></p>
                            <div class="balance">$%.2f</div>
                            
                            <p><strong>🔖 Código de Pago:</strong></p>
                            <div class="code">%s</div>
                            
                            <p style="color: #64748b; font-size: 14px; margin-top: 15px;">
                                📅 Fecha: %s
                            </p>
                        </div>
                        
                        <p>Guarda este código de pago para tu referencia. Puedes consultarlo en cualquier momento.</p>
                        
                        <p><strong>¿Necesitas ayuda?</strong></p>
                        <p>Si tienes alguna pregunta sobre tu pago o tu préstamo, no dudes en contactarnos.</p>
                        
                        <center>
                            <a href="%s/cliente" class="button">Ver Mi Cuenta</a>
                        </center>
                    </div>
                    
                    <div class="footer">
                        <p>Afico Sistema - Sistema de Gestión de Cobranza</p>
                        <p>© 2026 Todos los derechos reservados</p>
                        <p style="margin-top: 10px; color: #94a3b8;">
                            Este es un email automático, por favor no respondas a este mensaje.
                        </p>
                    </div>
                </div>
            </body>
            </html>
            """.formatted(
                fullName, 
                amount, 
                balance, 
                paymentCode,
                java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                frontendUrl
            );
    }
}
