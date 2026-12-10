package com.checador.POJO;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Acceso de una persona al sistema (sin la contraseña). cambiar: la puso el administrador y falta que ponga una suya. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UsuarioChecador {
	private Integer personal_id;
	private String rol;
	private Boolean cambiar;
	private Integer intentos;
	private LocalDateTime bloqueado_hasta;
	private LocalDateTime ultimo_acceso;
}
