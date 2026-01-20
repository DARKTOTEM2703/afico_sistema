# 📱 Apps - Afico Sistema

Este directorio contiene las 3 aplicaciones frontend del sistema Afico.

## 🗂️ Estructura

```
apps/
├── cliente/          # 🔐 Magic Link - Cliente Web
├── admin/            # 💻 Dashboard - Panel Administrativo
└── cobrador/         # 📱 PWA - Aplicación Cobrador
```

---

## 1️⃣ CLIENTE

**Tipo:** Web Responsiva (Magic Link)  
**Stack:** Next.js 14 + TypeScript + Shadcn/ui  
**Autenticación:** Magic Link (sin contraseña)  
**Acceso:** `https://cliente.example.com`

### Características
- ✅ Login con email (Magic Link)
- ✅ Vista de préstamos activos
- ✅ Historial de pagos
- ✅ Solicitud de nuevo préstamo
- ✅ Responsive (mobile + desktop)
- ❌ No requiere PWA ni offline

### Comandos
```bash
cd cliente
npm install
npm run dev      # http://localhost:3000
npm run build
npm run start
```

---

## 2️⃣ ADMIN

**Tipo:** Dashboard Web/Mobile Responsivo  
**Stack:** Next.js 14 + TypeScript + Shadcn/ui  
**Autenticación:** Login tradicional (usuario + contraseña)  
**Acceso:** `https://admin.example.com`

### Características
- ✅ Login con usuario/contraseña
- ✅ Gestión de expedientes
- ✅ Reportes y estadísticas
- ✅ Configuración del sistema
- ✅ CRUD clientes, préstamos, pagos
- ✅ Responsive (optimizado para desktop pero funciona en mobile)
- ❌ No requiere PWA ni offline

### Comandos
```bash
cd admin
npm install
npm run dev      # http://localhost:3001
npm run build
npm run start
```

---

## 3️⃣ COBRADOR

**Tipo:** PWA (Progressive Web App)  
**Stack:** Next.js 14 + TypeScript + Shadcn/ui + PWA  
**Autenticación:** Magic Link  
**Acceso:** `https://cobrador.example.com`

### Características
- ✅ Login con Magic Link
- ✅ PWA (installable)
- ✅ Offline-first (IndexedDB + Service Worker)
- ✅ Captura GPS en pagos (RF-06)
- ✅ Sincronización automática
- ✅ Rutas de cobro
- ✅ Optimizado para mobile

### Comandos
```bash
cd cobrador
npm install
npm run dev      # http://localhost:3002
npm run build
npm run start
```

---

## 🔧 Desarrollo

### Instalar todas las apps
```bash
cd /home/usuario/Documentos/afico_sistema/apps
for app in cliente admin cobrador; do
  (cd $app && npm install)
done
```

### Correr todas en paralelo
```bash
# Terminal 1
cd cliente && npm run dev

# Terminal 2
cd admin && npm run dev

# Terminal 3
cd cobrador && npm run dev
```

### Puertos por defecto
- Cliente: `http://localhost:3000`
- Admin: `http://localhost:3001`
- Cobrador: `http://localhost:3002`

---

## 📦 Dependencias Compartidas

Todas las apps usan:
- **Next.js 14** (App Router)
- **TypeScript**
- **Shadcn/ui** (componentes UI)
- **Tailwind CSS**
- **React Hook Form + Zod** (formularios)

---

## 🚀 Deployment

### Cliente
```bash
cd cliente
npm run build
npm run start
# Deploy en: Vercel/Netlify/Docker
```

### Admin
```bash
cd admin
npm run build
npm run start
# Deploy en: Vercel/Netlify/Docker
```

### Cobrador (PWA)
```bash
cd cobrador
npm run build
npm run start
# Deploy en: Vercel/Netlify/Docker
# Requiere HTTPS para PWA
```

---

## 📋 TODO

- [ ] Implementar Magic Link en cliente y cobrador (RF-07)
- [ ] Configurar Service Worker en cobrador (CE-02)
- [ ] Setup IndexedDB en cobrador (CE-03)
- [ ] Integrar backend API (JWT tokens)
- [ ] Configurar variables de entorno (.env.local)
- [ ] Setup tests (Jest + Cypress)
- [ ] Dockerfiles individuales

---

**Última actualización:** 19 de Enero de 2026  
**Versión:** 0.1.0
