# 🧪 GUÍA DE TESTING - Calendario de Pagos + Mercado Pago

Fecha: 1 de Febrero de 2026

---

## ✅ PRE-REQUISITOS

1. **Backend corriendo:**
   ```bash
   cd backend
   mvn spring-boot:run
   # Puerto: 8888
   # URL: http://localhost:8888/afico-core/api/v1
   ```

2. **Frontend corriendo:**
   ```bash
   cd apps/cliente
   npm run dev
   # Puerto: 3001 (usualmente)
   # URL: http://localhost:3001
   ```

3. **Bases de datos:**
   - PostgreSQL en localhost:5433
   - Redis en localhost:6379 (opcional para este test)

4. **Credenciales Mercado Pago:** (en `/backend/.env`)
   ```
   MERCADOPAGO_ACCESS_TOKEN=TEST-0000000000000000-000000-xxxx
   MERCADOPAGO_PUBLIC_KEY=TEST-55ce0c3f-119e-4328-9e8c-b94304e54bcf
   ```

---

## 🔍 TEST 1: Generación Automática de Schedule

### Objetivo
Verificar que al crear un préstamo, se genere automáticamente el calendario con domingos saltados.

### Pasos

**1. Crear un préstamo via API:**

```bash
curl -X POST http://localhost:8888/afico-core/api/v1/loans \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -d '{
    "clientId": "550e8400-e29b-41d4-a716-446655440000",
    "principalAmount": 3000.00,
    "interestRate": 0,
    "frequency": "DAILY",
    "numberOfInstallments": 26,
    "startDate": "2026-02-02"
  }'
```

**Respuesta esperada:**
```json
{
  "success": true,
  "loanId": "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "principalAmount": 3000.00,
  "numberOfInstallments": 26,
  "dailyPayment": 115.38,
  "startDate": "2026-02-02",
  "endDate": "2026-03-05"
}
```

**2. Obtener el schedule:**

```bash
curl -X GET http://localhost:8888/afico-core/api/v1/loans/xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx/amortization-schedule \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

**Respuesta esperada:**
```json
[
  {
    "installmentNumber": 1,
    "dueDate": "2026-02-03",
    "dayOfMonth": 3,
    "dayOfWeek": "mar",
    "isSunday": false,
    "amount": 115.38,
    "status": "PENDING",
    "paidAmount": 0
  },
  {
    "installmentNumber": 2,
    "dueDate": "2026-02-04",
    "dayOfMonth": 4,
    "dayOfWeek": "mié",
    "isSunday": false,
    "amount": 115.38,
    "status": "PENDING",
    "paidAmount": 0
  },
  // ...
  // Observar que NO HAY 1 de marzo (domingo) = saltado ✓
  {
    "installmentNumber": 21,
    "dueDate": "2026-03-02",
    "dayOfMonth": 2,
    "dayOfWeek": "lun",
    "isSunday": false,
    "amount": 115.38,
    "status": "PENDING",
    "paidAmount": 0
  }
]
```

### Verificaciones
- [ ] Total de cuotas = 26 (exacto, sin domingos)
- [ ] Monto por cuota = $115.38 (3000 / 26)
- [ ] Domingos están saltados (no aparecen en el schedule)
- [ ] Fechas son secuenciales (respetan fin de semana)

---

## 🎨 TEST 2: Calendario Visual (Frontend)

### Objetivo
Verificar que el componente `payment-calendar.tsx` renderiza correctamente.

### Pasos

**1. Navegar al portal del cliente:**
- URL: `http://localhost:3001` (o tu puerto)
- Hacer login con usuario CLIENTE

**2. Seleccionar un préstamo:**
- Ir a "Mis Préstamos"
- Seleccionar cualquier préstamo activo

**3. Desplazarse hasta "Calendario de Pagos":**
- Debe aparecer un grid con:
  - **7 columnas** (lunes a domingo)
  - **Números del 1 al ~30** (dependiendo del mes)
  - **Colores:**
    - Verde = Pagado ✓
    - Rojo = Atrasado ⚠
    - Amarillo = Por pagar ○
    - Gris = Domingo (sin cobro, opaco)

**4. Verificar tabla detallada:**
- Debajo debe haber tabla con:
  - # | Fecha | Monto | Estado
  - Todos los 26+ registros del schedule

### Verificaciones
- [ ] Grid se renderiza sin errores
- [ ] Todos los domingos son grises/opacos
- [ ] Colores se aplican correctamente
- [ ] Tabla muestra todos los items
- [ ] Resumen al pie (X Pagadas, Y Atrasadas, Z Por pagar)

