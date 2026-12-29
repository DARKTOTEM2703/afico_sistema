## Qué cambia
<!-- 1 a 3 líneas -->

## Cómo se verificó
- [ ] API: `cd backend && mvn test`
- [ ] Web: `cd apps/web && npm run lint && npm run typecheck && npm test`
- [ ] Punta a punta: `bash scripts/e2e.sh`

## Riesgo
- [ ] Toca migraciones, pagos o permisos (requiere revisión)
- [ ] Cambia el contrato entre la API y la web (publicar primero la API)
