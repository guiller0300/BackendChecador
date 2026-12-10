-- Auditoría en todas las tablas, con la convención del ERP (TurboERP):
--   activo          1 = vigente, 0 = borrado (ya no se borra con DELETE: se marca en 0)
--   creado          cuándo se dio de alta (las filas que ya existían quedan con la fecha de esta migración, salvo las
--                   tablas que ya tenían creado)
--   creado_por      usuario del ERP que la dio de alta (id de PERSONAL, encabezado X-Usuario-Id); NULL si la escribió
--                   el checador, la pantalla del trabajador o el sistema
--   modificado      último cambio (también al marcar activo = 0)
--   modificado_por  usuario del ERP del último cambio
--
-- En checador_personal, checador_relojes, checador_horarios y checador_conceptos_permiso activo ya existía y se
-- conserva su sentido: activo = 0 es "dado de baja" y la fila se sigue mostrando (bajas, historial).
-- En las demás, activo = 0 es borrado: las consultas solo leen las filas con activo = 1.
-- Las tablas con llave natural (turnos, días de horario, partes de permiso, festivos, reglas, límites de ley, NIP)
-- ya no se borran y se vuelven a insertar: se actualiza la fila que cambia y se marca en 0 la que ya no viene.

-- checador_relojes
ALTER TABLE checador_relojes ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_relojes ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_relojes ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_relojes ADD COLUMN modificado_por INT NULL;

-- checador_personal
ALTER TABLE checador_personal ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_personal ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_personal ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_personal ADD COLUMN modificado_por INT NULL;

-- checador_marcas
ALTER TABLE checador_marcas ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_marcas ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_marcas ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_marcas ADD COLUMN modificado_por INT NULL;

-- checador_turnos
ALTER TABLE checador_turnos ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_turnos ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_turnos ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_turnos ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_turnos ADD COLUMN modificado_por INT NULL;

-- checador_horarios
ALTER TABLE checador_horarios ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_horarios ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_horarios ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_horarios ADD COLUMN modificado_por INT NULL;

-- checador_horarios_dias
ALTER TABLE checador_horarios_dias ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_horarios_dias ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_horarios_dias ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_horarios_dias ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_horarios_dias ADD COLUMN modificado_por INT NULL;

-- checador_asignaciones
ALTER TABLE checador_asignaciones ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_asignaciones ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_asignaciones ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_asignaciones ADD COLUMN modificado_por INT NULL;

-- checador_conceptos_permiso
ALTER TABLE checador_conceptos_permiso ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_conceptos_permiso ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_conceptos_permiso ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_conceptos_permiso ADD COLUMN modificado_por INT NULL;

-- checador_permisos
ALTER TABLE checador_permisos ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_permisos ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_permisos ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_permisos ADD COLUMN modificado_por INT NULL;

-- checador_permisos_partes
ALTER TABLE checador_permisos_partes ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_permisos_partes ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_permisos_partes ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_permisos_partes ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_permisos_partes ADD COLUMN modificado_por INT NULL;

-- checador_autorizaciones_extra
ALTER TABLE checador_autorizaciones_extra ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN modificado_por INT NULL;

-- checador_festivos
ALTER TABLE checador_festivos ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_festivos ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_festivos ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_festivos ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_festivos ADD COLUMN modificado_por INT NULL;

-- checador_reglas
ALTER TABLE checador_reglas ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_reglas ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_reglas ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_reglas ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_reglas ADD COLUMN modificado_por INT NULL;

-- checador_limites_ley
ALTER TABLE checador_limites_ley ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_limites_ley ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_limites_ley ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_limites_ley ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_limites_ley ADD COLUMN modificado_por INT NULL;

-- checador_cambios_turno
ALTER TABLE checador_cambios_turno ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_cambios_turno ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_cambios_turno ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_cambios_turno ADD COLUMN modificado_por INT NULL;

-- checador_empresa
ALTER TABLE checador_empresa ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_empresa ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_empresa ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_empresa ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_empresa ADD COLUMN modificado_por INT NULL;

-- checador_nip
ALTER TABLE checador_nip ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_nip ADD COLUMN creado DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE checador_nip ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_nip ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_nip ADD COLUMN modificado_por INT NULL;

-- checador_firmas_extra
ALTER TABLE checador_firmas_extra ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE checador_firmas_extra ADD COLUMN creado_por INT NULL;
ALTER TABLE checador_firmas_extra ADD COLUMN modificado DATETIME NULL;
ALTER TABLE checador_firmas_extra ADD COLUMN modificado_por INT NULL;
