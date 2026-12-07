-- Horarios de la estación en 2026: 05:30–13:30, 13:30–21:30 y 21:30–05:30 (comida de 30 min pagada).
-- Por tipo de jornada (art. 60-61 LFT): matutino mixta (30 min antes de las 06:00, máximo 7.5 h),
-- vespertino mixta (1.5 h después de las 20:00, máximo 7.5 h) y nocturno nocturna (máximo 7 h).
-- Lo que pasa del máximo diario se paga como tiempo extra (ver docs/DISENO.md del front).
-- Los roles ya asignados guardan sus propias horas: se reasignan desde Rol de turnos.

UPDATE checador_turnos SET entrada = '05:30:00', salida = '13:30:00' WHERE clave = 'M';
UPDATE checador_turnos SET entrada = '13:30:00', salida = '21:30:00' WHERE clave = 'V';
UPDATE checador_turnos SET entrada = '21:30:00', salida = '05:30:00' WHERE clave = 'N';
