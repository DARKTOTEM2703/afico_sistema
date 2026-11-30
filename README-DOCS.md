# Documentación Afico Sistema

Este proyecto usa [Mintlify](https://mintlify.com) para documentación interactiva y Swagger/OpenAPI para documentación de la API.

## 🚀 Quick Start

### 1. Instalar Mintlify

```bash
npm i -g mintlify
```

### 2. Iniciar Documentación

```bash
mintlify dev
```

Esto iniciará el servidor de documentación en `http://localhost:3333`.

### 3. Acceder a Swagger UI

El backend expone Swagger UI en:
- **Swagger UI:** http://localhost:8888/afico-core/swagger-ui/index.html
- **OpenAPI Spec:** http://localhost:8888/afico-core/v3/api-docs

## 📁 Estructura de Documentación

```
.
├── mint.json                 # Configuración de Mintlify
├── docs/
│   ├── introduction.mdx      # Página de inicio
│   ├── quickstart.mdx        # Guía rápida
│   ├── installation.mdx      # Instalación detallada
│   ├── architecture/         # Arquitectura del sistema
│   │   ├── overview.mdx      # Visión general hexagonal
│   │   ├── hexagonal.mdx     # Detalles de arquitectura
│   │   ├── stack.mdx         # Stack tecnológico
│   │   └── database.mdx      # Diseño de base de datos
│   ├── guides/               # Guías paso a paso
│   │   ├── authentication.mdx
│   │   ├── loans.mdx
│   │   ├── payments.mdx
│   │   ├── gps-tracking.mdx
│   │   └── webhooks.mdx
│   └── api-reference/        # Documentación de API
│       ├── introduction.mdx
│       ├── auth/
│       ├── loans/
│       ├── payments/
│       └── gps/
└── README-DOCS.md           # Este archivo
```

## 📝 Agregar Nueva Página

1. Crea un archivo `.mdx` en la carpeta correspondiente:

```bash
touch docs/guides/nueva-guia.mdx
```

2. Agrega contenido con frontmatter:

```mdx
---
title: 'Mi Nueva Guía'
description: 'Descripción de la guía'
---

## Contenido

Tu contenido aquí...
```

3. Agrega la página a `mint.json`:

```json
{
  "navigation": [
    {
      "group": "Guides",
      "pages": [
        "guides/authentication",
        "guides/nueva-guia"  // <-- Agrega aquí
      ]
    }
  ]
}
```

## 🎨 Componentes Disponibles

### Cards

```mdx
<Card title="Título" icon="rocket" href="/link">
  Descripción
</Card>

<CardGroup cols={2}>
  <Card>...</Card>
  <Card>...</Card>
</CardGroup>
```

### Accordions

```mdx
<AccordionGroup>
  <Accordion title="Pregunta">
    Respuesta
  </Accordion>
</AccordionGroup>
```

### Steps

```mdx
<Steps>
  <Step title="Paso 1">
    Contenido del paso
  </Step>
  <Step title="Paso 2">
    Contenido del paso
  </Step>
</Steps>
```

### Code Blocks

```mdx
<CodeGroup>
```bash Terminal
comando
```

```json Output
{"resultado": "ok"}
```
</CodeGroup>
```

### Tabs

```mdx
<Tabs>
  <Tab title="JavaScript">
    ```javascript
    code
    ```
  </Tab>
  <Tab title="Python">
    ```python
    code
    ```
  </Tab>
</Tabs>
```

### Callouts

```mdx
<Note>
  Nota informativa
</Note>

<Warning>
  Advertencia importante
</Warning>

<Tip>
  Consejo útil
</Tip>
```

## 🔧 Configuración de Swagger

El backend ya tiene Swagger configurado en:

**Backend:** `src/main/java/com/afico/infrastructure/config/OpenApiConfig.java`

Para personalizar:

```java
@Bean
public OpenAPI customOpenAPI() {
    return new OpenAPI()
        .info(new Info()
            .title("API de Afico")
            .version("1.0.0")
            .description("Documentación de la API"));
}
```

## 🌐 Integración OpenAPI con Mintlify

Mintlify puede generar documentación automáticamente desde OpenAPI:

```json
// mint.json
{
  "openapi": "http://localhost:8888/afico-core/v3/api-docs"
}
```

## 📦 Build para Producción

```bash
# Build estático
mintlify build

# Preview del build
mintlify preview
```

## 🚀 Deploy

### Opción 1: Mintlify Cloud (Recomendado)

1. Conecta tu repositorio en [mintlify.com](https://mintlify.com)
2. La documentación se actualizará automáticamente con cada push

### Opción 2: Self-hosted

```bash
# Build
mintlify build

# Servir con nginx
cp -r .mintlify/build/* /var/www/docs/
```

## 📚 Recursos

- [Mintlify Docs](https://mintlify.com/docs)
- [MDX Syntax](https://mdxjs.com/)
- [OpenAPI Spec](https://swagger.io/specification/)
- [Swagger UI](https://swagger.io/tools/swagger-ui/)

## 🔍 Búsqueda

Mintlify incluye búsqueda integrada. No requiere configuración adicional.

## 🎨 Personalización

Edita `mint.json` para personalizar:

- Colores
- Logo
- Favicon
- Navegación
- Enlaces externos
- Redes sociales

## 📊 Analytics

Agrega analytics en `mint.json`:

```json
{
  "analytics": {
    "ga4": {
      "measurementId": "G-XXXXXXXXXX"
    }
  }
}
```

## 🤝 Contribuir

1. Fork el repositorio
2. Crea una rama (`git checkout -b feature/docs-improvement`)
3. Commit tus cambios (`git commit -m 'Mejora documentación'`)
4. Push a la rama (`git push origin feature/docs-improvement`)
5. Abre un Pull Request

## 📄 Licencia

Apache 2.0
