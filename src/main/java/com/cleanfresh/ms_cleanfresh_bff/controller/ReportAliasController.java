package com.cleanfresh.ms_cleanfresh_bff.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cleanfresh.ms_cleanfresh_bff.repository.ReportesRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Las rutas de reportería del caso del profesor (Spec 051): {@code GET /api/report/kpis?range=last24h} y
 * {@code GET /api/report/top-products?range=last7d}, que son las mismas consultas de {@code /api/reportes} (kpis y top-servicios).
 * Solo Admin y solo lectura.
 */
@RestController
@RequestMapping("/api/report")
@Tag(name = "Reportes (rutas del caso)", description = "Alias en inglés de /api/reportes: kpis, top-products y sales-by-hour. Solo Admin y solo lectura.")
public class ReportAliasController {

    // ruta del caso -> ruta de ms-cleanfresh-reportes
    private static final Map<String, String> RUTAS = Map.of(
            "", "",
            "/kpis", "/kpis",
            "/top-products", "/top-servicios",
            "/sales-by-hour", "/ventas-por-hora");

    // filtro del caso -> filtro de reportes
    private static final Map<String, String> FILTROS = Map.of("range", "range", "limit", "limite");

    private final ReportesRepository reportesRepository;

    public ReportAliasController(ReportesRepository reportesRepository) {
        this.reportesRepository = reportesRepository;
    }

    @Operation(summary = "Equivale a /api/reportes: /kpis, /top-products (= top-servicios) y /sales-by-hour (= ventas-por-hora), con ?range=last1h|last24h|last7d|last30d")
    @GetMapping({"", "/**"})
    @PreAuthorize("hasRole('Admin')")
    public ResponseEntity<String> consultar(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length() + "/api/report".length());
        String destino = RUTAS.get(ruta);
        if (destino == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("{\"detail\":\"Ruta inexistente\"}");
        }
        return reportesRepository.consultar(destino + AliasDeConsulta.consulta(request, FILTROS));
    }
}
