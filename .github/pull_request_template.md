## Qué cambia
<!-- 1–3 líneas -->

## Cómo se verificó
- [ ] `mvn test` (backend) / `npx tsc --noEmit` y `npm run build` (apps)
- [ ] Probado contra BD real si toca persistencia o rutas

## Riesgo
- [ ] Toca migraciones, pagos o autorización (requiere revisión)
- [ ] Cambia contratos de API (apps actualizadas en el mismo PR)
