-- Login del sistema (docs/DISENO.md del front, "Login y roles"). Se entra con el número de empleado y una contraseña;
-- el rol decide qué puede ver y guardar. El NIP de checador_nip es otra cosa: solo sirve para firmar el tiempo extra.
--
-- rol: ADMINISTRADOR (todo, incluida la configuración y los usuarios), ENCARGADO (operación, permisos, cambios de turno
--      y autorizar tiempo extra), CONSULTA (solo ver y sacar reportes).
-- contrasena_hash: PBKDF2-HMAC-SHA256 con sal, igual que el NIP; nunca en claro.
-- cambiar = TRUE: la puso el administrador y la persona tiene que poner una suya al entrar.
CREATE TABLE checador_usuarios (
  personal_id INT PRIMARY KEY,
  rol VARCHAR(20) NOT NULL,
  contrasena_hash VARCHAR(120) NOT NULL,
  cambiar BOOLEAN NOT NULL DEFAULT TRUE,
  intentos INT NOT NULL DEFAULT 0,
  bloqueado_hasta DATETIME NULL,
  ultimo_acceso DATETIME NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creado_por INT NULL,
  modificado DATETIME NULL,
  modificado_por INT NULL,
  CONSTRAINT fk_usuarios_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id)
);
