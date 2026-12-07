package com.checador.POJO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cambio de turno de un día: INTERCAMBIO, COBERTURA, DEVOLUCION o MOVER_DESCANSO.
 * personal_id deja el turno (o mueve su descanso) y cubre_id lo trabaja. No se borra: se cancela.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CambioTurno {
	private Integer id;
	private LocalDate fecha;
	private String tipo;
	private Integer personal_id;
	private Integer cubre_id;
	private LocalTime entrada;
	private LocalTime salida;
	private Integer comida_min;
	private LocalDate fecha_descanso;
	private Integer devuelve_id;
	private Boolean goce;
	private String motivo;
	private String solicito;
	private String autorizo;
	private Boolean cancelado;
	private String cancelado_motivo;
	private LocalDateTime creado;
}
