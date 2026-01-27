---
title: ADR-004 - Arquitectura de Pagos en Tiempo Real con WebSocket
description: Decisión técnica sobre notificaciones en vivo de pagos
---

# ADR-004: Arquitectura de Pagos en Tiempo Real con WebSocket

## Estado
**ACEPTADO** ✅

## Contexto

En un sistema de cobranza, múltiples usuarios necesitan ver actualizaciones en tiempo real:

- 📱 **Cobradores**: Ver cuando se registra un pago en el sistema
- 💼 **Supervisores**: Monitorear pagos de su equipo en vivo
- 💻 **Admin**: Dashboard con métricas en tiempo real
- 👤 **Clientes**: Notificación inmediata cuando se confirma su pago

**Pregunta técnica**: ¿Cómo entregar estas actualizaciones eficientemente sin sobrecargar el servidor?

## Opciones Evaluadas

### Opción 1: Polling (Cliente pregunta cada X segundos) ❌
```javascript
// Cliente pregunta cada 3 segundos
setInterval(async () => {
  const payments = await fetch('/api/payments');
  updateUI(payments);
}, 3000);
```

**Desventajas**:
- ❌ Latencia de hasta 3 segundos en notificaciones
- ❌ Carga innecesaria: 20 clientes = 400+ requests/minuto
- ❌ Ancho de banda desperdiciado
- ❌ Battery drain en apps móviles
- ❌ Escalabilidad pobre (1000 clientes = problemático)

### Opción 2: Server-Sent Events (SSE) ⚠️
```javascript
// Cliente se suscribe
const sse = new EventSource('/api/stream/payments');
sse.onmessage = (event) => {
  updateUI(JSON.parse(event.data));
};
```

**Ventajas**:
- ✅ Conexión persistente
- ✅ Mejor que polling
- ✅ Fácil de implementar

**Desventajas**:
- ❌ Unidireccional (servidor → cliente)
- ❌ No es ideal para mensajería bidireccional
- ❌ Limites de conexiones concurrentes

### Opción 3: WebSocket ⭐ (ELEGIDA)
```javascript
// Cliente establece conexión bidireccional
const ws = new WebSocket('ws://localhost:8888/afico-core/payments');

ws.onmessage = (event) => {
  const payment = JSON.parse(event.data);
  updateUI(payment);
};

// Cliente puede también enviar
ws.send(JSON.stringify({ action: 'subscribe', loanId: 'loan_123' }));
```

**Ventajas**:
- ✅ Bidireccional (cliente ↔ servidor)
- ✅ Latencia ultra-baja (<100ms)
- ✅ Escalable (miles de conexiones simultáneas)
- ✅ Eficiente en ancho de banda
- ✅ Ideal para pagos en tiempo real
- ✅ Soporte en todos los navegadores modernos

**Desventajas**:
- Requiere soporte en servidor (tenemos Spring)
- Más complejo que polling
- Necesita manejo de reconexión

**Justificación**: WebSocket es el estándar de facto para aplicaciones en tiempo real.

## Decisión

**Implementar WebSocket con STOMP** (Simple Text-Oriented Messaging Protocol)

STOMP proporciona:
1. **Protocolo de mensajería** estandarizado
2. **Subscripciones**: Clientes se suscriben a tópicos
3. **Acks**: Confirmación de mensajes entregados
4. **Heartbeats**: Detección de conexiones muertas

## Arquitectura de WebSocket

```
┌─────────────┐
│   Cliente   │ (Navegador, App móvil)
└──────┬──────┘
       │ WebSocket: ws://localhost:8888/afico-core/ws
       │
┌──────▼──────────────────────────────────────┐
│  Spring WebSocket Endpoint                  │
│  - /afico-core/ws                           │
│  - Maneja conexiones/desconexiones          │
│  - Rutea mensajes a brokers                 │
└──────┬──────────────────────────────────────┘
       │
       ├─────────────────────────────────────┐
       ↓                                       ↓
┌────────────────┐                   ┌──────────────────┐
│ STOMP Broker   │                   │ Event Publisher  │
│ (SimpleBroker) │                   │ (Payment Events) │
└────────────────┘                   └──────────────────┘
       ↑
       │ Subscripciones:
       ├─ /topic/payments
       ├─ /topic/loans/{loanId}
       ├─ /topic/collectors/{collectorId}
       └─ /queue/user/{userId}
```

## Implementación

### Backend (Spring Boot)

```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Habilitador de broker interno
        config.enableSimpleBroker("/topic", "/queue");
        
        // Prefijo para mensajes del cliente
        config.setApplicationDestinationPrefixes("/app");
    }
    
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry
            .addEndpoint("/afico-core/ws")
            .setAllowedOrigins("*")
            .withSockJS();  // Fallback para navegadores viejos
    }
}

@Component
public class PaymentEventBroadcaster {
    private final SimpMessagingTemplate messagingTemplate;
    
    public void broadcastPayment(Payment payment) {
        // Enviar a todos los suscritos a /topic/payments
        messagingTemplate.convertAndSend(
            "/topic/payments",
            new PaymentEvent(payment)
        );
        
        // Enviar también al préstamo específico
        messagingTemplate.convertAndSend(
            "/topic/loans/" + payment.getLoanId(),
            new PaymentEvent(payment)
        );
    }
}
```

### Frontend (JavaScript)

