package cl.duoc.ensamblame.controller;

import cl.duoc.ensamblame.dto.response.ComunaResponse;
import cl.duoc.ensamblame.service.ComunaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Las comunas que se pueden elegir al registrarse, editar el perfil o comprar. Solo se consultan. */
@Tag(name = "Comunas", description = "Comunas de despacho. La lectura es publica: el registro la necesita antes de iniciar sesion.")
@RestController
@RequestMapping("/api/v1/comunas")
public class ComunaController {

    private final ComunaService comunaService;

    public ComunaController(ComunaService comunaService) {
        this.comunaService = comunaService;
    }

    @Operation(summary = "Lista las comunas",
            description = "Publica. Ordenadas por nombre. El `codigo` es el que se envia en `comuna` al registrarse, editar un usuario o comprar.")
    @ApiResponse(responseCode = "200", description = "Lista de comunas")
    @GetMapping
    public ResponseEntity<List<ComunaResponse>> listar() {
        return ResponseEntity.ok(comunaService.listar());
    }
}
