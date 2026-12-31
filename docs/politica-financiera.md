# Política financiera

Cómo se aplica cada peso. Los importes de este documento son **ejemplos**, no datos reales.
Este documento describe lo que hace el sistema; **no afirma cumplimiento legal**.

## 1. Aplicación de un pago

1. Cubre las cuotas ya vencidas (o que vencen hoy), de la más antigua a la más reciente.
2. Dentro de cada cuota: interés ordinario, después interés moratorio y al final capital.
3. Un pago parcial deja la cuota como parcial. Una cuota no se marca pagada si le falta algo, incluida la mora.
4. Lo que sobra queda como **pago adelantado** (saldo a favor). No reduce capital ni cambia fechas o intereses futuros.
5. Cada cuota se cubre con ese saldo **el día que vence**, sin generar mora. No cuenta dos veces como dinero recibido.
6. Si el dinero alcanza para todo lo que falta, el préstamo se liquida (**pago anticipado**). No hay descuento de intereses: se cobra todo el interés programado. Si sobra, queda por devolver.

El sistema distingue tres clases de aplicación: obligaciones exigibles (`DUE`), pago adelantado (`ADVANCE`) y pago anticipado (`PREPAYMENT`).

**Ejemplo.** Préstamo de $1,000, 4 cuotas semanales de $300 ($250 de capital y $50 de interés). El día de la cuota 1 el cliente entrega $400:

| Dinero recibido | Aplicado a intereses | Redujo tu deuda | Pago adelantado | Saldo pendiente |
|---|---|---|---|---|
| $400.00 | $50.00 | $250.00 | $100.00 | $800.00 |

Una semana después, los $100 se aplican a la cuota 2 ($50 de interés y $50 de capital). El saldo pendiente sigue en $800.

La etiqueta "Pago adelantado" es provisional y está en un solo lugar: `apps/web/lib/payment-labels.ts`.

## 2. Interés moratorio

Se calcula **solo sobre el capital vencido pendiente**; ni el interés ordinario ni el moratorio generan mora.

Por cada préstamo se capturan, desde su contrato: tasa, tipo (anual, mensual o diaria), base de días (360 o 365 si es anual, 30 si es mensual, ninguna si es diaria), redondeo, fecha desde la que se cobra y referencia del contrato. **Si falta cualquiera, no se calcula ni se cobra** y el préstamo aparece como pendiente de revisión, con la lista de lo que falta. Tasa 0 con referencia significa que el contrato no tiene mora.

Reglas del cálculo:

- Días naturales. El día del vencimiento no genera mora; el día en que se paga se calcula sobre el capital que había antes del pago.
- Se redondea una vez, sobre el acumulado de cada cuota.
- "Cobrar desde" puede ser una fecha pasada: eso cobra atrasos anteriores. Por defecto la pantalla propone hoy.
- Cambiar las condiciones agrega una versión nueva; la mora ya cobrada se descuenta.
- Se guarda el detalle de cada cobro: fechas, días, capital, tasa, base, redondeo e importe.

**Ejemplo** (36% anual sobre 360 días; no es una tasa sugerida). La cuota 1 se paga 5 días tarde con $151.25: $50.00 a intereses, $1.25 de mora ($250 x 36% x 5 / 360) y $100.00 a capital. Desde el día siguiente la mora corre sobre $150.

## 3. Devoluciones

El historial no se borra ni se sobrescribe: cada corrección es un movimiento nuevo.

1. Alguien de oficina la **solicita** con importe y motivo, viendo antes qué cambia.
2. **Otra persona** (administrador o gerente) la **autoriza** o rechaza.
3. Quien hizo la devolución la **registra con su comprobante**. Solo entonces cambian los saldos. Solo se puede una vez.

