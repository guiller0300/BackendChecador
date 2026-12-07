-- Días de descanso obligatorio (art. 74 LFT) de 2027 a 2030 que no venían en V2.
-- Incluye la jornada electoral federal (fr. IX: 2027 y 2030) y la transmisión del Poder Ejecutivo (fr. VII: 1 oct 2030).
-- Los días que la empresa da por costumbre se agregan en la pantalla Festivos.
INSERT INTO checador_festivos (fecha, nombre) VALUES
  ('2027-06-06', 'Jornada electoral federal'),
  ('2028-01-01', 'Año Nuevo'),
  ('2028-02-07', 'Día de la Constitución'),
  ('2028-03-20', 'Natalicio de Benito Juárez'),
  ('2028-05-01', 'Día del Trabajo'),
  ('2028-09-16', 'Día de la Independencia'),
  ('2028-11-20', 'Día de la Revolución'),
  ('2028-12-25', 'Navidad'),
  ('2029-01-01', 'Año Nuevo'),
  ('2029-02-05', 'Día de la Constitución'),
  ('2029-03-19', 'Natalicio de Benito Juárez'),
  ('2029-05-01', 'Día del Trabajo'),
  ('2029-09-16', 'Día de la Independencia'),
  ('2029-11-19', 'Día de la Revolución'),
  ('2029-12-25', 'Navidad'),
  ('2030-01-01', 'Año Nuevo'),
  ('2030-02-04', 'Día de la Constitución'),
  ('2030-03-18', 'Natalicio de Benito Juárez'),
  ('2030-05-01', 'Día del Trabajo'),
  ('2030-06-02', 'Jornada electoral federal'),
  ('2030-09-16', 'Día de la Independencia'),
  ('2030-10-01', 'Transmisión del Poder Ejecutivo Federal'),
  ('2030-11-18', 'Día de la Revolución'),
  ('2030-12-25', 'Navidad');
