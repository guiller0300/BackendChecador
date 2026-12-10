package com.checador;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.checador.service.Vacaciones;
import com.checador.service.Vacaciones.Saldo;

/** Saldo de vacaciones (arts. 76 y 81 LFT), sin Spring. */
class VacacionesTest {
	private static LocalDate d(String s) { return LocalDate.parse(s); }

	@Test
	void diasPorAnioSegunArticulo76() {
		assertThat(List.of(1, 2, 3, 4, 5, 6, 10, 11, 15, 16, 21, 26, 31).stream().map(Vacaciones::diasPorAnio).toList())
				.containsExactly(12, 14, 16, 18, 20, 22, 22, 24, 24, 26, 28, 30, 32);
		assertThat(Vacaciones.diasPorAnio(0)).isZero();
	}

	@Test
	void aplicaLosDiasAlAnioMasAntiguoYMarcaElVencido() {
		// Ingresó el 01/03/2024: cumplió 1 año el 01/03/2025 (12 días) y 2 el 01/03/2026 (14 días)
		List<LocalDate> tomados = List.of(d("2025-04-07"), d("2025-04-08"), d("2025-04-09"), d("2025-04-09"), // repetido: cuenta una vez
				d("2026-03-16"), d("2026-03-17"), d("2026-12-21"), d("2026-12-22"));
		Saldo s = Vacaciones.calcular(d("2024-03-01"), d("2026-04-30"), null, tomados);
		assertThat(s.aniosCumplidos()).isEqualTo(2);
		assertThat(s.antiguedad().getMonths()).isEqualTo(1);
		assertThat(s.anios()).extracting(Vacaciones.Anio::numero).containsExactly(1, 2);
		assertThat(s.anios().get(0).disfrutados()).isEqualTo(5); // 3 de abril de 2025 + 2 de marzo de 2026 (año más antiguo primero)
		assertThat(s.anios().get(0).pendientes()).isEqualTo(7);
		assertThat(s.anios().get(0).limite()).isEqualTo(d("2025-08-31"));
		assertThat(s.anios().get(0).vencido()).isTrue();
		assertThat(s.anios().get(1).dias()).isEqualTo(14);
		assertThat(s.anios().get(1).pendientes()).isEqualTo(14);
		assertThat(s.anios().get(1).limite()).isEqualTo(d("2026-08-31"));
		assertThat(s.anios().get(1).vencido()).isFalse();
		assertThat(s.pendientes()).isEqualTo(21);
		assertThat(s.vencidos()).isEqualTo(7);
		assertThat(s.programadas()).containsExactly(d("2026-12-21"), d("2026-12-22"));
		assertThat(s.proximoAniversario()).isEqualTo(d("2027-03-01"));
		assertThat(s.diasProximo()).isEqualTo(16);

		// Al 07/12/2026 el primer año ya pasó los 18 meses (6 para disfrutar + 1 año de prescripción): sale del saldo
		Saldo despues = Vacaciones.calcular(d("2024-03-01"), d("2026-12-07"), null, tomados);
		assertThat(despues.anios()).extracting(Vacaciones.Anio::numero).containsExactly(2);
		assertThat(despues.anios().get(0).disfrutados()).isEqualTo(2);
		assertThat(despues.anios().get(0).vencido()).isTrue();
	}

	@Test
	void respetaDesdeCuandoSeRegistranYLasAnticipadas() {
		// Registran vacaciones en el sistema desde el 01/01/2026: el año que cumplió el 01/03/2025 se da por saldado
		Saldo s = Vacaciones.calcular(d("2024-03-01"), d("2026-12-07"), d("2026-01-01"),
				List.of(d("2025-12-29"), d("2026-04-01"), d("2026-04-02")));
		assertThat(s.anios()).extracting(Vacaciones.Anio::numero).containsExactly(2);
		assertThat(s.anios().get(0).disfrutados()).isEqualTo(2); // lo de 2025 era del año saldado
		assertThat(s.anios().get(0).pendientes()).isEqualTo(12);

		// Menos de un año: lo que tome va a cuenta del primer año
		Saldo nuevo = Vacaciones.calcular(d("2026-05-04"), d("2026-12-07"), null, List.of(d("2026-11-02"), d("2026-04-30")));
		assertThat(nuevo.anios()).isEmpty();
		assertThat(nuevo.anticipadas()).containsExactly(d("2026-11-02")); // la de antes del ingreso no cuenta
		assertThat(nuevo.proximoAniversario()).isEqualTo(d("2027-05-04"));
		assertThat(nuevo.diasProximo()).isEqualTo(12);
		assertThat(nuevo.pendientes()).isZero();
	}

	@Test
	void conMuchaAntiguedadSoloRevisaLosUltimos18Meses() {
		// Ingresó el 15/01/2010: 16 años cumplidos el 15/01/2026 (26 días); el 15/01/2025 queda antes del corte
		Saldo s = Vacaciones.calcular(d("2010-01-15"), d("2026-12-07"), null, List.of(d("2025-03-03"), d("2026-02-02")));
		assertThat(s.anios()).extracting(Vacaciones.Anio::numero).containsExactly(16);
		assertThat(s.anios().get(0).dias()).isEqualTo(26);
		assertThat(s.anios().get(0).disfrutados()).isEqualTo(1);
		assertThat(s.anios().get(0).vencido()).isTrue(); // límite 14/07/2026
	}
}
