package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Checada como la consume el motor del front: fecha 'YYYY-MM-DD', hora 'HH:MM'. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Checada {
	private Integer personal_id;
	private String fecha;
	private String hora;
	private String ip;
	private Integer reloj_id;
	private Integer estado;
	private String verificacion;
}
