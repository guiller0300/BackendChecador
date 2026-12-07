-- Catálogos iniciales (los mismos valores por defecto que usa el front). Todo se edita después desde la app.

INSERT INTO checador_turnos (clave, nombre, entrada, salida, comida_min, color, orden) VALUES
  ('M', 'Matutino',   '06:00:00', '14:00:00', 30, '#e8a200', 1),
  ('V', 'Vespertino', '14:00:00', '22:00:00', 30, '#8a3f8f', 2),
  ('N', 'Nocturno',   '22:00:00', '06:00:00', 30, '#26407f', 3);

-- Reforma art. 123 (DOF 03/03/2026) y LFT (DOF 01/05/2026).
INSERT INTO checador_limites_ley (anio, horas, extra_doble_semana, extra_max_dia, extra_max_dias, extra_triple_max_semana, jornada_max_dia) VALUES
  (2026, 48,  9, 4, 4, 4, 12),
  (2027, 46,  9, 4, 4, 4, 12),
  (2028, 44, 10, 4, 4, 4, 12),
  (2029, 42, 11, 4, 4, 4, 12),
  (2030, 40, 12, 4, 4, 4, 12);

INSERT INTO checador_conceptos_permiso
  (id, clave, nombre, pagado, cuenta_trabajado, max_horas, horas_mes, horas_anio, veces_mes, veces_anio, excedente_id, tipo_sugerido, requiere_comprobante, activo) VALUES
  ( 1, 'IMSS',    'IMSS o médico',                     TRUE,  FALSE, NULL, 1.5,  NULL, NULL, NULL, 2,    'SALIDA_REGRESO',    TRUE,  TRUE),
  ( 2, 'IMSS-NP', 'IMSS o médico sin goce',            FALSE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'SALIDA_REGRESO',    TRUE,  TRUE),
  ( 3, 'PER',     'Asunto personal',                   FALSE, FALSE, 4.0,  NULL, NULL, 2,    12,   4,    'SALIDA_REGRESO',    FALSE, TRUE),
  ( 4, 'EXC',     'Permisos excedidos',                FALSE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'SALIDA_REGRESO',    FALSE, TRUE),
  ( 5, 'DIA',     'Día personal sin goce',             FALSE, FALSE, NULL, NULL, NULL, NULL, 3,    4,    'DIA_COMPLETO',      FALSE, TRUE),
  ( 6, 'VAC',     'Vacaciones',                        TRUE,  FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'DIA_COMPLETO',      FALSE, TRUE),
  ( 7, 'INC',     'Incapacidad IMSS',                  FALSE, FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'DIA_COMPLETO',      TRUE,  TRUE),
  ( 8, 'FAL',     'Fallecimiento de familiar',         TRUE,  FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'DIA_COMPLETO',      TRUE,  TRUE),
  ( 9, 'NAC',     'Nacimiento o adopción',             TRUE,  FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'DIA_COMPLETO',      TRUE,  TRUE),
  (10, 'TRA',     'Trámite o compra para la estación', TRUE,  TRUE,  NULL, NULL, NULL, NULL, NULL, NULL, 'SALIDA_REGRESO',    FALSE, TRUE),
  (11, 'CAP',     'Capacitación',                      TRUE,  TRUE,  NULL, NULL, NULL, NULL, NULL, NULL, 'DIA_COMPLETO',      FALSE, TRUE),
  (12, 'HOR',     'Cambio de horario por trabajo',     TRUE,  FALSE, NULL, NULL, NULL, NULL, NULL, NULL, 'ENTRADA_TARDE',     FALSE, TRUE);

-- Días de descanso obligatorio (art. 74 LFT).
INSERT INTO checador_festivos (fecha, nombre) VALUES
  ('2026-01-01', 'Año Nuevo'),
  ('2026-02-02', 'Día de la Constitución'),
  ('2026-03-16', 'Natalicio de Benito Juárez'),
  ('2026-05-01', 'Día del Trabajo'),
  ('2026-09-16', 'Día de la Independencia'),
  ('2026-11-16', 'Día de la Revolución'),
  ('2026-12-25', 'Navidad'),
  ('2027-01-01', 'Año Nuevo'),
  ('2027-02-01', 'Día de la Constitución'),
  ('2027-03-15', 'Natalicio de Benito Juárez'),
  ('2027-05-01', 'Día del Trabajo'),
  ('2027-09-16', 'Día de la Independencia'),
  ('2027-11-15', 'Día de la Revolución'),
  ('2027-12-25', 'Navidad');

-- El checador de la estación. Captura su número de serie (SN) en "Checadores" para recibir el push ADMS.
INSERT INTO checador_relojes (nombre, ubicacion, modelo, serie, ip, puerto, protocolo, uso, activo) VALUES
  ('Checador de personal', 'Oficina de la estación', 'ZKTeco SenseFace M2F Pro LR', NULL, NULL, 4370, 'ADMS', 'ACCESO', TRUE);
