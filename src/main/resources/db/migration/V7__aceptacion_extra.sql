-- Aceptación del trabajador para el tiempo extra autorizado (el extra es voluntario, art. 68 LFT).
-- aceptacion: NULL = pendiente, ACEPTO o RECHAZO. Si se aumentan los minutos, la aceptación vuelve a quedar pendiente.
ALTER TABLE checador_autorizaciones_extra ADD COLUMN autorizo VARCHAR(80) NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN aceptacion VARCHAR(10) NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN aceptacion_fecha TIMESTAMP NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN aceptacion_medio VARCHAR(20) NULL;
ALTER TABLE checador_autorizaciones_extra ADD COLUMN aceptacion_nota VARCHAR(200) NULL;
