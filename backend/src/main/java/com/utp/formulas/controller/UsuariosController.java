package com.utp.formulas.controller;

import com.utp.formulas.service.UsuariosService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

    public record NuevaCuenta(
        @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{4,40}") String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Pattern(regexp = "QUIMICO|ATENCION|USUARIO") String rol
    ) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuariosService.Cuenta crear(@Valid @RequestBody NuevaCuenta datos) {
        return usuarios.crear(datos.username(), datos.password(), datos.rol());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void darDeBaja(@PathVariable @Positive long id) {
        usuarios.darDeBaja(id);
    }

    @GetMapping
    public List<UsuariosService.Cuenta> listar() {
        return usuarios.listar();
    }

    @PatchMapping("/{id}/rol")
    public UsuariosService.Cuenta cambiarRol(@PathVariable @Positive long id, @Valid @RequestBody CambioRol cambio, Principal principal) {
        return usuarios.cambiarRol(id, cambio.rol(), principal.getName());
    }

    @GetMapping("/historial")
    public List<UsuariosService.Cambio> historial() {
        return usuarios.historial();
    }
}
