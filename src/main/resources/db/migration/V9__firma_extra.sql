-- Aceptación del tiempo extra firmada por el propio trabajador en pantalla (docs/DISENO.md del front, "Firma del trabajador").
-- El trabajador entra con su número y un NIP propio; lo que firma se guarda con su SHA-256, encadenado a la firma anterior.

-- NIP del trabajador para firmar (no es el PIN del checador). Se guarda con PBKDF2 y sal; nunca en claro.
-- cambiar = TRUE: lo asignó RH y la persona tiene que poner uno suyo antes de firmar.
CREATE TABLE checador_nip (
  personal_id INT PRIMARY KEY,
  nip_hash VARCHAR(120) NOT NULL,
  cambiar BOOLEAN NOT NULL DEFAULT TRUE,
  intentos INT NOT NULL DEFAULT 0,
  bloqueado_hasta DATETIME NULL,
  actualizado DATETIME NOT NULL,
  CONSTRAINT fk_nip_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id)
);

-- Una fila por cada vez que el trabajador acepta o rechaza en pantalla. Solo se insertan: nunca se actualizan ni se borran.
-- documento: el JSON exacto que se hasheó (autorización, texto que vio, decisión, fecha, equipo, huellas de la firma y
-- hash_anterior). hash = SHA-256 de documento. Sin llave foránea a la autorización: si la quitan, la firma se conserva.
CREATE TABLE checador_firmas_extra (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  autorizacion_id INT NOT NULL,
  personal_id INT NOT NULL,
  decision VARCHAR(10) NOT NULL,              -- ACEPTO | RECHAZO
  minutos INT NOT NULL,
  documento TEXT NOT NULL,
  hash CHAR(64) NOT NULL,
  hash_anterior CHAR(64) NOT NULL,
  firma_png MEDIUMBLOB NOT NULL,
  trazos MEDIUMTEXT NOT NULL,                 -- puntos de la firma con su tiempo (signature_pad toData)
  equipo VARCHAR(200) NULL,                   -- IP y navegador desde donde se firmó
  creado DATETIME NOT NULL,
  CONSTRAINT uq_firma_hash UNIQUE (hash)
);
CREATE INDEX ix_firma_autorizacion ON checador_firmas_extra (autorizacion_id);

-- La autorización apunta a la firma que la aceptó o rechazó (medio FIRMA_DIGITAL).
ALTER TABLE checador_autorizaciones_extra ADD COLUMN aceptacion_firma_id BIGINT NULL;
