# Modo simulación

AFICO es un proyecto personal: datos ficticios, figura jurídica `PENDIENTE` y ningún movimiento de dinero real. Este es el único modo que existe.

## Candados de producción financiera

| Candado | Qué impide | Dónde |
|---|---|---|
| Modo fijo en el código | No hay variable, ajuste, ruta ni rol que lo cambie | `FinancialMode` |
| Credencial de Mercado Pago | Solo `TEST-`. Con cualquier otra no se crea ningún cliente de la pasarela: no hay cargo, enlace de pago ni consulta | `MercadoPagoGateway` |
| Clave pública | Si no es `TEST-`, no sale del servidor | `MercadoPagoController` |
| Base de datos | `CHECK (simulated)` en préstamos, pagos, movimientos y ajustes: no admite registros reales | V18 |
| Reembolsos y transferencias | La pasarela no tiene esas operaciones; devolver dinero solo registra un comprobante | `PaymentGatewayPort` |

Lo que no cubren: alguien con permiso para cambiar el código y desplegarlo. Las cuentas de prueba de Mercado Pago que entregan claves `APP_USR-` también quedan bloqueadas.

### Para habilitar dinero real en el futuro

Requiere autorización expresa del dueño y, antes, resolver: figura jurídica y registros; impuestos; contratos (tasas, moratorios, autorizaciones del cliente); revisión de seguridad; operación (conciliación, atención, respaldos). Después: cambio de código revisado y una migración que retire la restricción. No basta con cambiar una credencial.

## Arquitectura

```
Web (/admin/finanzas)
  -> /api/v1/simulation/{mode, dashboard, expenses, loans}
       dashboard  -> préstamos, cuotas y movimientos (solo lectura)
       loans      -> mismo generador de cuotas y misma fórmula de mora que la operación; no guarda nada
  -> pagos -> MercadoPagoGateway (solo TEST-) -> sandbox
```

## Qué se puede decidir con él

| Pregunta | Herramienta | Alcance |
|---|---|---|
| ¿Cuánto presté y cuánto recuperé? | Dashboard: capital prestado, recuperado y pendiente | Completo |
| ¿Cuánto interés viene y cuánto se calculó? | Intereses proyectados, calculados y cobrados | Completo |
| ¿Qué está vencido? | Cartera vencida con días de atraso | Completo |
| ¿Qué oferta conviene? | Comparación de 2 ofertas con escenarios optimista, normal y pesimista | La pantalla compara 2; la API, hasta 4 |
| ¿Le presto a este cliente? | Historial del cliente junto a la oferta | Parcial: muestra hechos, no califica |
| ¿Es rentable? | Intereses cobrados menos gastos estimados; resultado por oferta | Parcial: sin proyección de toda la cartera |

Las tasas, la parte que no se cobra, los costos y los atrasos los escribe quien consulta. El sistema no propone ninguno.

**Ejemplo (cifras ficticias).** $1,000 MXN, 20 % por todo el plazo, 4 cuotas semanales, 10 % sin cobrar, $50 de costo, mora del 36 % anual sobre 360 días y 5 días de atraso por cuota: se cobran $1,080.00, se pierden $120.00, la mora aporta $4.50 y el resultado estimado es $34.50.

## Costos

- **Del negocio (ficticios):** se capturan como gastos `NEGOCIO` y entran en la rentabilidad estimada.
- **Técnicos del software** (servidor, correo, IA): se capturan como `TECNICO`, se muestran aparte y no entran en la rentabilidad. El sistema no los conoce por sí solo.

## Base de datos (V18)

Agrega cuatro columnas `simulated`, la tabla `estimated_expenses` y el tipo de ajuste `MORATORY_WAIVER`. No modifica importes. Los registros que ya existan quedan marcados como simulados: **confirme que son ficticios antes de aplicarla**. Respaldo antes de desplegar; reversa en `backend/db/rollback/V18__reversa.sql` (se detiene si ya hay condonaciones).

## Pendiente

- No se puede adelantar el reloj ni crear préstamos con fecha pasada: los atrasos solo se simulan en el comparador o dejando pasar el tiempo.
- Solo se condona interés moratorio; no interés ordinario ni capital.
- La evaluación no usa las solicitudes de préstamo ni ingresos del cliente.
- El dashboard recorre toda la cartera en memoria para la mora: suficiente para pocos préstamos.
- El sistema no puede comprobar que los datos capturados sean ficticios.
- Las obligaciones legales no están configuradas ni se afirma cumplimiento alguno.