El sistema **no mueve dinero**: registra lo que se hizo fuera. Un reembolso de un pago toma primero lo que no se había aplicado y después deshace lo que ese pago cubrió; no genera mora hacia atrás. De un pago anterior al historial de movimientos (V17) no se sabe qué cuotas cubrió: se libera dinero que no sea de ningún pago con historial, de la cuota más reciente a la más antigua. El préstamo nunca conserva dinero devuelto: si no se puede revertir completo, el reembolso se rechaza para conciliarlo a mano (si lo avisa la pasarela, no se registra, se anota el error y la pasarela volverá a avisar). El pago adelantado sin usar también se puede devolver.

Pasarela: un reembolso **total** reportado por Mercado Pago se refleja solo; uno **parcial** crea una solicitud pendiente de autorización.

## 4. Estados de un pago

| Estado | Significa | Mueve saldos |
|---|---|---|
| `PENDING` | Sin confirmar | No |
| `COMPLETED` | Confirmado | Sí |
| `CANCELLED` | Rechazado o cancelado | No |
| `REFUNDED` | Devuelto por completo | Se deshizo |

Mientras un cobro con tarjeta no tiene respuesta, no se abre otro (ni enlace de pago) para ese préstamo.

## 5. Conciliación

En el detalle del préstamo, "Conciliar" compara: lo pagado y el saldo a favor contra el historial, el saldo contra total menos pagado, cada cuota contra sus movimientos y **el dinero de los pagos registrados contra lo que el préstamo dice tener pagado**. Informa las diferencias; no corrige nada.

## 6. Préstamos sin calendario de cuotas

Existen préstamos anteriores sin cuotas registradas. Se siguen cobrando (el pago se abona al saldo), no se les inventan cuotas ni pagos, no se les calcula mora y quedan pendientes de revisión. Si lo pagado no tiene pagos que lo respalden, la conciliación lo muestra.

## 7. Base de datos

La migración `V17` solo agrega columnas y tablas. Escribe en la tabla nueva un saldo de apertura con lo que cada préstamo ya tenía pagado.

Antes de aplicarla en producción: respaldo (branch de Neon o `pg_dump`) y detener la versión anterior. Reversa manual: [`backend/db/rollback/V17__reversa.sql`](../backend/db/rollback/V17__reversa.sql) (devuelve el saldo a favor a las cuotas; hay que exportar antes el historial nuevo).

## 8. Pendiente de validar (legal y contractual)

No se ha verificado que ninguna de estas normas esté vigente o aplique a AFICO; debe revisarlo un especialista.

| Tema | Por qué importa |
|---|---|
| Figura jurídica de quien presta (configurada como `PENDIENTE`) | Define qué reglas aplican |
| Autorización firmada para aplicar un excedente a cuotas futuras (disposiciones de CONDUSEF, DOF código 5403316, art. 22; Circular 16/2007 de Banco de México) | Hoy el excedente se guarda como saldo a favor y la autorización solo se archiva como evidencia |
| Aplicar el saldo a favor el día del vencimiento aunque no haya decisión del cliente | Se hace para que no genere mora |
| Recalcular el calendario si el cliente pide abonar el excedente a capital | No implementado: no se inventa el recálculo |
| Código de Comercio, arts. 363 y 364 (interés sobre interés y orden de aplicación) | El art. 364 podría exigir cubrir todo el interés vencido antes que el capital de cualquier cuota |
| IVA sobre intereses | El sistema no lo calcula ni lo separa |
| Presentación de la tasa | Cuota fija sobre saldos con tasa anual, o cargo fijo sobre el capital (ver [modo-simulacion.md](modo-simulacion.md)) |

## 9. Limitaciones conocidas

- El refinanciamiento convierte en capital el interés ordinario no pagado (comportamiento anterior, sin cambios). Con mora pendiente no permite refinanciar.
- El tablero de indicadores no incluye la mora, y el tablero y la ruta solo consideran préstamos en estado `ACTIVE` (comportamiento anterior).
- El saldo a favor vencido se aplica al consultar o al cobrar, no con una tarea programada.
- Préstamos cargados directamente por SQL (incluidos los de demostración) no tienen historial y aparecen con diferencias al conciliar.
- Que quien autoriza sea distinto de quien solicita requiere al menos dos usuarios.
