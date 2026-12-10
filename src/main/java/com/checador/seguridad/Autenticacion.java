package com.checador.seguridad;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.checador.util.AccesoDenegadoException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Revisa cada llamada a /rh/checador: sin sesión válida → 401; con sesión pero sin el rol que pide {@link Acceso} → 403.
 * El push del checador (/iclock) y las pantallas (archivos del front) no pasan por aquí.
 * Deja al usuario en el request para la auditoría (UsuarioActual → creado_por / modificado_por).
 */
@Component
public class Autenticacion implements HandlerInterceptor {

	public static final String ATRIBUTO = "checador.usuario";

	private final SesionesUsuario sesiones;

	public Autenticacion(SesionesUsuario sesiones) {
		this.sesiones = sesiones;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// Preflight de CORS, recursos estáticos, 404: no son endpoints
		if (!(handler instanceof HandlerMethod metodo)) return true;
		Acceso enMetodo = AnnotatedElementUtils.findMergedAnnotation(metodo.getMethod(), Acceso.class);
		Acceso enClase = AnnotatedElementUtils.findMergedAnnotation(metodo.getBeanType(), Acceso.class);
		if (enMetodo != null && enMetodo.publico()) return true;

		SesionesUsuario.Usuario u = sesiones.usuario(token(request));
		request.setAttribute(ATRIBUTO, u);

		if (u.cambiar() && (enMetodo == null || !enMetodo.conContrasenaTemporal())) {
			throw new AccesoDenegadoException("Primero cambia la contraseña que te dieron.");
		}
		Rol requerido = requerido(request.getMethod(), enMetodo, enClase);
		if (!u.rol().puede(requerido)) {
			throw new AccesoDenegadoException(switch (requerido) {
				case ADMINISTRADOR -> "Solo un administrador puede hacer esto.";
				default -> "Tu usuario es de consulta: puedes ver, pero no guardar cambios.";
			});
		}
		return true;
	}

	static Rol requerido(String metodoHttp, Acceso enMetodo, Acceso enClase) {
		if (enMetodo != null) return enMetodo.value();
		if ("GET".equalsIgnoreCase(metodoHttp)) return Rol.CONSULTA;
		return enClase != null ? enClase.value() : Rol.ENCARGADO;
	}

	public static String token(HttpServletRequest request) {
		String h = request.getHeader("Authorization");
		if (h == null || !h.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
		return h.substring(7).trim();
	}
}
