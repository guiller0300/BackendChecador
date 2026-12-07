-- Datos de empleado para el catálogo de personal y la plantilla 24 h.
ALTER TABLE checador_personal ADD COLUMN puesto VARCHAR(40) NULL;
ALTER TABLE checador_personal ADD COLUMN fecha_ingreso DATE NULL;
ALTER TABLE checador_personal ADD COLUMN salario_diario DECIMAL(10,2) NULL;

-- Quien ya estaba en Despacho queda como despachador; lo demás se captura en Empleados.
UPDATE checador_personal SET puesto = 'Despachador' WHERE departamento = 'Despacho' AND puesto IS NULL;
