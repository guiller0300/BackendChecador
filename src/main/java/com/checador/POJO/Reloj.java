package com.checador.POJO;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Checador físico (ZKTeco SenseFace). Tabla checador_relojes. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reloj {
	private Integer id;
	private String nombre;
	private String ubicacion;
	private String modelo;
	private String serie; // SN del equipo: con él se identifica en el push ADMS
	private String ip;
	private Integer puerto;
	private String protocolo; // ADMS | TCP
	private String uso; // ACCESO | COMEDOR | AMBOS
	private Boolean activo;
	private LocalDateTime ultimaConexion; // último contacto ADMS (solo lectura)
}
