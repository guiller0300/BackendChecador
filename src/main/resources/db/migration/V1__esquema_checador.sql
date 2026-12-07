-- Esquema del checador (docs/DISENO.md §5 del front ModuloChecador40Hrs).
-- Escrito para MySQL 8 y compatible con H2 en modo MySQL (perfil "h2" y pruebas):
-- por eso se usa VARCHAR en lugar de ENUM y los índices van en sentencias aparte.

CREATE TABLE checador_relojes (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(60) NOT NULL,
  ubicacion VARCHAR(80),
  modelo VARCHAR(60),                          -- ZKTeco SenseFace M2F Pro LR
  serie VARCHAR(40),                           -- SN: con él se identifica en el push ADMS
  ip VARCHAR(45),
  puerto INT NOT NULL DEFAULT 4370,
  protocolo VARCHAR(10) NOT NULL DEFAULT 'ADMS',   -- ADMS | TCP
  uso VARCHAR(10) NOT NULL DEFAULT 'ACCESO',       -- ACCESO | COMEDOR | AMBOS
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  ultima_conexion DATETIME NULL,               -- último contacto del equipo por ADMS
  CONSTRAINT uq_reloj_serie UNIQUE (serie)
);

CREATE TABLE checador_personal (
  id INT AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(10) NOT NULL,                 -- = ID de usuario (PIN) en el checador
  nombre VARCHAR(120) NOT NULL,
  departamento VARCHAR(60),                    -- Despacho, Tienda, Vigilancia...
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT uq_personal_numero UNIQUE (numero)
);

-- Checada cruda tal como sale del equipo (nunca se modifica).
CREATE TABLE checador_marcas (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  reloj_id INT NOT NULL,
  numero_empleado VARCHAR(10) NOT NULL,        -- ID de usuario en el equipo
  personal_id INT NULL,
  fecha_hora DATETIME NOT NULL,                -- con segundos
  estado TINYINT NULL,                         -- 0 entrada, 1 salida, 2 sale a descanso, 3 regresa, 4/5 extra
  verificacion VARCHAR(12) NULL,               -- ROSTRO, PALMA, HUELLA, TARJETA, CONTRASENA
  creado TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_marca UNIQUE (reloj_id, numero_empleado, fecha_hora),
  CONSTRAINT fk_marca_reloj FOREIGN KEY (reloj_id) REFERENCES checador_relojes(id)
);
CREATE INDEX ix_marca_fecha ON checador_marcas (fecha_hora);
CREATE INDEX ix_marca_numero_fecha ON checador_marcas (numero_empleado, fecha_hora);

CREATE TABLE checador_turnos (
  clave VARCHAR(3) PRIMARY KEY,                -- M, V, N
  nombre VARCHAR(30) NOT NULL,
  entrada TIME NOT NULL,
  salida TIME NOT NULL,
  comida_min SMALLINT NOT NULL DEFAULT 30,
  color CHAR(7) NOT NULL,
  orden TINYINT NOT NULL                       -- orden de la rotación
);

CREATE TABLE checador_horarios (
  id INT AUTO_INCREMENT PRIMARY KEY,
  clave VARCHAR(15) NOT NULL,                  -- R-MMDMMMM para los roles
  nombre VARCHAR(120) NOT NULL,
  comida_cuenta_jornada BOOLEAN NOT NULL DEFAULT FALSE,
  origen VARCHAR(10) NOT NULL DEFAULT 'MANUAL',    -- MANUAL | ROL
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT uq_horario_clave UNIQUE (clave)
);

CREATE TABLE checador_horarios_dias (
  horario_id INT NOT NULL,
  dia_semana TINYINT NOT NULL,                 -- 0 = domingo ... 6 = sábado
  entrada TIME NOT NULL,
  salida TIME NOT NULL,                        -- menor que entrada = cruza medianoche
  comida_min SMALLINT NOT NULL DEFAULT 0,
  PRIMARY KEY (horario_id, dia_semana),
  CONSTRAINT fk_dia_horario FOREIGN KEY (horario_id) REFERENCES checador_horarios(id)
);

