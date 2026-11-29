package cl.duoc.ensamblame.service;

import cl.duoc.ensamblame.dto.response.ComunaResponse;
import cl.duoc.ensamblame.exception.RecursoNoEncontradoException;
import cl.duoc.ensamblame.model.Comuna;
import cl.duoc.ensamblame.repository.ComunaRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ComunaService {

    private final ComunaRepository comunaRepository;

    public ComunaService(ComunaRepository comunaRepository) {
        this.comunaRepository = comunaRepository;
    }

    /** Todas las comunas, ordenadas por nombre. */
    public List<ComunaResponse> listar() {
        return comunaRepository.findAllByOrderByNombreAsc().stream()
                .map(comuna -> new ComunaResponse(comuna.getCodigo(), comuna.getNombre()))
                .toList();
    }

    /** La comuna de un usuario o de una boleta: si el codigo no existe, 404 como con una categoria inexistente. */
    public Comuna buscar(String codigo) {
        return comunaRepository.findById(codigo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la comuna " + codigo + "."));
    }
}
