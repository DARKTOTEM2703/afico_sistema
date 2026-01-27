---
title: ADR-003 - Sistema de Auditoría con GPS para Pagos
description: Decisión de incluir tracking GPS en pagos en campo
---

# ADR-003: Sistema de Auditoría con GPS para Pagos en Campo

## Estado
**ACEPTADO** ✅

## Contexto

En un sistema de microfinanzas, los cobradores visitan a los clientes para recolectar pagos en efectivo. Sin embargo, surge un problema fundamental:

**¿Cómo verifica Afico que el pago fue realmente realizado en la ubicación y hora que se reporta?**

### Problemas Identificados

1. **Cobradores que mienten sobre pagos**: "Le pagué a Juan", pero Juan nunca vio al cobrador
2. **Retrasos no documentados**: El cobrador cobra el dinero pero lo entrega días después
3. **Rutas ineficientes**: No hay visibilidad sobre dónde van los cobradores
4. **Fraude**: Cobradores que falsifican recibos

### Impacto del Negocio

- 💰 Pérdida de dinero por fraude no detectado
- 😠 Clientes descontentos sin prueba de pago
- 📉 Reguladores cuestionan la auditoría
- ⚖️ Disputas legales por "pagos no confirmados"

## Opciones Evaluadas

### Opción 1: Sin Auditoría de Ubicación ❌
**Descripción**: Solo registrar el pago digitalmente sin GPS
**Ventajas**:
- Implementación rápida
- Menos datos a almacenar

**Desventajas**:
- No hay prueba de que el pago fue en campo
- Fácil fraude
- Reguladores no lo aceptarían

**Descartada**: No viable para cumplimiento regulatorio

### Opción 2: Foto + Manual GPS ⚠️
**Descripción**: Cobrador toma foto y marca ubicación manualmente
**Ventajas**:
- Foto sirve como comprobante visual
- GPS manual para referencia

**Desventajas**:
- Fácil falsificar: cobrador en coche puede marcar ubicación falsa
- Lento: agregar GPS manualmente retrasa el flujo
- No confiable: el GPS se puede cambiar después

**Descartada**: Demasiado manipulable

### Opción 3: GPS Automático + Foto + Blockchain ⭐ (ELEGIDA)
**Descripción**: GPS automático capturado por teléfono + foto + hash de blockchain para inmutabilidad
**Ventajas**:
- ✅ GPS automático es imposible falsificar (tomado automáticamente por hardware)
- ✅ Foto proporciona prueba visual
- ✅ Blockchain hace registros inmutables
- ✅ Auditoría regulatoria completa
- ✅ Análisis de rutas para optimización
- ✅ Protección contra cobradores deshonestos

**Desventajas**:
- Requiere smartphone con GPS
- Costo de infraestructura de blockchain
- Privacy: registrar ubicaciones de clientes

**Justificación**: Los beneficios de cumplimiento y prevención de fraude superan los costos

## Decisión

**Implementar un Sistema de Auditoría Integrado con:**

1. **GPS Automático**
   - Capturado automáticamente cuando se registra el pago
   - Precisión de ±5 metros
   - Timestamp exacto (milisegundos)

2. **Fotografía de Comprobante**
   - Foto del recibo/dinero (opcional pero recomendada)
   - Almacenada en MinIO con versionamiento
   - Disponible para disputas

3. **Metadatos Auditables**
   - ID del cobrador
   - Versión de la app
   - Tipo de dispositivo
   - Red de conectividad (datos móviles vs WiFi)

4. **Blockchain (Futuro)**
   - Hash del registro en ledger inmutable
   - Prueba criptográfica de que el pago ocurrió
   - Auditoría regulatoria de nivel 1

## Datos Almacenados

```json
{
  "paymentId": "pay_abc123",
  "loanId": "loan_xyz789",
  "amount": 500,
  "currency": "USD",
  "timestamp": "2026-01-27T14:32:45.123Z",
  
  "location": {
    "latitude": 34.0522,
    "longitude": -118.2437,
    "accuracy": 4.5,        // metros
    "altitude": 45,         // metros
    "heading": 180,         // grados (dirección)
    "speed": 2.3            // m/s
  },
  
  "collector": {
    "id": "coll_456",
    "name": "Juan Pérez",
    "phoneNumber": "999-0000-0000",
    "email": "juan.perez@afico.local"
  },
  
  "device": {
    "deviceId": "device_xxx",
    "deviceType": "iPhone 13",
    "osVersion": "iOS 15.2",
    "appVersion": "2.1.0",
    "connectivity": "cellular"
  },
  
  "photo": {
    "url": "s3://afico-documents/payments/pay_abc123.jpg",
    "size": 2048576,        // bytes
    "mimeType": "image/jpeg",
    "uploadedAt": "2026-01-27T14:32:50.000Z"
  },
  
  "status": "CONFIRMED",
  "method": "CASH",
  "signature": "base64_encoded_cobrador_signature"
}
```

