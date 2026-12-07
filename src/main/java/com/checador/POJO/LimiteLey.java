package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Topes por año de la reforma de 40 horas y de la LFT (art. 66 y 68). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LimiteLey {
	private Integer anio;
	private Integer horas;
	private Integer extraDobleSemana;
	private Integer extraMaxDia;
	private Integer extraMaxDias;
	private Integer extraTripleMaxSemana;
	private Integer jornadaMaxDia;
}
