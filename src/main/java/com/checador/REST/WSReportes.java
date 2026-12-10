package com.checador.REST;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.ReporteDescansosRequest;
import com.checador.POJO.ReporteFaltasRequest;
import com.checador.POJO.ReporteNominaRequest;
import com.checador.POJO.SaldoVacaciones;
import com.checador.POJO.ReporteJornadaRequest;
import com.checador.POJO.ReporteSemanalRequest;
import com.checador.service.GeneradorReportes.Formato;
import com.checador.service.ReportesService;
import com.checador.service.ReportesService.Archivo;

import com.checador.seguridad.Acceso;
import com.checador.seguridad.Rol;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador/reportes")
@Tag(name = "Reportes", description = "Reportes de ley en PDF y Excel (JasperReports)")
// Los reportes son POST con filtros, pero solo leen: los saca cualquiera con sesión
@Acceso(Rol.CONSULTA)
public class WSReportes {

	@Autowired ReportesService service;

	@PostMapping("/registro-jornada")
	@Operation(summary = "Registro electrónico de la jornada (art. 132 fr. XXXIV LFT) por persona y día; formato pdf o xlsx")
	public ResponseEntity<byte[]> registroJornada(@RequestParam(defaultValue = "pdf") String formato, @RequestBody ReporteJornadaRequest r) {
		return archivo(service.registroJornada(r, Formato.de(formato)));
	}

	@PostMapping("/jornada-semanal")
	@Operation(summary = "Jornada semanal y tiempo extra (arts. 59, 61, 66-68 LFT) por persona y semana; formato pdf o xlsx")
	public ResponseEntity<byte[]> jornadaSemanal(@RequestParam(defaultValue = "pdf") String formato, @RequestBody ReporteSemanalRequest r) {
		return archivo(service.jornadaSemanal(r, Formato.de(formato)));
	}

	@PostMapping("/descansos-festivos")
	@Operation(summary = "Descansos, domingos y festivos trabajados (arts. 69, 71, 73-75 LFT) por persona; formato pdf o xlsx")
	public ResponseEntity<byte[]> descansosFestivos(@RequestParam(defaultValue = "pdf") String formato, @RequestBody ReporteDescansosRequest r) {
		return archivo(service.descansosFestivos(r, Formato.de(formato)));
	}

	@PostMapping("/faltas-permisos")
	@Operation(summary = "Faltas, permisos e incapacidades (art. 784 fr. III, 42 y 47 fr. X LFT) por persona; formato pdf o xlsx")
	public ResponseEntity<byte[]> faltasPermisos(@RequestParam(defaultValue = "pdf") String formato, @RequestBody ReporteFaltasRequest r) {
		return archivo(service.faltasPermisos(r, Formato.de(formato)));
	}

	@PostMapping("/incidencias-nomina")
	@Operation(summary = "Incidencias para nómina (respaldo del art. 804 fr. II y IV LFT): totales del periodo por persona; solo xlsx")
	public ResponseEntity<byte[]> incidenciasNomina(@RequestParam(defaultValue = "xlsx") String formato, @RequestBody ReporteNominaRequest r) {
		return archivo(service.incidenciasNomina(r, Formato.de(formato)));
	}

	@GetMapping("/vacaciones")
	@Operation(summary = "Saldo de vacaciones por antigüedad (arts. 76 y 81 LFT) a una fecha (hoy si no se indica)")
	public List<SaldoVacaciones> saldosVacaciones(@RequestParam("personal_ids") List<Integer> personalIds,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fecha) {
		return service.saldosVacaciones(personalIds, fecha);
	}

	@GetMapping("/constancia-vacaciones")
	@Operation(summary = "Constancia anual de antigüedad y vacaciones (art. 81 LFT), una hoja por persona para firma (PDF)")
	public ResponseEntity<byte[]> constanciaVacaciones(@RequestParam("personal_ids") List<Integer> personalIds,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fecha) {
		return archivo(service.constanciaVacaciones(personalIds, fecha));
	}

	@GetMapping("/acuerdo-registro")
	@Operation(summary = "Acuerdo del registro electrónico de la jornada para firma, una hoja por persona (PDF)")
	public ResponseEntity<byte[]> acuerdoRegistro(@RequestParam("personal_ids") List<Integer> personalIds,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fecha) {
		return archivo(service.acuerdoRegistro(personalIds, fecha));
	}

	private static ResponseEntity<byte[]> archivo(Archivo a) {
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(a.tipo()))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(a.nombre()).build().toString())
				.body(a.contenido());
	}
}
