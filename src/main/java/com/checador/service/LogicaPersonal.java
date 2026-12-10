package com.checador.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.checador.DAO.PersonalDAO;
import com.checador.POJO.Personal;
import com.checador.util.NoEncontradoException;
import com.checador.util.Validar;

@Service
public class LogicaPersonal implements PersonalService {

	@Autowired PersonalDAO personalDAO;
	@Autowired LogicaUsuarios usuarios;

	@Override
	public List<Personal> listar() {
		return personalDAO.listar();
	}

	@Override
	@Transactional
	public Personal guardar(Personal p) {
		Validar.texto(p.getNumero(), 10, "el número de empleado (ID de usuario en el checador)");
		Validar.texto(p.getNombre(), 120, "el nombre");
		p.setNumero(p.getNumero().trim());
		p.setDepartamento(Validar.limpio(p.getDepartamento()));
		p.setPuesto(Validar.limpio(p.getPuesto()));
		Validar.que(p.getPuesto() == null || p.getPuesto().length() <= 40, "El puesto puede tener máximo 40 caracteres.");
		Validar.que(p.getSalario_diario() == null || p.getSalario_diario().signum() >= 0, "El salario diario no puede ser negativo.");
		Integer dueno = personalDAO.idsPorNumero().get(p.getNumero());
		Validar.que(dueno == null || dueno.equals(p.getId()),
				"Ya existe otra persona con el número " + p.getNumero() + " (es su ID en el checador).");
		if (p.getId() == null) {
			p.setId(personalDAO.crear(p));
		} else {
			Personal antes = personalDAO.buscar(p.getId()).orElseThrow(() -> new NoEncontradoException("La persona " + p.getId() + " no existe."));
			if (Boolean.FALSE.equals(p.getActivo()) && !Boolean.FALSE.equals(antes.getActivo())) usuarios.antesDeBaja(p.getId());
			personalDAO.actualizar(p);
		}
		return personalDAO.buscar(p.getId()).orElseThrow();
	}
}
