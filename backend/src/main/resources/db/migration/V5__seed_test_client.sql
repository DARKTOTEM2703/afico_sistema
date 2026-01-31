-- V5: Seed un cliente de prueba para desarrollo
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM clients LIMIT 1) THEN
    INSERT INTO clients (full_name, phone, address, status)
    VALUES ('Cliente Prueba', '9990000000', 'Calle 60 x 45, Mérida Yucatán', 'ACTIVE');
  END IF;
END $$;
