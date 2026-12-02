package com.utp.formulas.service;

import java.util.List;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UsuariosService {
    private final JdbcTemplate jdbc;

    public record Cuenta(long id, String usuario, String rol) {}
    public record Cambio(long id, String cuenta, String realizadoPor, String anterior, String nuevo, OffsetDateTime fecha) {}

    public List<Cuenta> listar() {
        return jdbc.query("SELECT id, username, rol FROM usuarios ORDER BY username",
            (rs, row) -> new Cuenta(rs.getLong("id"), rs.getString("username"), rs.getString("rol")));
    }

    public List<Cambio> historial() {
        return jdbc.query("""
            SELECT id, cuenta, realizado_por, rol_anterior, rol_nuevo, fecha
            FROM historial_roles ORDER BY id DESC LIMIT 100
            """, (rs, row) -> new Cambio(rs.getLong("id"), rs.getString("cuenta"),
                rs.getString("realizado_por"), rs.getString("rol_anterior"),
                rs.getString("rol_nuevo"), rs.getObject("fecha", OffsetDateTime.class)));
    }

    @Transactional
    public Cuenta cambiarRol(long id, String rol, String realizadoPor) {
        List<Cuenta> cuentas = jdbc.query("""
            SELECT id, username, rol FROM usuarios WHERE id = ? AND rol <> 'ADMIN' FOR UPDATE
            """, (rs, row) -> new Cuenta(rs.getLong("id"), rs.getString("username"), rs.getString("rol")),
            id);
        Cuenta cuenta = cuentas.stream().findFirst().orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta operativa no encontrada"));
        if (cuenta.rol().equals(rol)) return cuenta;
        jdbc.update("UPDATE usuarios SET rol = ? WHERE id = ?", rol, id);
        jdbc.update("""
            INSERT INTO historial_roles (cuenta, realizado_por, rol_anterior, rol_nuevo)
            VALUES (?, ?, ?, ?)
            """, cuenta.usuario(), realizadoPor, cuenta.rol(), rol);
        return new Cuenta(id, cuenta.usuario(), rol);
    }
}
