package com.utp.formulas.controller;

import com.utp.formulas.service.UsuariosService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UsuariosController {
    private final UsuariosService usuarios;

    public record CambioRol(
        @NotBlank @Pattern(regexp = "QUIMICO|ATENCION|USUARIO", message = "Selecciona un rol operativo válido")
        String rol
    ) {}

    @GetMapping
    public List<UsuariosService.Cuenta> listar() {
        return usuarios.listar();
    }

    @PatchMapping("/{id}/rol")
    public UsuariosService.Cuenta cambiarRol(@PathVariable long id, @Valid @RequestBody CambioRol cambio, Principal principal) {
        return usuarios.cambiarRol(id, cambio.rol(), principal.getName());
    }

    @GetMapping("/historial")
    public List<UsuariosService.Cambio> historial() {
        return usuarios.historial();
    }
}
