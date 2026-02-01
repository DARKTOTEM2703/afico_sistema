# 🚀 Guía de Configuración Inicial del Sistema AFICO

## 📋 Flujo de Creación de Cuentas (Mundo Real)

### 1️⃣ **Primera Cuenta - El Dueño (ADMIN)**

**Responsable:** Desarrollador (TÚ)

**¿Cuándo?** Una sola vez, durante el primer deployment en producción

**¿Cómo?**

#### Opción A: Script Automático (Recomendado) ⭐

El sistema incluye un `DataSeeder` que crea automáticamente el primer admin si no hay usuarios.

```bash
# 1. Configura las credenciales iniciales en application.properties
afico.admin.initial-email=propietario@example.com
afico.admin.initial-password=Temporal2024!
afico.admin.initial-name=Juan Pérez - Propietario

# 2. Inicia el backend por primera vez
java -jar afico-core-banking-1.0.0-SNAPSHOT.jar

# 3. El sistema automáticamente crea el admin y muestra las credenciales en el log
```

#### Opción B: Script SQL Manual

Si prefieres no usar el DataSeeder:

```sql
-- Ejecutar SOLO UNA VEZ en la base de datos PostgreSQL
INSERT INTO users (
    user_id, 
    email, 
    password, 
    full_name, 
    phone_number, 
    role, 
    status, 
    created_at, 
    updated_at
) VALUES (
    gen_random_uuid(),
    'propietario@example.com',
    -- Contraseña: "Temporal2024!" hasheada con BCrypt (10 rounds)
    '$2a$10$qE4K9GJFxBxXxE4K9GJFxeYxE4K9GJFxBxXxE4K9GJFxBxXxE4K9G',
    'Juan Pérez - Propietario',
    '+52 9990000000',
    'ADMIN',
    'ACTIVE',
    NOW(),
    NOW()
);
```

**⚠️ IMPORTANTE:** Genera tu propio hash BCrypt:
```bash
# Opción 1: Usando Java
echo -n "TuContraseñaAquí" | java -jar bcrypt-tool.jar

# Opción 2: Online (solo para pruebas)
https://bcrypt-generator.com/
```

---

### 2️⃣ **Cuentas de Empleados - El Dueño las crea**

**Responsable:** Dueño de la empresa (ADMIN)

**¿Cuándo?** Después de hacer login por primera vez

**¿Cómo?**

1. El dueño hace login en: `http://localhost:3002/login`
2. Cambia su contraseña desde el perfil
3. Va a la sección "Usuarios" en el panel admin
4. Crea cuentas para:
   - **GERENTE:** Gerente general (acceso completo)
   - **OPERADOR:** Ejecutivos de crédito (aprobaciones, pagos)
   - **COBRADOR:** Cobradores de campo (solo su cartera)

**Endpoints disponibles:**

```http
POST /api/v1/users
Authorization: Bearer <TOKEN_DEL_ADMIN>
Content-Type: application/json

{
  "email": "gerente@example.com",
  "password": "Temporal123!",
  "fullName": "María López",
  "phoneNumber": "+52 9990000000",
  "role": "GERENTE"
}
```

**Roles disponibles:**
- `ADMIN` - Dueño/Super administrador
- `GERENTE` - Gerente general
- `OPERADOR` - Ejecutivo de crédito
- `COBRADOR` - Cobrador de campo

---

### 3️⃣ **Cuentas de Clientes - Autoregistro**

**Responsable:** El cliente final

**¿Cuándo?** Cuando el cliente quiera solicitar un préstamo

**¿Cómo?**

1. El cliente descarga la app o visita el portal
2. Se registra con su número de teléfono
3. Recibe un código de verificación por SMS
4. Completa su perfil (nombre, dirección, etc.)
5. Automáticamente se crea con rol `CLIENT`

**Endpoint:**

```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "phoneNumber": "+52 9990000000",
  "fullName": "Pedro Ramírez",
  "email": "pedro@example.com"
}
```

---

## 🔐 Mejores Prácticas de Seguridad

### Para el Desarrollador:

