package com.checador.POJO;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Tiempo extra autorizado a una persona en un día (uno por persona y fecha). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AutorizacionExtra {
	private Integer id;
	private Integer personal_id;
	private LocalDate fecha;
	private Integer minutos;
	private String motivo;
	/** Quién autorizó (nombre del encargado). */
	private String autorizo;
	/** Aceptación del trabajador (el extra es voluntario, art. 68 LFT): null = pendiente, ACEPTO o RECHAZO. */
	private String aceptacion;
	private LocalDateTime aceptacion_fecha;
	/** FIRMA (constancia firmada), DIGITAL (mensaje, correo o app), OTRO o FIRMA_DIGITAL (firmó en pantalla con su NIP). */
	private String aceptacion_medio;
	private String aceptacion_nota;
	/** Firma en pantalla con que el trabajador aceptó o rechazó (medio FIRMA_DIGITAL); null si se registró a mano. */
	private Long aceptacion_firma_id;
}