CREATE TABLE checador_asignaciones (
  id INT AUTO_INCREMENT PRIMARY KEY,
  personal_id INT NOT NULL,
  horario_id INT NOT NULL,
  desde DATE NOT NULL,
  hasta DATE NULL,
  usuario_id INT,
  creado TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_asig_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id),
  CONSTRAINT fk_asig_horario FOREIGN KEY (horario_id) REFERENCES checador_horarios(id)
);
CREATE INDEX ix_asig_persona ON checador_asignaciones (personal_id, desde);

CREATE TABLE checador_conceptos_permiso (
  id INT PRIMARY KEY,                          -- clave de nómina
  clave VARCHAR(10),
  nombre VARCHAR(80) NOT NULL,
  pagado BOOLEAN NOT NULL,
  cuenta_trabajado BOOLEAN NOT NULL DEFAULT FALSE,
  max_horas DECIMAL(4,1) NULL,
  horas_mes DECIMAL(5,1) NULL,
  horas_anio DECIMAL(6,1) NULL,
  veces_mes TINYINT NULL,
  veces_anio SMALLINT NULL,
  excedente_id INT NULL,
  tipo_sugerido VARCHAR(20),
  requiere_comprobante BOOLEAN NOT NULL DEFAULT FALSE,
  activo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE checador_permisos (
  id INT AUTO_INCREMENT PRIMARY KEY,
  personal_id INT NOT NULL,
  fecha DATE NOT NULL,
  tipo VARCHAR(20) NOT NULL,                   -- ENTRADA_TARDE | SALIDA_ANTICIPADA | SALIDA_REGRESO | DIA_COMPLETO
  hora TIME NULL,
  hasta TIME NULL,                             -- regreso (SALIDA_REGRESO)
  minutos SMALLINT NULL,
  motivo VARCHAR(200),
  usuario_id INT,
  creado TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_permiso_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id)
);
CREATE INDEX ix_permiso_fecha ON checador_permisos (fecha, personal_id);

CREATE TABLE checador_permisos_partes (
  permiso_id INT NOT NULL,
  concepto_id INT NOT NULL,
  minutos SMALLINT NOT NULL,
  PRIMARY KEY (permiso_id, concepto_id),
  CONSTRAINT fk_parte_permiso FOREIGN KEY (permiso_id) REFERENCES checador_permisos(id) ON DELETE CASCADE,
  CONSTRAINT fk_parte_concepto FOREIGN KEY (concepto_id) REFERENCES checador_conceptos_permiso(id)
);

CREATE TABLE checador_autorizaciones_extra (
  id INT AUTO_INCREMENT PRIMARY KEY,
  personal_id INT NOT NULL,
  fecha DATE NOT NULL,
  minutos SMALLINT NOT NULL,
  motivo VARCHAR(200),
  autorizo_id INT,
  creado TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_extra UNIQUE (personal_id, fecha),
  CONSTRAINT fk_extra_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id)
);

CREATE TABLE checador_festivos (
  fecha DATE PRIMARY KEY,
  nombre VARCHAR(80) NOT NULL
);

-- valor guardado como JSON (número, booleano, texto o null) para conservar el tipo que usa el front.
CREATE TABLE checador_reglas (
  clave VARCHAR(40) PRIMARY KEY,
  valor VARCHAR(200) NULL
);

CREATE TABLE checador_limites_ley (
  anio SMALLINT PRIMARY KEY,
  horas TINYINT NOT NULL,
  extra_doble_semana TINYINT NOT NULL,
  extra_max_dia TINYINT NOT NULL,
  extra_max_dias TINYINT NOT NULL,
  extra_triple_max_semana TINYINT NOT NULL DEFAULT 4,
  jornada_max_dia TINYINT NOT NULL DEFAULT 12
);
