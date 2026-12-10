package com.checador.service;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Saldo de vacaciones por antigüedad (arts. 76, 79, 80 y 81 LFT). Cálculo puro, sin base de datos.
 * <ul>
 * <li>Días por año de servicio cumplido (art. 76, reforma de 2023): 12 el primero y 2 más por año hasta 20 el quinto;
 * del sexto en adelante, 2 más por cada 5 años (22 del 6 al 10, 24 del 11 al 15...).</li>
 * <li>Se disfrutan dentro de los 6 meses siguientes al cumplimiento del año (art. 81).</li>
 * <li>Los días tomados (permisos de día completo con concepto Vacaciones) se aplican al año más antiguo con saldo; lo
 * que sobra va a cuenta del año en curso (anticipadas). Los de después de la fecha son programados.</li>
 * <li>Solo se llevan los años que cumplió desde {@code corte}: por omisión 18 meses antes de la fecha (6 meses para
 * disfrutar y 1 año de prescripción, art. 516) o, si es posterior, desde que la empresa registra las vacaciones en el
 * sistema (regla vacacionesDesde). Los anteriores se toman como saldados.</li>
 * </ul>
 */
public final class Vacaciones {
	private Vacaciones() {}

	/** Meses hacia atrás que se revisan por omisión: 6 para disfrutarlas + 12 de prescripción (art. 516). */
	public static final int MESES_REVISION = 18;

	/** Días de vacaciones por el año de servicio {@code anio} (1 = primer año cumplido), art. 76. */
	public static int diasPorAnio(int anio) {
		if (anio < 1) return 0;
		if (anio <= 5) return 10 + 2 * anio;
		return 22 + 2 * ((anio - 6) / 5);
	}

	/** Un año de servicio: del {@code inicio} al día antes del {@code aniversario}. */
	public record Anio(int numero, LocalDate inicio, LocalDate aniversario, int dias, List<LocalDate> fechas, LocalDate limite,
			LocalDate hoy) {
		public int disfrutados() { return fechas.size(); }
		public int pendientes() { return Math.max(0, dias - fechas.size()); }
		/** Quedan días y ya pasaron los 6 meses del art. 81. */
		public boolean vencido() { return pendientes() > 0 && hoy.isAfter(limite); }
	}

	public record Saldo(LocalDate ingreso, LocalDate fecha, Period antiguedad, List<Anio> anios, List<LocalDate> anticipadas,
			List<LocalDate> programadas, LocalDate proximoAniversario, int diasProximo) {
		public int aniosCumplidos() { return antiguedad.getYears(); }
		public int pendientes() { return anios.stream().mapToInt(Anio::pendientes).sum(); }
		public int vencidos() { return anios.stream().filter(Anio::vencido).mapToInt(Anio::pendientes).sum(); }
		/** El último año cumplido que se lleva, o null si todavía no cumple uno (o si es anterior al corte). */
		public Anio ultimo() { return anios.isEmpty() ? null : anios.get(anios.size() - 1); }
	}

	/**
	 * @param ingreso fecha de ingreso (obligatoria)
	 * @param fecha día al que se calcula el saldo
	 * @param desdeRegistro desde cuándo la empresa registra las vacaciones en el sistema (null = solo el corte de 18 meses)
	 * @param diasVacaciones fechas con permiso de día completo de vacaciones (pueden venir repetidas o desordenadas)
	 */
	public static Saldo calcular(LocalDate ingreso, LocalDate fecha, LocalDate desdeRegistro, List<LocalDate> diasVacaciones) {
		Period antiguedad = ingreso.isAfter(fecha) ? Period.ZERO : Period.between(ingreso, fecha);
		int cumplidos = antiguedad.getYears();
		LocalDate corte = fecha.minusMonths(MESES_REVISION);
		if (desdeRegistro != null && desdeRegistro.isAfter(corte)) corte = desdeRegistro;

		List<Anio> anios = new ArrayList<>();
		for (int i = 1; i <= cumplidos; i++) {
			LocalDate aniversario = ingreso.plusYears(i);
			if (aniversario.isBefore(corte)) continue;
			anios.add(new Anio(i, ingreso.plusYears(i - 1), aniversario, diasPorAnio(i), new ArrayList<>(), aniversario.plusMonths(6).minusDays(1), fecha));
		}
		// Desde cuándo cuentan los días tomados: lo de antes pertenece a años saldados.
		LocalDate desdeConteo = !anios.isEmpty() ? anios.get(0).aniversario()
				: cumplidos == 0 ? ingreso
				: fecha.plusDays(1); // el último año cumplido quedó antes del corte: lo tomado es de ese año

		List<LocalDate> anticipadas = new ArrayList<>();
		List<LocalDate> programadas = new ArrayList<>();
		for (LocalDate d : new TreeSet<>(diasVacaciones)) {
			if (d.isAfter(fecha)) {
				if (!d.isBefore(ingreso)) programadas.add(d);
				continue;
			}
			if (d.isBefore(desdeConteo) || d.isBefore(ingreso)) continue;
			Anio destino = anios.stream().filter(a -> a.pendientes() > 0).findFirst().orElse(null);
			if (destino != null) destino.fechas().add(d);
			else anticipadas.add(d);
		}
		LocalDate proximo = ingreso.plusYears(cumplidos + 1L);
		return new Saldo(ingreso, fecha, antiguedad, anios, anticipadas, programadas, proximo, diasPorAnio(cumplidos + 1));
	}
}
