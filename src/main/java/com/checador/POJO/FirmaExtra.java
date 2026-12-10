package com.checador.POJO;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Aceptación o rechazo del tiempo extra que el trabajador firmó en pantalla (tabla checador_firmas_extra, solo se
 * inserta). documento es el JSON exacto que se hasheó; hash = SHA-256 de documento. La imagen y los trazos no viajan
 * en el JSON: la imagen se pide aparte (GET /firmas-extra/{id}/imagen).
 */
@Data
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FirmaExtra {
	private Long id;
	private Integer autorizacion_id;
	private Integer personal_id;
	/** ACEPTO o RECHAZO */
	private String decision;
	private Integer minutos;
	private String documento;
	private String hash;
	private String hash_anterior;
	private String equipo;
	private LocalDateTime creado;
}
