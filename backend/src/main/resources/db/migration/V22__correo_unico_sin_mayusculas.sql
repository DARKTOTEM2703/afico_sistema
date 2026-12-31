-- El correo no distingue mayúsculas. Si ya hay cuentas repetidas no se toca ninguna ni falla el arranque:
-- la aplicación impide crear más y el índice queda por crear cuando se resuelvan a mano.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM users GROUP BY lower(email) HAVING count(*) > 1) THEN
        RAISE WARNING 'Hay correos de usuario repetidos que solo difieren en mayúsculas: no se crea uk_users_email_lower';
    ELSE
        CREATE UNIQUE INDEX uk_users_email_lower ON users (lower(email));
    END IF;
END $$;
