-- Cambios de turno del día a día (favores, coberturas, devoluciones y descansos movidos).
-- El rol (horario asignado) no se toca: cada cambio es una excepción de un día que se queda en la bitácora.
-- Nunca se borra: se cancela con su motivo, para no perder la trazabilidad de turnos y descansos.
--
--  INTERCAMBIO     cubre_id trabaja el turno de personal_id; personal_id le debe el día (saldo pendiente)
--  COBERTURA       cubre_id trabaja el turno de personal_id sin devolución; la ausencia es con o sin goce
--  DEVOLUCION      paga un INTERCAMBIO (devuelve_id): quien debía cubre ahora a quien lo cubrió
--  MOVER_DESCANSO  personal_id trabaja su descanso (fecha) y descansa fecha_descanso, dentro de la semana
CREATE TABLE checador_cambios_turno (
  id INT AUTO_INCREMENT PRIMARY KEY,
  fecha DATE NOT NULL,
  tipo VARCHAR(20) NOT NULL,
  personal_id INT NOT NULL,                    -- quien deja el turno (o quien mueve su descanso)
  cubre_id INT NULL,                           -- quien lo trabaja (NULL en MOVER_DESCANSO)
  entrada TIME NOT NULL,                       -- turno que se cubre / se trabaja
  salida TIME NOT NULL,
  comida_min SMALLINT NOT NULL DEFAULT 0,
  fecha_descanso DATE NULL,                    -- MOVER_DESCANSO: día que descansa a cambio
  devuelve_id INT NULL,                        -- DEVOLUCION: el intercambio que paga
  goce BOOLEAN NULL,                           -- COBERTURA: la ausencia es con goce de sueldo
  motivo VARCHAR(200),
  solicito VARCHAR(80),                        -- quién lo pidió
  autorizo VARCHAR(80),                        -- quién lo autorizó (encargado, gerente)
  cancelado BOOLEAN NOT NULL DEFAULT FALSE,
  cancelado_motivo VARCHAR(200),
  creado TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cambio_personal FOREIGN KEY (personal_id) REFERENCES checador_personal(id),
  CONSTRAINT fk_cambio_cubre FOREIGN KEY (cubre_id) REFERENCES checador_personal(id),
  CONSTRAINT fk_cambio_devuelve FOREIGN KEY (devuelve_id) REFERENCES checador_cambios_turno(id)
);
CREATE INDEX ix_cambio_fecha ON checador_cambios_turno (fecha);
CREATE INDEX ix_cambio_descanso ON checador_cambios_turno (fecha_descanso);
