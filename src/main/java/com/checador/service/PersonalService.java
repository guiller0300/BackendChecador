package com.checador.service;

import java.util.List;

import com.checador.POJO.Personal;

public interface PersonalService {
	List<Personal> listar();
	Personal guardar(Personal p);
}
