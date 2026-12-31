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
  -> /api/v1/simulation/{mode, date, dashboard, expenses, loans}
       dashboard  -> préstamos, cuotas y movimientos (solo lectura)
       date       -> fecha simulada (solo administración)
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

## Fecha simulada

En **Simulación → Fecha simulada**, un administrador adelanta la fecha de negocio (hasta 5 años) o regresa a la real. La API es `PUT /api/v1/simulation/date` y `DELETE /api/v1/simulation/date`. Mientras no sea la real, todas las pantallas del personal lo avisan.

| Usa la fecha simulada | Sigue con el reloj real |
|---|---|
| Vencimientos, días de atraso, mora y semáforo | Sesiones, tokens y contraseñas |
| Resumen, ruta de cobro y simulación | Límites de peticiones e idempotencia |
| Fecha de otorgamiento y de los pagos | Cuándo se creó cada registro y quién hizo qué |
| Fecha del primer pago de un préstamo nuevo | Ubicación GPS y enlaces del portal |

Al **regresar a la fecha real**:

- La mora y el atraso se recalculan solos: no se guardan.
- Se deshacen las aplicaciones automáticas de saldo a favor que ocurrieron al adelantar; el dinero vuelve a saldo a favor.
- Los pagos registrados en una fecha futura **se conservan**, con esa fecha y abonados al préstamo, incluida la mora que hayan cubierto. Las listas por rango de fechas que terminan hoy no los muestran (el historial del préstamo sí). Para quitarlos se usa el flujo de reembolso.
- Los préstamos otorgados con fecha simulada conservan su calendario futuro.

## Cómo se calcula el interés ordinario

| Método | Cómo se captura | Cálculo |
|---|---|---|
| **Cuota fija sobre saldos** (por omisión en préstamos nuevos) | Tasa anual y plazo en meses | Interés de cada pago = capital que aún se debe × tasa anual ÷ pagos por año |
| Cargo fijo sobre el capital | Porcentaje por todo el plazo y número de cuotas | Capital × porcentaje, repartido entre las cuotas |

Pagos por año: diaria 312 (26 al mes, sin domingos), semanal 52, quincenal 26 (cada 14 días) y mensual 12. El plazo en meses se convierte a número de pagos redondeando. El interés es por periodo, no por días naturales: cada pago, incluido el primero, cobra un periodo completo. Por eso en este método el primer pago es, por omisión, un periodo después de la fecha de negocio (también al refinanciar, en la vista previa y en el comparador; en domingo pasa al lunes) y el servidor rechaza una fecha igual o anterior a ese día. Con cargo fijo el primer pago puede ser el mismo día. Cada importe se redondea a centavos y la última cuota ajusta la diferencia.

**Ejemplo (cifras ficticias).** $10,000 al 24 % anual a 12 meses con pago mensual: 11 cuotas de $945.60 y una de $945.55; interés $1,347.15; total $11,347.15.

Los préstamos que ya existían quedan como cargo fijo: no se recalculan. El refinanciamiento conserva el método del original. En cuota fija sobre saldos toma el [saldo para liquidar hoy](politica-financiera.md#2-saldo-para-liquidar-hoy), sin interés que aún no se genera; en cargo fijo toma el saldo completo. Un pago anticipado normal cobra todo el interés programado; **Liquidar hoy** es la acción que no cobra el no generado.

## Semáforo

| Color | Días de atraso (por omisión) |
|---|---|
| Al corriente | 0 |
| Atraso reciente | 1 a 7 |
| Requiere seguimiento | 8 a 30 |
| Morosidad prolongada | 31 o más |

El administrador cambia los límites desde Resumen. Es informativo: no aplica cargos ni sanciones. Un préstamo marcado como vencido sin fecha para contar días aparece en «Requiere seguimiento».

## Costos

- **Del negocio (ficticios):** se capturan como gastos `NEGOCIO` y entran en la rentabilidad estimada.
- **Técnicos del software** (servidor, correo, IA): se capturan como `TECNICO`, se muestran aparte y no entran en la rentabilidad. El sistema no los conoce por sí solo.

## Base de datos (V18)

Agrega cuatro columnas `simulated`, la tabla `estimated_expenses` y el tipo de ajuste `MORATORY_WAIVER`. No modifica importes. Los registros que ya existan quedan marcados como simulados: **confirme que son ficticios antes de aplicarla**. Respaldo antes de desplegar; reversa en `backend/db/rollback/V18__reversa.sql` (se detiene si ya hay condonaciones).

## Base de datos (V19)

Agrega `loans.interest_method` (los existentes quedan `FLAT`), `term_months`, `granted_on`, el estado `PROLONGADO` y las tablas `simulation_date_changes` y `delinquency_ranges`. No modifica importes ni calendarios. Respaldo antes de desplegar; reversa en `backend/db/rollback/V19__reversa.sql` (se detiene si ya hay préstamos sobre saldos).

## Pendiente

- No se pueden crear préstamos con fecha pasada: para ver atrasos se adelanta la fecha simulada.
- Un préstamo sin calendario no separa capital e interés: se muestra «pendiente de revisión» y no entra en «Cartera vencida» de Simulación (sí en Resumen y en la ruta).
- Solo se condona interés moratorio; no interés ordinario ni capital.
- La evaluación no usa las solicitudes de préstamo ni ingresos del cliente.
- El dashboard recorre toda la cartera en memoria para la mora: suficiente para pocos préstamos.
- El sistema no puede comprobar que los datos capturados sean ficticios.
- Las obligaciones legales no están configuradas ni se afirma cumplimiento alguno.
