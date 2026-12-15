package com.cleanfresh.ms_cleanfresh_bff.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_bff.service.CatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Republica el catalogo de servicios desde ms-cleanfresh-catalog. Todos los roles lo leen; crear, editar y eliminar
 * servicios y fijar sus cupos (stock) es solo del Admin (Specs 048 y 050). Las rutas del caso del profesor (/api/catalog/products...)
 * apuntan a lo mismo (Spec 051).
 */
@RestController
@RequestMapping("/api/catalog")
@Tag(name = "Catálogo", description = "Servicios de lavandería, su disponibilidad y su stock (cupos) por sucursal. Todos los roles leen; solo el Admin modifica.")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Operation(summary = "Lista los servicios del catálogo")
    @GetMapping({"", "/products"})
    @PreAuthorize("hasAnyRole('Admin', 'Operador', 'Cliente')")
    public List<ServiceResponse> getAll() {
        return catalogService.getAll();
    }

    @Operation(summary = "Obtiene un servicio por su id")
    @GetMapping({"/{id}", "/products/{id}"})
    @PreAuthorize("hasAnyRole('Admin', 'Operador', 'Cliente')")
    public ServiceResponse getById(@PathVariable Long id) {
        return catalogService.getById(id);
    }

    @Operation(summary = "Lista los servicios disponibles al menos en una sucursal")
    @GetMapping("/disponibles")
    @PreAuthorize("hasAnyRole('Admin', 'Operador', 'Cliente')")
    public List<ServiceResponse> getDisponibles() {
        return catalogService.getDisponibles();
    }

    @Operation(summary = "Crea un servicio (solo Admin; 400 datos inválidos, 409 nombre repetido)")
    @PostMapping({"", "/products"})
    @PreAuthorize("hasRole('Admin')")
    public ResponseEntity<ServiceResponse> crear(@RequestBody ServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.crear(request));
    }

    @Operation(summary = "Edita un servicio (solo Admin; 400, 404, 409). Lo que no se manda se conserva: sirve para actualizar solo precio y stock. stock (un número) se aplica a todas las sucursales; cupos fija cada una")
    @PutMapping({"/{id}", "/products/{id}"})
    @PreAuthorize("hasRole('Admin')")
    public ServiceResponse actualizar(@PathVariable Long id, @RequestBody ServiceRequest request) {
        return catalogService.actualizar(id, request);
    }

    @Operation(summary = "Elimina un servicio (solo Admin; 404 si no existe)")
    @DeleteMapping({"/{id}", "/products/{id}"})
    @PreAuthorize("hasRole('Admin')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        catalogService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Fija los cupos de un servicio en una sucursal (solo Admin; 400 si es negativo, 404 si no existe)")
    @PutMapping("/{id}/stock")
    @PreAuthorize("hasRole('Admin')")
    public ServiceResponse fijarCupos(@PathVariable Long id, @RequestBody StockRequest request) {
        return catalogService.fijarCupos(id, request);
    }
}