```javascript
import SockJS from 'sockjs-client';
import Stomp from 'stompjs';

class PaymentWebSocket {
  constructor() {
    this.client = null;
  }
  
  connect() {
    const socket = new SockJS('http://localhost:8888/afico-core/ws');
    this.client = Stomp.over(socket);
    
    this.client.connect({}, 
      () => this.onConnected(),
      () => this.onError()
    );
  }
  
  onConnected() {
    console.log('Conectado a WebSocket');
    
    // Suscribirse a todos los pagos
    this.client.subscribe('/topic/payments', (message) => {
      const payment = JSON.parse(message.body);
      this.handlePaymentUpdate(payment);
    });
    
    // Suscribirse a un préstamo específico
    this.client.subscribe('/topic/loans/loan_123', (message) => {
      const payment = JSON.parse(message.body);
      console.log('Pago en mi préstamo:', payment);
    });
  }
  
  handlePaymentUpdate(payment) {
    console.log('Nuevo pago:', payment);
    // Actualizar UI
    document.getElementById('latest-payment').textContent = 
      `$${payment.amount} - ${new Date(payment.timestamp).toLocaleString()}`;
  }
  
  disconnect() {
    if (this.client && this.client.connected) {
      this.client.disconnect(() => {
        console.log('Desconectado');
      });
    }
  }
}

// Uso
const ws = new PaymentWebSocket();
ws.connect();
```

## Suscripciones Disponibles

| Suscripción | Quién | Datos |
|------------|------|-------|
| `/topic/payments` | Admin, Supervisores | Todos los pagos en vivo |
| `/topic/loans/{loanId}` | Cliente, Supervisor | Pagos del préstamo específico |
| `/topic/collectors/{collectorId}` | Supervisor del cobrador | Pagos realizados por el cobrador |
| `/queue/user/{userId}` | Usuario específico | Notificaciones personales |
| `/topic/daily-summary` | Admin | Resumen diario de pagos |

## Evento de Pago en WebSocket

```json
{
  "type": "PAYMENT_RECEIVED",
  "paymentId": "pay_abc123",
  "loanId": "loan_xyz789",
  "clientId": "client_456",
  "amount": 500,
  "timestamp": "2026-01-27T14:32:45.123Z",
  "collectorId": "coll_789",
  "location": {
    "latitude": 34.0522,
    "longitude": -118.2437,
    "accuracy": 4.5
  },
  "status": "CONFIRMED"
}
```

## Escalabilidad

### Fase 1: SimpleBroker (Actual)
```
┌─────────────────────┐
│ Simple Message      │
│ Broker (In-Memory)  │
│ Máx 10k conexiones  │
└─────────────────────┘
```

### Fase 2: Redis PubSub (Futuro)
```
┌──────────────┐     ┌──────────────┐
│ Servidor 1   │────│ Redis        │────│ Servidor 2   │
│ WebSocket    │     │ PubSub       │     │ WebSocket    │
└──────────────┘     └──────────────┘     └──────────────┘
```

Permite múltiples servidores compartiendo suscripciones.

### Fase 3: RabbitMQ (Enterprise)
```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│ Servidor 1   │────│ RabbitMQ     │────│ Servidor 2   │
│ WebSocket    │     │ Message      │     │ WebSocket    │
│              │     │ Broker       │     │              │
└──────────────┘     └──────────────┘     └──────────────┘
      ↓                                           ↓
   100K conex                                  100K conex
```

## Seguridad

### Autenticación en WebSocket

```java
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
        
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");
            
            if (!isValidToken(token)) {
                throw new UnauthorizedException("Invalid token");
            }
        }
        
        return message;
    }
}
```

### Rate Limiting

```java
@Component
public class WebSocketRateLimiter {
    private final Map<String, RateLimitBucket> buckets = new ConcurrentHashMap<>();
    
    public boolean allowMessage(String userId) {
        RateLimitBucket bucket = buckets.computeIfAbsent(
            userId, 
            k -> new RateLimitBucket(100, Duration.ofMinutes(1))
        );
        return bucket.tryConsume();
    }
}
```

## Reconexión Automática

```javascript
class ResilientWebSocket {
  connect() {
    // ... código de conexión ...
  }
  
  onError(error) {
    console.error('Error WebSocket:', error);
    this.reconnectWithBackoff();
  }
  
  reconnectWithBackoff(attempt = 0) {
    const delay = Math.min(1000 * Math.pow(2, attempt), 30000);
    setTimeout(() => {
      console.log(`Reintentando conexión (intento ${attempt + 1})`);
      this.connect();
    }, delay);
  }
}
```

## Testing

```java
@Test
void testPaymentBroadcast() {
    // Setup WebSocket
    StompSession session = stompClient.connect(
        "ws://localhost:8888/afico-core/ws", 
        new StompSessionHandlerAdapter() {}
    ).get();
    
    // Subscribe
    List<PaymentEvent> received = new ArrayList<>();
    session.subscribe("/topic/payments", new StompFrameHandler() {
        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            received.add((PaymentEvent) payload);
        }
    });
    
    // Publish
    Payment payment = createTestPayment();
    broadcaster.broadcastPayment(payment);
    
    // Verify
    assertTrue(received.stream()
        .anyMatch(e -> e.getPaymentId().equals(payment.getId())));
}
```

## Métricas de Éxito

- ⚡ Latencia <100ms de pago a notificación
- 📊 Soportar 10k+ conexiones WebSocket simultáneas
- 🎯 99.9% de uptime
- 💾 Uso de memoria estable <500MB para 10k conexiones
- ✅ 0 pérdidas de mensajes en desconexiones <5 segundos

---

**Documentado por**: Afico Architecture Team  
**Fecha**: 27 de enero de 2026  
**Revisor**: Jafeth Molina  
**Estado**: ACEPTADO ✅
