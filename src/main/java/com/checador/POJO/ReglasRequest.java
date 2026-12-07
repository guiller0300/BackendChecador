package com.checador.POJO;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo de PUT /reglas: { reglas: {...}, limites_ley: [...] }. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReglasRequest {
	private Map<String, Object> reglas = new LinkedHashMap<>();
	@JsonProperty("limites_ley")
	private List<LimiteLey> limitesLey;
}
