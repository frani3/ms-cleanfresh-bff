package com.cleanfresh.ms_cleanfresh_bff.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cleanfresh.ms_cleanfresh_bff.repository.AuditoriaRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La auditoría con las rutas del caso del profesor (Spec 051): {@code GET /api/audit} con los filtros usuario, rango de fechas y
 * tipo de evento ({@code user}, {@code from}, {@code to}, {@code type}), que son los de {@code /api/auditoria}. Solo Admin y solo lectura.
 */
@RestController
@RequestMapping("/api/audit")
@Tag(name = "Auditoría (rutas del caso)", description = "Alias en inglés de /api/auditoria: línea de tiempo, /types y /orders/{numero}. Solo Admin y solo lectura.")
public class AuditAliasController {

    private static final Pattern ORDEN = Pattern.compile("/orders/([A-Za-z0-9._-]{1,60})");

    // filtro del caso -> filtro de auditoría
    private static final Map<String, String> FILTROS = Map.of(
            "user", "usuario",
            "type", "tipo",
            "entityId", "entidadId",
            "from", "desde",
            "to", "hasta",
            "page", "pagina",
            "size", "tamano");

    private final AuditoriaRepository auditoriaRepository;

    public AuditAliasController(AuditoriaRepository auditoriaRepository) {
        this.auditoriaRepository = auditoriaRepository;
    }

    @Operation(summary = "Equivale a /api/auditoria: línea de tiempo con ?user, ?type, ?entityId, ?from, ?to, ?page y ?size; /types (= tipos) y /orders/{numero} (= ordenes/{numero})")
    @GetMapping({"", "/**"})
    @PreAuthorize("hasRole('Admin')")
    public ResponseEntity<String> consultar(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length() + "/api/audit".length());
        String destino;
        Matcher orden = ORDEN.matcher(ruta);
        if (ruta.isEmpty()) {
            destino = "";
        } else if ("/types".equals(ruta)) {
            destino = "/tipos";
        } else if (orden.matches()) {
            destino = "/ordenes/" + orden.group(1);
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("{\"detail\":\"Ruta inexistente\"}");
        }
        return auditoriaRepository.consultar(destino + AliasDeConsulta.consulta(request, FILTROS));
    }
}
