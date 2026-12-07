package com.checador.REST;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.CambioTurno;
import com.checador.service.CambiosTurnoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Cambios de turno", description = "Intercambios, coberturas, devoluciones y descansos movidos. No se borran: se cancelan.")
public class WSCambiosTurno {

	@Autowired CambiosTurnoService cambiosService;

	@GetMapping("/cambios-turno")
	@Operation(summary = "La bitácora completa, cancelados incluidos")
	public List<CambioTurno> listar() {
		return cambiosService.listar();
	}

	@PostMapping("/cambios-turno")
	@Operation(summary = "Registra un cambio de un día")
	public ResponseEntity<CambioTurno> registrar(@RequestBody CambioTurno c) {
		c.setId(null);
		c.setCancelado(null);
		c.setCancelado_motivo(null);
		return new ResponseEntity<>(cambiosService.registrar(c), HttpStatus.CREATED);
	}

	@PutMapping("/cambios-turno/{id}/cancelar")
	@Operation(summary = "Cancela un cambio con su motivo; se queda en la bitácora. Body: { motivo }")
	public CambioTurno cancelar(@PathVariable int id, @RequestBody Map<String, String> body) {
		return cambiosService.cancelar(id, body == null ? null : body.get("motivo"));
	}
}
