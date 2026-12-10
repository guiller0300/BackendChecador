package com.checador.POJO;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Si la persona tiene NIP para firmar en pantalla, sin el NIP. cambiar: lo puso RH y falta que ponga uno suyo. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EstadoNip {
	private Integer personal_id;
	private Boolean cambiar;
	private Integer intentos;
	private LocalDateTime bloqueado_hasta;
	private LocalDateTime actualizado;
}
