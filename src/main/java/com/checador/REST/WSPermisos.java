package com.checador.REST;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.checador.POJO.AutorizacionExtra;
import com.checador.POJO.Permiso;
import com.checador.service.ExtrasService;
import com.checador.service.PermisosService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Permisos y tiempo extra")
public class WSPermisos {

	@Autowired PermisosService permisosService;
	@Autowired ExtrasService extrasService;

	// ==================== PERMISOS ====================
	@GetMapping("/permisos")
	@Operation(summary = "Permisos entre dos fechas inclusivas, con sus partes por concepto")
	public List<Permiso> permisos(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate desde,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate hasta) {
		return permisosService.listar(desde, hasta);
	}

	@PostMapping("/permisos")
	public ResponseEntity<Permiso> crearPermiso(@RequestBody Permiso p) {
		p.setId(null);
		return new ResponseEntity<>(permisosService.guardar(p), HttpStatus.CREATED);
	}

	@PutMapping("/permisos/{id}")
	public Permiso actualizarPermiso(@PathVariable int id, @RequestBody Permiso p) {
		p.setId(id);
		return permisosService.guardar(p);
	}

	@DeleteMapping("/permisos/{id}")
	public ResponseEntity<Void> eliminarPermiso(@PathVariable int id) {
		permisosService.eliminar(id);
		return ResponseEntity.noContent().build();
	}

	// ==================== TIEMPO EXTRA ====================
	@GetMapping("/extras")
	@Operation(summary = "Autorizaciones de tiempo extra entre dos fechas inclusivas")
	public List<AutorizacionExtra> extras(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate desde,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate hasta) {
		return extrasService.listar(desde, hasta);
	}

	@PostMapping("/extras")
	@Operation(summary = "Autoriza tiempo extra; si ya había autorización ese día para esa persona, la reemplaza")
	public ResponseEntity<AutorizacionExtra> crearExtra(@RequestBody AutorizacionExtra a) {
		a.setId(null);
		return new ResponseEntity<>(extrasService.guardar(a), HttpStatus.CREATED);
	}

	@PutMapping("/extras/{id}")
	public AutorizacionExtra actualizarExtra(@PathVariable int id, @RequestBody AutorizacionExtra a) {
		a.setId(id);
		return extrasService.guardar(a);
	}

	@PutMapping("/extras/{id}/aceptacion")
	@Operation(summary = "Aceptación del trabajador: {aceptacion: ACEPTO|RECHAZO|null, aceptacion_medio: FIRMA|DIGITAL|OTRO, aceptacion_nota}")
	public AutorizacionExtra aceptacionExtra(@PathVariable int id, @RequestBody AutorizacionExtra datos) {
		return extrasService.aceptacion(id, datos);
	}

	@DeleteMapping("/extras/{id}")
	public ResponseEntity<Void> eliminarExtra(@PathVariable int id) {
		extrasService.eliminar(id);
		return ResponseEntity.noContent().build();
	}
}