1. **NUNCA** hardcodees contraseñas en el código
2. Usa variables de entorno para credenciales iniciales
3. Documenta las credenciales del admin en un archivo seguro
4. Entrega las credenciales personalmente o vía canal seguro
5. Deshabilita el DataSeeder después del primer deploy:
   ```properties
   afico.seed.enabled=false
   ```

### Para el Dueño/Admin:

1. **CAMBIAR** la contraseña inmediatamente después del primer login
2. Usar contraseñas fuertes (min. 12 caracteres, mayúsculas, números, símbolos)
3. No compartir credenciales con empleados
4. Activar 2FA si está disponible
5. Revisar logs de acceso regularmente

### Para Empleados:

1. Cada empleado debe tener su propia cuenta
2. Usar contraseñas únicas (no reutilizar)
3. Cambiar contraseña cada 90 días
4. Reportar accesos sospechosos

### Para Clientes:

1. Verificar número de teléfono antes de aprobar préstamos
2. No compartir códigos de verificación
3. Usar PIN/contraseña segura en la app móvil

---

## 🛠️ Comandos Útiles para Administración

### Crear un usuario manualmente (para emergencias):

```bash
# Conectarse a la base de datos
psql -U afico_user -d afico_core_db

# Listar todos los usuarios
SELECT user_id, email, full_name, role, status FROM users;

# Cambiar rol de un usuario
UPDATE users SET role = 'ADMIN' WHERE email = 'usuario@example.com';

# Desactivar usuario
UPDATE users SET status = 'INACTIVE' WHERE email = 'usuario@example.com';

# Resetear contraseña (contraseña: "Temporal123!")
UPDATE users 
SET password = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy' 
WHERE email = 'usuario@example.com';
```

### Ver estadísticas del sistema:

```bash
# Total de usuarios por rol
SELECT role, COUNT(*) FROM users GROUP BY role;

# Usuarios activos
SELECT COUNT(*) FROM users WHERE status = 'ACTIVE';

# Último login de cada usuario
SELECT email, full_name, last_login 
FROM users 
ORDER BY last_login DESC;
```

---

## 📝 Checklist de Deployment Inicial

- [ ] 1. Configurar base de datos PostgreSQL
- [ ] 2. Configurar variables de entorno en `application.properties`
- [ ] 3. Configurar credenciales iniciales del admin
- [ ] 4. Compilar backend: `mvn clean package`
- [ ] 5. Iniciar backend por primera vez
- [ ] 6. Verificar que se creó el usuario admin (revisar logs)
- [ ] 7. Guardar credenciales del admin en lugar seguro
- [ ] 8. Entregar credenciales al dueño
- [ ] 9. Deshabilitar DataSeeder: `afico.seed.enabled=false`
- [ ] 10. Probar login con el admin
- [ ] 11. Forzar cambio de contraseña del admin
- [ ] 12. Crear cuentas de empleados iniciales
- [ ] 13. Configurar aplicación cliente para autoregistro
- [ ] 14. Probar flujo completo de registro de cliente

---

## 🆘 Solución de Problemas

### "No puedo crear el primer admin"

```bash
# Verificar que no haya usuarios
SELECT COUNT(*) FROM users;

# Si hay usuarios antiguos, limpiar tabla (CUIDADO en producción)
TRUNCATE TABLE users CASCADE;

# Reiniciar el backend
```

### "Olvidé las credenciales del admin"

```bash
# Opción 1: Revisar logs del primer arranque
cat /tmp/afico-backend.log | grep "Usuario ADMIN"

# Opción 2: Resetear contraseña en la base de datos
UPDATE users 
SET password = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy' 
WHERE role = 'ADMIN';
# Nueva contraseña: "Temporal123!"
```

### "El DataSeeder no se ejecuta"

```properties
# Verificar en application.properties
afico.seed.enabled=true

# Verificar logs de Spring Boot al iniciar
```

---

## 📞 Contacto

Para soporte técnico o dudas sobre el sistema, contactar al desarrollador.

**Documentación adicional:**
- [SYSTEM_FLOW_DIAGRAM.md](SYSTEM_FLOW_DIAGRAM.md) - Flujos del sistema
- [SECURITY.md](../SECURITY.md) - Guía de seguridad completa
- [README.md](../backend/README.md) - Documentación del backend
