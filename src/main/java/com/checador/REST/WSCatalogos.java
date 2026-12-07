package com.checador.REST;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.Checada;
import com.checador.service.CatalogosService;
import com.checador.service.ChecadasService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Catálogos y checadas", description = "Lo que el front carga al abrir y al cambiar de fecha")
public class WSCatalogos {

	@Autowired CatalogosService catalogosService;
	@Autowired ChecadasService checadasService;

	@GetMapping("/catalogos")
	@Operation(summary = "Relojes, turnos, horarios, personal, asignaciones, festivos, reglas, límites de ley, conceptos de permiso y cambios de turno")
	public Map<String, Object> catalogos() {
		return catalogosService.catalogos();
	}

	@GetMapping("/checadas")
	@Operation(summary = "Checadas entre dos fechas inclusivas: [{ personal_id, fecha, hora, ip, estado, verificacion }]")
	public List<Checada> checadas(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate desde,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate hasta) {
		return checadasService.checadas(desde, hasta);
	}
}
