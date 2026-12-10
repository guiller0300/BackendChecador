package com.checador.REST;

import java.util.List;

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

import com.checador.POJO.Asignacion;
import com.checador.POJO.ConceptoPermiso;
import com.checador.POJO.Empresa;
import com.checador.POJO.Festivo;
import com.checador.POJO.Horario;
import com.checador.POJO.NuevaAsignacion;
import com.checador.POJO.Personal;
import com.checador.POJO.ReglasRequest;
import com.checador.POJO.Reloj;
import com.checador.POJO.Turno;
import com.checador.service.ConfiguracionService;
import com.checador.service.PersonalService;

import com.checador.seguridad.Acceso;
import com.checador.seguridad.Rol;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/rh/checador")
@Tag(name = "Configuración", description = "Turnos, horarios, checadores, asignaciones, reglas, conceptos, festivos y personal")
// Guardar configuración: solo administradores (los GET los ve cualquiera con sesión)
@Acceso(Rol.ADMINISTRADOR)
public class WSConfiguracion {

	@Autowired ConfiguracionService service;
	@Autowired PersonalService personalService;

	// ==================== TURNOS ====================
	@PutMapping("/turnos")
	@Operation(summary = "Reemplaza la lista completa de turnos (el orden es el de la rotación)")
	public List<Turno> turnos(@RequestBody List<Turno> turnos) {
		return service.guardarTurnos(turnos);
	}

	// ==================== HORARIOS ====================
	@GetMapping("/horarios")
	public List<Horario> horarios() {
		return service.horarios();
	}

	@PostMapping("/horarios")
	@Operation(summary = "Alta de horario: dias = { 0..6: {entrada, salida, comidaMin} | null }")
	public ResponseEntity<Horario> crearHorario(@RequestBody Horario h) {
		h.setId(null);
		return new ResponseEntity<>(service.guardarHorario(h), HttpStatus.CREATED);
	}

	@PutMapping("/horarios/{id}")
	public Horario actualizarHorario(@PathVariable int id, @RequestBody Horario h) {
		h.setId(id);
		return service.guardarHorario(h);
	}

	// ==================== CHECADORES ====================
	@GetMapping("/relojes")
	public List<Reloj> relojes() {
		return service.relojes();
	}

	@PostMapping("/relojes")
	public ResponseEntity<Reloj> crearReloj(@RequestBody Reloj r) {
		r.setId(null);
		return new ResponseEntity<>(service.guardarReloj(r), HttpStatus.CREATED);
	}

	@PutMapping("/relojes/{id}")
	public Reloj actualizarReloj(@PathVariable int id, @RequestBody Reloj r) {
		r.setId(id);
		return service.guardarReloj(r);
	}

	// ==================== ASIGNACIONES ====================
	@PostMapping("/asignaciones")
	@Operation(summary = "Cambia el horario de una persona desde una fecha; regresa todas las asignaciones")
	public List<Asignacion> asignar(@RequestBody NuevaAsignacion a) {
		return service.asignar(a);
	}

	// ==================== REGLAS ====================
	@PutMapping("/reglas")
	@Operation(summary = "Guarda { reglas, limites_ley }")
	public ReglasRequest reglas(@RequestBody ReglasRequest r) {
		return service.guardarReglas(r);
	}

	// ==================== CONCEPTOS DE PERMISO ====================
	@PutMapping("/conceptos-permiso")
	@Operation(summary = "Reemplaza la lista de conceptos; los que faltan se borran o, si ya se usaron, se desactivan")
	public List<ConceptoPermiso> conceptos(@RequestBody List<ConceptoPermiso> conceptos) {
		return service.guardarConceptos(conceptos);
	}

	// ==================== EMPRESA ====================
	@GetMapping("/empresa")
	@Operation(summary = "Datos del patrón para los reportes")
	public Empresa empresa() {
		return service.empresa();
	}

	@PutMapping("/empresa")
	@Operation(summary = "Guarda razón social, RFC, registro patronal, domicilio, ciudad y representante")
	public Empresa guardarEmpresa(@RequestBody Empresa e) {
		return service.guardarEmpresa(e);
	}

	// ==================== FESTIVOS ====================
	@GetMapping("/festivos")
	public List<Festivo> festivos() {
		return service.festivos();
	}

	@PutMapping("/festivos")
	@Operation(summary = "Reemplaza la lista de días festivos")
	public List<Festivo> guardarFestivos(@RequestBody List<Festivo> festivos) {
		return service.guardarFestivos(festivos);
	}

	// ==================== PERSONAL ====================
	@GetMapping("/personal")
	public List<Personal> personal() {
		return personalService.listar();
	}

	@PostMapping("/personal")
	@Operation(summary = "Alta de persona; numero = ID de usuario en el checador")
	public ResponseEntity<Personal> crearPersonal(@RequestBody Personal p) {
		p.setId(null);
		return new ResponseEntity<>(personalService.guardar(p), HttpStatus.CREATED);
	}

	@PutMapping("/personal/{id}")
	public Personal actualizarPersonal(@PathVariable int id, @RequestBody Personal p) {
		p.setId(id);
		return personalService.guardar(p);
	}
}