---

## 💳 TEST 3: Formulario de Pago Embebido

### Objetivo
Verificar que el formulario de tarjeta funciona sin redireccionar.

### Pasos

**1. En el mismo préstamo, buscar botón "Pagar ahora":**
- Debe estar en la sección "Saldo Pendiente"

**2. Hacer clic en "Pagar ahora":**
- Se abre un **modal** (no redirección)
- El cliente permanece en la misma página ✓

**3. Modal contiene formulario con campos:**
- Nombre del titular
- Número de tarjeta (16 dígitos)
- Email
- Mes vencimiento
- Año vencimiento
- CVV (3-4 dígitos)

**4. Completar con tarjeta de prueba:**

```
Nombre: APRO Juan Perez
Tarjeta: 4075 5957 1648 3764
Email: juan@example.com
Mes: 11
Año: 2030
CVV: 123
```

**5. Hacer clic en "Pagar $115.38":**
- Mostrar loading spinner
- **NO debe redirigir** ✓
- Respuesta esperada: **"✅ Pago registrado"** (verde)

### Verificaciones
- [ ] Modal abre sin redireccionar
- [ ] Validaciones de formulario funcionan (inténtalo vacío)
- [ ] Loading spinner aparece durante procesamiento
- [ ] Respuesta exitosa muestra mensaje verde
- [ ] Modal cierra automáticamente después de 3 segundos

---

## 🔗 TEST 4: Integración con Mercado Pago

### Objetivo
Verificar que el backend procesa correctamente el token.

### Pasos

**1. Capturar request en DevTools (Frontend):**
- Abrir DevTools (F12)
- Ir a Network
- Completar formulario de pago
- Ver el POST que se envía

**Request esperado:**
```json
POST /api/v1/payments/mercadopago/process-payment

{
  "loanId": 1,
  "amount": 115.38,
  "description": "Pago de cuota préstamo AFICO",
  "cardToken": "ff86f79a-34e6-4f47-8b0f-8e48c0c8c812",
  "cardholderName": "Juan Perez",
  "cardholderEmail": "juan@example.com",
  "installments": 1
}
```

**2. Verificar respuesta del servidor:**
- Status: **200 OK**
- Body:
```json
{
  "success": true,
  "message": "Pago procesado exitosamente",
  "paymentId": "1234567890",
  "status": "approved"
}
```

**3. Revisar logs del backend:**
```
✅ Payment processed with token: Status=approved, PaymentID=1234567890, ...
```

### Verificaciones
- [ ] Request incluye token de tarjeta
- [ ] Response status es 200
- [ ] Response incluye paymentId
- [ ] Status es "approved" o "pending"
- [ ] No se ve número de tarjeta en ningún lado (seguridad)

---

## 🧪 TEST 5: Diferentes Estados de Tarjeta

### Objetivo
Probar que el sistema maneja correctamente diferentes respuestas de Mercado Pago.

### Casos de Prueba

**Caso 1: Pago Aprobado**
```
Nombre: APRO Juan Perez
Tarjeta: 4075 5957 1648 3764
Resultado esperado: ✅ approved
```

**Caso 2: Pago Pendiente**
```
Nombre: CONT Juan Perez
Tarjeta: 5474 9254 3267 0366
Resultado esperado: ⏳ pending
```

**Caso 3: Fondos Insuficientes**
```
Nombre: FUND Juan Perez
Tarjeta: 4189 1412 2126 7633
Resultado esperado: ❌ Fondos insuficientes
```

**Caso 4: CVV Inválido**
```
Nombre: SECU Juan Perez
Tarjeta: 5579 0534 6148 2647
CVV: 000
Resultado esperado: ❌ Código de seguridad inválido
```

### Verificaciones
- [ ] Aprobado: Modal muestra "✅ Pago registrado"
- [ ] Pendiente: Modal muestra "⏳ Pago en proceso..."
- [ ] Fondos: Modal muestra error rojo correspondiente
- [ ] CVV: Validación rechaza CVV inválido

---

## 📊 TEST 6: Cálculo Correcto de Cuotas

### Objetivo
Verificar que el cálculo de cuotas es exacto.

### Casos de Prueba

| Monto | Cuotas | Cuota Diaria | Verificar |
|-------|--------|--------------|-----------|
| $2600 | 26 | $100.00 | Suma = $2600 |
| $5200 | 52 | $100.00 | Suma = $5200 |
| $8000 | 80 | $100.00 | Suma = $8000 |
| $3000 | 26 | $115.38 | Suma ≈ $3000 |