## Implicaciones

### Para Cobradores
- ✅ Protege su integridad: queda constancia de dónde trabajaron
- ✅ Acceso automático: no tienen que hacer nada extra
- ⚠️ Privacidad: sus ubicaciones son registradas

### Para Clientes
- ✅ Protección contra fraude: confirmación inmediata de pagos
- ✅ Acceso a comprobantes digitales
- ⚠️ Privacy: ubicación está registrada en el sistema

### Para Afico
- ✅ Cumplimiento regulatorio máximo
- ✅ Prevención de fraude interno
- ✅ Análisis de eficiencia operacional
- 💰 Costo: servidor de blockchain, almacenamiento de fotos, ancho de banda

## Implementación

### Fase 1 (Actual)
```java
// Capturar GPS automáticamente al registrar pago
@Component
public class PaymentLocationCapture {
    public PaymentAuditRecord captureLocation(Payment payment) {
        Location location = locationService.getCurrentLocation(); // Android/iOS
        
        return PaymentAuditRecord.builder()
            .paymentId(payment.getId())
            .latitude(location.getLatitude())
            .longitude(location.getLongitude())
            .accuracy(location.getAccuracy())
            .timestamp(Instant.now())
            .build();
    }
}
```

### Fase 2 (Próxima)
```java
// Agregar almacenamiento de foto
@Component
public class PaymentPhotoStorage {
    public String uploadPaymentPhoto(byte[] photoData, String paymentId) {
        String s3Key = s3Service.uploadFile(
            photoData, 
            "payments/" + paymentId + ".jpg"
        );
        return s3Service.getSignedUrl(s3Key);
    }
}
```

### Fase 3 (Futura)
```java
// Integrar blockchain para inmutabilidad
@Component
public class BlockchainAudit {
    public String registerPaymentOnBlockchain(PaymentAuditRecord record) {
        String txHash = blockchainService.registerTransaction(
            new PaymentTransaction(
                record.getPaymentId(),
                record.getLatitude(),
                record.getLongitude(),
                record.getTimestamp()
            )
        );
        return txHash;
    }
}
```

## Métricas de Éxito

- 📍 100% de pagos en campo tienen GPS registrado
- 📸 85%+ de pagos tienen foto adjunta
- 🔍 0 fraudes detectados por ubicación inconsistente
- ⏱️ <100ms de overhead por captura de GPS
- 📊 Análisis de rutas mejora eficiencia en 15%

## Riesgos y Mitigación

| Riesgo | Impacto | Mitigación |
|--------|---------|-----------|
| **Privacy de cliente** | Reputación | Solo personal autorizado accede a GPS |
| **Costo de blockchain** | Presupuesto | Usar blockchain público (bajo costo) |
| **Battery drain** | Experiencia | GPS batch processing, no continuous |
| **GPS spoofing** | Seguridad | Validar con datos de red celular |

## Alternativas Futuras

Si en el futuro surgen problemas:

1. **Tokens de Geolocalización**: En lugar de GPS continuo, generar tokens de validación
2. **NFC Tags en Ubicaciones**: Cobradores deben tocar device NFC al llegar
3. **Reconocimiento Facial**: Foto de cliente + foto de cobrador para verificar
4. **Blockchain Privado**: Cambiar a blockchain privado si el costo es alto

## Decisiones Relacionadas

- Véase [ADR-001: Hexagonal Architecture](./adr-001-hexagonal-architecture.md) para cómo se integra este componente
- Véase [ADR-002: Technology Stack](./adr-002-technology-stack.md) para infraestructura

## Referencias

- 📱 [Android Location Services](https://developer.android.com/training/location)
- 📱 [iOS Core Location](https://developer.apple.com/documentation/corelocation)
- 🔗 [Blockchain Audit Trail Pattern](https://patterns.readthedocs.io/patterns/blockchain/)
- 📖 [OWASP Geolocation Best Practices](https://owasp.org/www-community/attacks/Geolocation)

---

**Documentado por**: Afico Architecture Team  
**Fecha**: 27 de enero de 2026  
**Revisor**: Jafeth Molina  
**Estado**: ACEPTADO ✅
