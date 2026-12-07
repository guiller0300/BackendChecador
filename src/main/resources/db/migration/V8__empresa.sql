-- Datos del patrón para los encabezados de los reportes (registro de jornada, acuerdo del registro).
-- Una sola fila (id = 1); se captura en la pantalla Reportes.
CREATE TABLE checador_empresa (
  id TINYINT PRIMARY KEY,
  razon_social VARCHAR(150) NULL,
  rfc VARCHAR(13) NULL,
  registro_patronal VARCHAR(20) NULL,      -- IMSS
  domicilio VARCHAR(250) NULL,             -- del centro de trabajo (donde está el checador)
  ciudad VARCHAR(100) NULL,                -- lugar de firma: "Cuautitlán Izcalli, Estado de México"
  representante VARCHAR(120) NULL,         -- quien firma por el patrón
  cargo_representante VARCHAR(80) NULL
);
INSERT INTO checador_empresa (id) VALUES (1);