### Pasos
1. Crear préstamo con cada monto/plazo
2. Obtener schedule
3. Sumar todos los `amount`
4. Verificar que = monto original (±rounding)

```bash
# Script para verificar
curl -s http://localhost:8888/afico-core/api/v1/loans/{ID}/amortization-schedule | \
  jq '[.[].amount] | add'
```

### Verificaciones
- [ ] Sumatoria coincide con monto original
- [ ] No hay redondeos excesivos
- [ ] Todas las cuotas son iguales

---

## 🌍 TEST 7: Domingos Automáticamente Saltados

### Objetivo
Verificar que los domingos se saltan en el schedule.

### Pasos

**1. Crear préstamo que caiga en domingo:**
```bash
# Crear para que primer pago sea domingo 8 de febrero
curl -X POST http://localhost:8888/afico-core/api/v1/loans \
  -d '{
    "startDate": "2026-02-06",  # viernes
    ...
  }'
```

**2. Revisar schedule:**
- Primer pago: 2026-02-07 (sábado)
- Segundo pago: 2026-02-09 (lunes) ← SALTÓ domingo 8
- Tercera: 2026-02-10 (martes)

**3. Contar domingos en calendario visual:**
- Debe haber menos domingos que otros días
- Todos los domingos = grises/opacos

### Verificaciones
- [ ] No hay pago programado para domingos
- [ ] Si una fecha cae domingo, se mueve a lunes
- [ ] Calendario visual marca domingos en gris

---

## 🚀 TEST 8: Modelos de Pago (Futuro)

### Objetivo (cuando se implemente)
Verificar que soporta DAILY, WEEKLY, MONTHLY

### Casos
- [ ] DAILY: 26 cuotas en ~1 mes, sin domingos
- [ ] WEEKLY: 13 cuotas, 1 por semana
- [ ] MONTHLY: 12 cuotas, 1 por mes

---

## 📝 CHECKLIST FINAL

### Backend
- [ ] Compila sin errores (`mvn clean compile`)
- [ ] Tests pasen (si existen)
- [ ] Logs muestran operaciones esperadas
- [ ] API retorna datos en formato correcto

### Frontend
- [ ] Compila sin errores (`npx tsc --noEmit`)
- [ ] Componente payment-calendar renderiza
- [ ] payment-form abre en modal
- [ ] Validaciones de formulario funcionan

### Integración
- [ ] Frontend → Backend: Token se envía correctamente
- [ ] Backend → Mercado Pago: Payment se procesa
- [ ] Mercado Pago → Backend: Respuesta se recibe
- [ ] Backend → Frontend: Respuesta se muestra

### Datos
- [ ] Schedule tiene 26, 52 o 80 items (según modalidad)
- [ ] Domingos están saltados en todas las fechas
- [ ] Montos suman exactamente el capital prestado
- [ ] Estados de cuota son correctos (PENDING/PAID)

---

## 🐛 Si Algo Falla

### Error: "MERCADOPAGO_ACCESS_TOKEN not found"
```bash
# Verificar que .env tiene las credenciales
cat backend/.env | grep MERCADOPAGO

# Si no las tiene, agregar:
MERCADOPAGO_ACCESS_TOKEN=TEST-0000000000000000-000000-xxxx
MERCADOPAGO_PUBLIC_KEY=TEST-55ce0c3f-119e-4328-9e8c-b94304e54bcf
```

### Error: "Invalid card token"
```
Solución: La tarjeta enviada no es de prueba válida.
Usar solo tarjetas de: https://www.mercadopago.com.mx/developers/es/reference/payments/_payments_test
```

### Error: "CORS blocked"
```
Solución: Verificar que backend CORS está configurado
backend/application.properties:
spring.web.cors.allowed-origins=http://localhost:3001
```

### Error: "Schedule vacío"
```
Solución: El GET endpoint aún no está completamente implementado.
Contactar al equipo de backend para agregar JPA repository.
```

---

## 📞 CONTACTO / SOPORTE

Si tienes dudas:
1. Revisar [SPRINT_PAGOS_COMPLETADO.md](./SPRINT_PAGOS_COMPLETADO.md)
2. Revisar logs del backend: `/var/log/afico/app.log`
3. Revisar console del navegador: F12 → Console

---

Generado: 2026-02-01
Versión: 1.0
Estado: LISTO PARA TESTING ✅
