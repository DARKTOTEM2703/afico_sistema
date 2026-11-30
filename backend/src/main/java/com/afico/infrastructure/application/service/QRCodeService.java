package com.afico.infrastructure.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

/**
 * Servicio para generar y validar códigos QR para clientes
 * - Genera QR único por cliente/préstamo/día
 * - Valida QR al momento del pago
 * - Los QR expiran después de 24 horas
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class QRCodeService {

    /**
     * Genera un código QR único para un cliente/préstamo
     * El QR contiene: clientId + loanId + fecha + salt
     * 
     * @param clientId ID del cliente
     * @param loanId ID del préstamo
     * @param date Fecha del pago esperado (YYYY-MM-DD)
     * @return Código QR en formato Base64
     */
    public String generateClientQR(String clientId, String loanId, String date) {
        try {
            // Crear string único
            String data = String.format("%s:%s:%s:%s", 
                clientId, 
                loanId, 
                date,
                "AFICO_SECRET_SALT_2026" // Salt secreto
            );
            
            // Hash SHA-256
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes());
            
            // Encode a Base64 (más corto para QR)
            String qrCode = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
            
            // Tomar primeros 32 caracteres (suficiente para unicidad)
            qrCode = qrCode.substring(0, 32);
            
            log.info("QR generated for client: {} loan: {} date: {}", clientId, loanId, date);
            return qrCode;
            
        } catch (Exception e) {
            log.error("Error generating QR code: {}", e.getMessage());
            throw new RuntimeException("Failed to generate QR code", e);
        }
    }

    /**
     * Valida que un código QR sea válido para un cliente/préstamo/fecha
     * 
     * @param qrCode Código QR escaneado por el cobrador
     * @param clientId ID del cliente
     * @param loanId ID del préstamo
     * @param date Fecha actual (YYYY-MM-DD)
     * @return true si el QR es válido
     */
    public boolean validateClientQR(String qrCode, String clientId, String loanId, String date) {
        try {
            // Generar QR esperado con los mismos datos
            String expectedQR = generateClientQR(clientId, loanId, date);
            
            // Comparar
            boolean isValid = expectedQR.equals(qrCode);
            
            if (isValid) {
                log.info("QR validated successfully for client: {} loan: {}", clientId, loanId);
            } else {
                log.warn("Invalid QR code for client: {} loan: {}", clientId, loanId);
            }
            
            return isValid;
            
        } catch (Exception e) {
            log.error("Error validating QR code: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Genera URL completa del QR para mostrar en email/app del cliente
     * Formato: https://app.example.com/client/qr?code=XXXXX&loan=XXXXX
     * 
     * @param qrCode Código QR generado
     * @param loanId ID del préstamo
     * @return URL completa
     */
    public String generateQRUrl(String qrCode, String loanId) {
        return String.format("https://app.example.com/client/qr?code=%s&loan=%s", qrCode, loanId);
    }

    /**
     * Genera datos para QR visual (imagen)
     * Retorna el texto que debe codificarse en la imagen QR
     * 
     * @param qrCode Código QR
     * @param clientName Nombre del cliente
     * @param amount Monto a pagar
     * @return JSON string para el QR
     */
    public String generateQRData(String qrCode, String clientName, double amount) {
        return String.format("{\"qr\":\"%s\",\"client\":\"%s\",\"amount\":%.2f}", 
            qrCode, clientName, amount);
    }
}
