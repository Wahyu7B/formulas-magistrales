package com.utp.formulas;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static com.utp.formulas.dto.ApiDtos.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.utp.formulas.model.Usuario;
import com.utp.formulas.repository.*;
import com.utp.formulas.service.*;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Avance2IntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate sql;
    @Autowired UsuarioRepository usuarios;
    @Autowired PacienteRepository pacientesRepository;
    @Autowired FormulaRepository formulasRepository;
    @Autowired PacienteService pacientes;
    @Autowired FormulaService formulas;
    @Autowired PasswordEncoder passwords;
    @BeforeEach
    void preparar() {
        assertThat(sql.queryForObject("select current_database()", String.class)).isEqualTo("formulas_avance3_test");
        sql.update("delete from movimientos_stock");
        sql.update("delete from insumos");
        sql.update("delete from recetas");
        sql.update("delete from citas");
        sql.update("delete from historial_roles");
        sql.update("delete from ingredientes");
        sql.update("delete from formulas");
        sql.update("delete from pacientes");
        sql.update("delete from usuarios");
        usuario("admin", "ADMIN");
        usuario("usuario", "USUARIO");
        usuario("quimico", "QUIMICO");
        usuario("atencion", "ATENCION");
    }
    private void usuario(String username, String rol) {
        Usuario u = new Usuario();
        u.setUsername(username);
        u.setRol(rol);
        u.setPassword(passwords.encode("Clave2026!"));
        usuarios.save(u);
    }
    private String token(String username) throws Exception {
        String contenido = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new LoginRequest(username, "Clave2026!"))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(contenido).get("token").asText();
    }
    private PacienteRequest pacienteRequest(String dni) {
        return new PacienteRequest(dni, "Persona Demo", "Prueba", "900000001", "Dirección ficticia");
    }
    @Test
    void adminCreaYDesactivaCuentasOperativas() throws Exception {
        String admin = "Bearer " + token("admin");
        String atencion = "Bearer " + token("atencion");
        var alta = post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"Nuevo_Quimico\",\"password\":\"Clave2026!\",\"rol\":\"QUIMICO\"}");
        mvc.perform(alta.header("Authorization", atencion)).andExpect(status().isForbidden());
        var respuesta = mvc.perform(post("/api/usuarios").header("Authorization", admin)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"Nuevo_Quimico\",\"password\":\"Clave2026!\",\"rol\":\"QUIMICO\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.usuario").value("nuevo_quimico"))
            .andExpect(jsonPath("$.rol").value("QUIMICO")).andExpect(jsonPath("$.password").doesNotExist())
            .andReturn().getResponse();
        long id = json.readTree(respuesta.getContentAsString()).get("id").asLong();
        String creado = "Bearer " + token("nuevo_quimico");
        mvc.perform(get("/api/formulas").header("Authorization", creado)).andExpect(status().isOk());
        mvc.perform(delete("/api/usuarios/{id}", id).header("Authorization", atencion))
            .andExpect(status().isForbidden());
        long adminId = usuarios.findByUsername("admin").orElseThrow().getId();
        mvc.perform(delete("/api/usuarios/{id}", adminId).header("Authorization", admin))
            .andExpect(status().isNotFound());
        mvc.perform(delete("/api/usuarios/{id}", id).header("Authorization", admin))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/formulas").header("Authorization", creado)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new LoginRequest("nuevo_quimico", "Clave2026!"))))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").header("Authorization", admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
        mvc.perform(post("/api/usuarios").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"nuevo_quimico\",\"password\":\"Clave2026!\",\"rol\":\"QUIMICO\"}"))
            .andExpect(status().isConflict());
        mvc.perform(post("/api/usuarios").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"otro_admin\",\"password\":\"Clave2026!\",\"rol\":\"ADMIN\"}"))
            .andExpect(status().isBadRequest());
    }
    @Test
    void rechazaIdentificadoresFiltrosYClavesFueraDeLimite() throws Exception {
        String admin = "Bearer " + token("admin");
        mvc.perform(get("/api/pacientes/0").header("Authorization", admin))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje").exists());
        mvc.perform(get("/api/formulas").param("pacienteId", "-1").header("Authorization", admin))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/formulas").param("nombre", "a".repeat(121)).header("Authorization", admin))
            .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/recetas/0").header("Authorization", admin))
            .andExpect(status().isBadRequest());
        String claveExtensa = "\u00e9".repeat(37);
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new RegistroRequest("cuenta_prueba", claveExtensa))))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new LoginRequest("admin", claveExtensa))))
            .andExpect(status().isBadRequest());
    }
    @Test
    void soloAdminAsignaRolesOperativosYElPermisoCambiaConElMismoToken() throws Exception {
        String admin = "Bearer " + token("admin");
        String usuario = "Bearer " + token("usuario");
        Long id = usuarios.findByUsername("usuario").orElseThrow().getId();
        mvc.perform(get("/api/usuarios").header("Authorization", usuario)).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios").header("Authorization", admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].password").doesNotExist());
        mvc.perform(patch("/api/usuarios/{id}/rol", id).header("Authorization", admin)
            .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"ADMIN\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/usuarios/{id}/rol", id).header("Authorization", admin)
            .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"ATENCION\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("ATENCION"));
        mvc.perform(get("/api/pacientes").header("Authorization", usuario)).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios/historial").header("Authorization", admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].realizadoPor").value("admin"))
            .andExpect(jsonPath("$[0].anterior").value("USUARIO"))
            .andExpect(jsonPath("$[0].nuevo").value("ATENCION"));
        mvc.perform(get("/api/usuarios/historial").header("Authorization", usuario)).andExpect(status().isForbidden());
    }

    @Test
    void salidaRechazadaYEdicionDeCatalogoConservanSaldo() throws Exception {
        String admin = "Bearer " + token("admin");
        String tipo = MediaType.APPLICATION_JSON_VALUE;
        mvc.perform(post("/api/insumos").header("Authorization", admin).contentType(tipo)
            .content("{\"nombre\":\"Envase\",\"stock\":15,\"stockMinimo\":14.9999,\"unidad\":\"unidad\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.stockMinimo").exists());
        mvc.perform(post("/api/insumos").header("Authorization", admin).contentType(tipo)
            .content("{\"nombre\":\"Envase\",\"stock\":-0.0001,\"stockMinimo\":15,\"unidad\":\"unidad\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.stock").exists());
        for (BigDecimal stock : List.of(BigDecimal.ZERO, new BigDecimal("2.5"))) {
            mvc.perform(post("/api/insumos").header("Authorization", admin).contentType(tipo)
                .content(json.writeValueAsString(new InsumoRequest("Prueba " + stock, stock, BigDecimal.valueOf(15), "unidad"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.stock").value(stock.doubleValue()));
        }
        String respuesta = mvc.perform(post("/api/insumos").header("Authorization", admin).contentType(tipo)
            .content("{\"nombre\":\"Envase\",\"stock\":15,\"stockMinimo\":15,\"unidad\":\"unidad\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.stockMinimo").value(15))
            .andReturn().getResponse().getContentAsString();
        long id = json.readTree(respuesta).get("id").asLong();
        mvc.perform(post("/api/movimientos-stock").header("Authorization", admin).contentType(tipo)
            .content(json.writeValueAsString(new MovimientoStockRequest(id, "EGRESO", BigDecimal.valueOf(3), "Salida"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.stockResultante").value(12));
        mvc.perform(post("/api/movimientos-stock").header("Authorization", admin).contentType(tipo)
            .content(json.writeValueAsString(new MovimientoStockRequest(id, "EGRESO", BigDecimal.valueOf(13), "Salida"))))
            .andExpect(status().isConflict());
        mvc.perform(put("/api/insumos/{id}", id).header("Authorization", admin).contentType(tipo)
            .content("{\"nombre\":\"Envase\",\"stock\":10,\"stockMinimo\":14,\"unidad\":\"g\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.stockMinimo").exists());
        mvc.perform(put("/api/insumos/{id}", id).header("Authorization", admin).contentType(tipo)
            .content("{\"nombre\":\"Envase\",\"stock\":10,\"stockMinimo\":18,\"unidad\":\"g\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(12))
            .andExpect(jsonPath("$.stockMinimo").value(18))
            .andExpect(jsonPath("$.unidad").value("unidad"));
        for (BigDecimal cantidad : List.of(BigDecimal.ZERO, BigDecimal.ONE.negate())) {
            mvc.perform(post("/api/movimientos-stock").header("Authorization", admin).contentType(tipo)
                .content(json.writeValueAsString(new MovimientoStockRequest(id, "INGRESO", cantidad, "Compra"))))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/movimientos-stock").header("Authorization", admin).contentType(tipo)
            .content(json.writeValueAsString(new MovimientoStockRequest(id, "INGRESO", BigDecimal.ONE, "Compra"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.stockResultante").value(13));
        mvc.perform(get("/api/movimientos-stock").header("Authorization", admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/insumos").header("Authorization", admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].stock").value(13));
        mvc.perform(delete("/api/insumos/{id}", id).header("Authorization", admin))
            .andExpect(status().isNoContent());
    }
    private FormulaRequest formulaRequest(String nombre, Long pacienteId) {
        return new FormulaRequest(nombre, "Envase de prueba", "Ejemplo académico", pacienteId,
            List.of(new IngredienteRequest("Base", new BigDecimal("95"), "g"), new IngredienteRequest("Componente", new BigDecimal("5"), "g")));
    }

    @Test
    void citasValidanFechaRolYTransicionDeEstado() throws Exception {
        String atencion = "Bearer " + token("atencion");
        String quimico = "Bearer " + token("quimico");
        long paciente = pacientes.guardar(null, pacienteRequest("99000119")).id();
        var fechaFutura = LocalDateTime.now().plusDays(1).withNano(0);
        String datos = json.writeValueAsString(Map.of("pacienteId", paciente, "fecha", fechaFutura, "motivo", "Recojo"));
        mvc.perform(post("/api/citas").header("Authorization", quimico)
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isForbidden());
        mvc.perform(post("/api/citas").header("Authorization", atencion).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("pacienteId", paciente, "fecha", fechaFutura.minusDays(2), "motivo", "Recojo"))))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.fecha").exists());
        mvc.perform(post("/api/citas").header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isCreated());
        long id = sql.queryForObject("SELECT id FROM citas WHERE paciente_id = ?", Long.class, paciente);
        mvc.perform(put("/api/citas/{id}", id).header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content(datos))
            .andExpect(status().isNoContent());
        mvc.perform(patch("/api/citas/{id}", id).header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ATENDIDA\"}"))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/citas").header("Authorization", atencion))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].estado").value("ATENDIDA"));
        mvc.perform(patch("/api/citas/{id}", id).header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CANCELADA\"}"))
            .andExpect(status().isConflict());
        mvc.perform(post("/api/citas").header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isCreated());
        long segunda = sql.queryForObject("SELECT max(id) FROM citas WHERE paciente_id = ?", Long.class, paciente);
        mvc.perform(patch("/api/citas/{id}", segunda).header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CANCELADA\"}"))
            .andExpect(status().isNoContent());
        assertThat(sql.queryForObject("SELECT estado FROM citas WHERE id = ?", String.class, segunda))
            .isEqualTo("CANCELADA");
    }

    @Test
    void recetasPermitenBajaLogicaSoloAlPersonalAutorizado() throws Exception {
        String atencion = "Bearer " + token("atencion");
        String quimico = "Bearer " + token("quimico");
        long paciente = pacientes.guardar(null, pacienteRequest("99000120")).id();
        long formula = formulas.guardar(null, formulaRequest("Base", paciente)).id();
        String datos = json.writeValueAsString(Map.of("formulaId", formula, "fecha", LocalDate.now(), "referencia", "RX-987"));
        mvc.perform(post("/api/recetas").header("Authorization", atencion)
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isForbidden());
        mvc.perform(post("/api/recetas").header("Authorization", quimico)
            .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isCreated());
        long id = sql.queryForObject("SELECT id FROM recetas WHERE formula_id = ?", Long.class, formula);
        mvc.perform(put("/api/recetas/{id}", id).header("Authorization", quimico)
            .contentType(MediaType.APPLICATION_JSON).content(datos))
            .andExpect(status().isNoContent());
        mvc.perform(delete("/api/recetas/{id}", id).header("Authorization", quimico)).andExpect(status().isNoContent());
        mvc.perform(get("/api/recetas").header("Authorization", atencion))
            .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        assertThat(sql.queryForObject("SELECT activo FROM recetas WHERE id = ?", Boolean.class, id)).isFalse();
    }
    @Test
    void jwtRealPermiteLoginYRechazaTokenAusenteOManipulado() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token("admin")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalPacientes").value(0));
    }
    @Test
    void usuarioPublicoNoPuedeConsultarDatosClinicos() throws Exception {
        String token = token("usuario");
        mvc.perform(get("/api/formulas").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        Long p = pacientes.guardar(null, pacienteRequest("99000101")).id();
        mvc.perform(post("/api/formulas").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(formulaRequest("Prueba", p)))).andExpect(status().isForbidden());
    }
    @Test
    void registroPublicoSiempreCreaUsuarioConPasswordCifrada() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"nuevo\",\"password\":\"Clave2026!\",\"rol\":\"ADMIN\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("USUARIO"));
        Usuario u = usuarios.findByUsername("nuevo").orElseThrow();
        assertThat(u.getRol()).isEqualTo("USUARIO");
        assertThat(u.getPassword()).isNotEqualTo("Clave2026!");
        assertThat(passwords.matches("Clave2026!", u.getPassword())).isTrue();
    }
    @Test
    void crudPacienteYValidacionDesdeHttp() throws Exception {
        String token = token("admin");
        var creado = mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(pacienteRequest("99000102")))).andExpect(status().isCreated()).andReturn();
        Long id = json.readTree(creado.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put("/api/pacientes/" + id).header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new PacienteRequest("99000102", "Nombre Editado", "Prueba", "900000001", "Dirección ficticia"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nombres").value("Nombre Editado"));
        mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(pacienteRequest("1")))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.dni").exists());
        mvc.perform(delete("/api/pacientes/" + id).header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/pacientes/" + id).header("Authorization", "Bearer " + token)).andExpect(status().isNotFound());
        assertThat(pacientesRepository.findById(id).orElseThrow().isActivo()).isFalse();
    }
    @Test
    void crudFormulaConIngredientesYDashboard() throws Exception {
        String token = token("admin");
        Long p = pacientes.guardar(null, pacienteRequest("99000103")).id();
        var creado = mvc.perform(post("/api/formulas").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(formulaRequest("Crema Demo", p)))).andExpect(status().isCreated()).andExpect(jsonPath("$.ingredientes.length()").value(2)).andReturn();
        Long id = json.readTree(creado.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put("/api/formulas/" + id).header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(formulaRequest("Crema Editada", p)))).andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Crema Editada"));
        assertThat(sql.queryForObject("select count(*) from ingredientes", Long.class)).isEqualTo(2);
        mvc.perform(get("/api/formulas/{id}", id).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Crema Editada"));
        mvc.perform(get("/api/formulas").param("nombre", "Editada").param("pacienteId", p.toString())
            .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token)).andExpect(jsonPath("$.totalPacientes").value(1)).andExpect(jsonPath("$.totalFormulas").value(1));
        mvc.perform(delete("/api/formulas/" + id).header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/formulas").header("Authorization", "Bearer " + token)).andExpect(jsonPath("$.length()").value(0));
    }
    @Test
    void dosConsultasJpqlFiltranNombreYPaciente() {
        Long a = pacientes.guardar(null, pacienteRequest("99000104")).id();
        Long b = pacientes.guardar(null, pacienteRequest("99000105")).id();
        formulas.guardar(null, formulaRequest("Crema Alfa", a));
        formulas.guardar(null, formulaRequest("Gel Beta", b));
        assertThat(formulas.listar("CREMA", null)).extracting(FormulaResponse::nombre).containsExactly("Crema Alfa");
        assertThat(formulas.listar("", b)).extracting(FormulaResponse::nombre).containsExactly("Gel Beta");
        assertThat(formulas.listar("Crema", b)).isEmpty();
    }
    @Test
    void rollbackRealNoDejaFormulaNiIngredientesCuandoFallaElSegundoItem() {
        Long p = pacientes.guardar(null, pacienteRequest("99000106")).id();
        FormulaRequest invalida = new FormulaRequest("No debe persistir", "Envase", "Prueba de rollback", p, List.of(
            new IngredienteRequest("Válido", BigDecimal.ONE, "g"),
            new IngredienteRequest("Inválido", BigDecimal.ZERO, "g")));
        assertThatThrownBy(() -> formulas.guardar(null, invalida)).hasMessageContaining("cantidad positiva");
        assertThat(formulasRepository.count()).isZero();
        assertThat(sql.queryForObject("select count(*) from ingredientes", Long.class)).isZero();
        assertThat(pacientesRepository.count()).isEqualTo(1);
    }
    @Test
    void rollbackDeEdicionRestauraNombreYLosIngredientesBorrados() {
        Long p = pacientes.guardar(null, pacienteRequest("99000108")).id();
        Long f = formulas.guardar(null, formulaRequest("Composición original", p)).id();
        FormulaRequest invalida = new FormulaRequest("Cambio que debe revertirse", "Envase", "Prueba", p,
            List.of(new IngredienteRequest("Inválido", BigDecimal.ZERO, "g")));
        assertThatThrownBy(() -> formulas.guardar(f, invalida)).hasMessageContaining("cantidad positiva");
        FormulaResponse intacta = formulas.obtener(f);
        assertThat(intacta.nombre()).isEqualTo("Composición original");
        assertThat(intacta.ingredientes()).hasSize(2);
        assertThat(sql.queryForObject("select count(*) from ingredientes", Long.class)).isEqualTo(2);
    }
    @Test
    void duplicadosPacienteInexistenteYBajaConRelacionSeRechazan() {
        Long p = pacientes.guardar(null, pacienteRequest("99000107")).id();
        assertThatThrownBy(() -> pacientes.guardar(null, pacienteRequest("99000107"))).hasMessageContaining("ese DNI");
        assertThatThrownBy(() -> formulas.guardar(null, formulaRequest("Inválida", -1L))).hasMessageContaining("Paciente no encontrado");
        formulas.guardar(null, formulaRequest("Válida", p));
        assertThatThrownBy(() -> pacientes.eliminar(p)).hasMessageContaining("fórmulas activas");
    }
    @Test
    void quimicoGestionaFormulasPeroNoModificaPacientes() throws Exception {
        String token = token("quimico");
        Long p = pacientes.guardar(null, pacienteRequest("99000109")).id();
        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(pacienteRequest("99000110")))).andExpect(status().isForbidden());
        mvc.perform(post("/api/formulas").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(formulaRequest("Fórmula del químico", p)))).andExpect(status().isCreated());
    }
    @Test
    void atencionGestionaPacientesPeroNoModificaFormulas() throws Exception {
        String token = token("atencion");
        Long p = pacientes.guardar(null, pacienteRequest("99000111")).id();
        mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(pacienteRequest("99000112")))).andExpect(status().isCreated());
        mvc.perform(get("/api/formulas").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(post("/api/formulas").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(formulaRequest("No permitida", p)))).andExpect(status().isForbidden());
    }
    @Test
    void corsPermiteSoloElFrontendConfigurado() throws Exception {
        mvc.perform(options("/api/formulas").header("Origin", "http://127.0.0.1:4202").header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:4202"));
        mvc.perform(options("/api/formulas").header("Origin", "http://localhost:4202").header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4202"));
        mvc.perform(options("/api/formulas").header("Origin", "https://origen-no-permitido.example").header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
    }
}
