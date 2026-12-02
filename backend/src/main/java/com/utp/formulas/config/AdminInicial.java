package com.utp.formulas.config;

import com.utp.formulas.model.Usuario;
import com.utp.formulas.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;

@Component
@RequiredArgsConstructor
public class AdminInicial implements CommandLineRunner {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder contrasenas;

    @Value("${ADMIN_INICIAL_USUARIO:}")
    private String nombre;

    @Value("${ADMIN_INICIAL_CLAVE:}")
    private String clave;

    @Override
    public void run(String... args) {
        if (nombre.isEmpty() && clave.isEmpty()) return;
        int bytes = clave.getBytes(StandardCharsets.UTF_8).length;
        if (!nombre.matches("[a-z0-9_]{4,40}") || bytes < 12 || bytes > 72 || clave.isBlank()) {
            throw new IllegalArgumentException("El administrador inicial requiere un usuario válido y una clave de 12 a 72 bytes");
        }
        var cuenta = usuarios.findByUsername(nombre);
        if (cuenta.isPresent()) {
            if (!"ADMIN".equals(cuenta.get().getRol())) {
                throw new IllegalStateException("El usuario inicial ya existe con un rol operativo");
            }
            return;
        }
        Usuario admin = new Usuario();
        admin.setUsername(nombre);
        admin.setRol("ADMIN");
        admin.setPassword(contrasenas.encode(clave));
        usuarios.save(admin);
    }
}
