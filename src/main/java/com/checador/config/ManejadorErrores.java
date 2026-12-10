package com.checador.config;

import java.util.Map;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.checador.util.AccesoDenegadoException;
import com.checador.util.NoEncontradoException;
import com.checador.util.SesionInvalidaException;

/**
 * Errores en el formato que muestra el front: { "message": "..." } (ver conAviso en ChecadorStore).
 */
@RestControllerAdvice
public class ManejadorErrores {

	private static final Log bitacora = LogFactory.getLog(ManejadorErrores.class);

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<Map<String, String>> datosInvalidos(IllegalArgumentException e) {
		return respuesta(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
	public ResponseEntity<Map<String, String>> formatoInvalido(Exception e) {
		bitacora.warn(e.getMessage());
		return respuesta(HttpStatus.BAD_REQUEST, "El formato de los datos no es válido (fechas YYYY-MM-DD, horas HH:MM).");
	}

	@ExceptionHandler({ NoEncontradoException.class, EmptyResultDataAccessException.class })
	public ResponseEntity<Map<String, String>> noEncontrado(Exception e) {
		return respuesta(HttpStatus.NOT_FOUND, e instanceof NoEncontradoException ? e.getMessage() : "No se encontró el registro.");
	}

	@ExceptionHandler(SesionInvalidaException.class)
	public ResponseEntity<Map<String, String>> sesionInvalida(SesionInvalidaException e) {
		return respuesta(HttpStatus.UNAUTHORIZED, e.getMessage());
	}

	@ExceptionHandler(AccesoDenegadoException.class)
	public ResponseEntity<Map<String, String>> accesoDenegado(AccesoDenegadoException e) {
		return respuesta(HttpStatus.FORBIDDEN, e.getMessage());
	}

	@ExceptionHandler(DuplicateKeyException.class)
	public ResponseEntity<Map<String, String>> duplicado(DuplicateKeyException e) {
		bitacora.warn(e.getMostSpecificCause().getMessage());
		return respuesta(HttpStatus.CONFLICT, "Ya existe un registro con esos datos (clave, número o serie repetidos).");
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<Map<String, String>> integridad(DataIntegrityViolationException e) {
		bitacora.warn(e.getMostSpecificCause().getMessage());
		return respuesta(HttpStatus.CONFLICT, "No se pudo guardar: faltan datos o hacen referencia a algo que no existe.");
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Map<String, String>> general(Exception e) {
		// Errores propios de Spring MVC (ruta inexistente 404, método no permitido 405, etc.) conservan su código.
		if (e instanceof ErrorResponse er) {
			HttpStatus status = HttpStatus.resolve(er.getStatusCode().value());
			return respuesta(status == null ? HttpStatus.BAD_REQUEST : status, e.getMessage());
		}
		bitacora.error("Error no controlado", e);
		return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error en el servidor. Intenta de nuevo.");
	}

	private static ResponseEntity<Map<String, String>> respuesta(HttpStatus status, String mensaje) {
		return ResponseEntity.status(status).body(Map.of("message", mensaje == null ? status.getReasonPhrase() : mensaje));
	}
}
