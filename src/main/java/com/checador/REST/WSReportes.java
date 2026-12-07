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

import com.checador.POJO.ReporteJornadaRequest;
import com.checador.POJO.ReporteSemanalRequest;
import com.checador.service.GeneradorReportes.Formato;
import com.checador.service.ReportesService;
import com.checador.service.ReportesService.Archivo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador/reportes")
@Tag(name = "Reportes", description = "Reportes de ley en PDF y Excel (JasperReports)")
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
