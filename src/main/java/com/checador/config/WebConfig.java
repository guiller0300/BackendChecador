package com.checador.config;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import com.checador.seguridad.Autenticacion;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fasterxml.jackson.datatype.jsr310.ser.LocalTimeSerializer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	/** Orígenes permitidos (coma). "*" = cualquiera, como el ERP. */
	@Value("${checador.cors.origenes:*}")
	private String[] origenes;

	@Autowired
	private Autenticacion autenticacion;

	/** Login: toda la API pide sesión y rol (ver seguridad/Acceso). El push del checador (/iclock) queda fuera. */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(autenticacion).addPathPatterns("/rh/checador/**");
	}

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/rh/checador/**")
				.allowedOriginPatterns(origenes)
				.allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
	}

	/**
	 * El front maneja las horas como "HH:MM" (entrada, salida, hora de permiso). Al leer se acepta
	 * "HH:MM" o "HH:MM:SS"; al escribir siempre "HH:MM". Las fechas salen como "YYYY-MM-DD".
	 */
	@Bean
	public Jackson2ObjectMapperBuilderCustomizer formatoHoras() {
		return builder -> builder.serializerByType(LocalTime.class, new LocalTimeSerializer(DateTimeFormatter.ofPattern("HH:mm")));
	}
}
