package com.checador;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ChecadorApplication {

	public static void main(String[] args) {
		// Las checadas llegan en hora local del equipo y se guardan tal cual (DATETIME sin zona).
		TimeZone.setDefault(TimeZone.getTimeZone("America/Mexico_City"));
		SpringApplication.run(ChecadorApplication.class, args);
	}
}
