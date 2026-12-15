package com.cleanfresh.ms_cleanfresh_bff.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cleanfresh.ms_cleanfresh_bff.dto.EstadoRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.OrderRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.OrderResponse;
import com.cleanfresh.ms_cleanfresh_bff.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Republica ordenes de lavanderia desde ms-cleanfresh-orders. Además de las rutas del proyecto acepta las del caso del profesor
 * (Spec 051): {@code GET /api/orders?status=&from=&to=}, {@code GET /api/orders/{id}} con el N° de orden o el id, y
 * {@code PUT /api/orders/{id}/status} con {@code {"status": "EN_PREPARACIÓN"}}.
 */
@RestController
@RequestMapping("/api/orders")
@Tag(name = "Órdenes", description = "Órdenes según el rol: el Cliente solo las suyas, el Operador las de su sucursal en turno y el Admin todas.")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "Lista las órdenes que le corresponden al rol. Filtros opcionales: status (con o sin tilde), from y to (AAAA-MM-DD, extremos incluidos) y sucursal")
    @GetMapping
    @PreAuthorize("hasAnyRole('Admin', 'Operador', 'Cliente')")
    public List<OrderResponse> getAll(
            JwtAuthenticationToken authentication,
            @RequestParam(required = false) String sucursal,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return orderService.getAll(authentication, sucursal, status, from, to);
    }

    @Operation(summary = "Obtiene una orden por su N° (ORD-0007) o por su id numérico (404 si no existe)")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('Admin', 'Operador', 'Cliente')")
    public OrderResponse getById(@PathVariable String id, JwtAuthenticationToken authentication) {
        OrderResponse orden = orderService.getByIdentificador(id, authentication);
        if (orden == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada");
        }
        return orden;
    }

    @Operation(summary = "Lista las órdenes de un estado (Admin y Operador)")
    @GetMapping("/estado/{estado}")
    @PreAuthorize("hasAnyRole('Admin', 'Operador')")
    public List<OrderResponse> getByEstado(
            @PathVariable String estado,
            JwtAuthenticationToken authentication,
            @RequestParam(required = false) String sucursal) {
        return orderService.getByEstado(estado, authentication, sucursal);
    }

    @Operation(summary = "Crea una orden: el cliente sale del token y el nombre legible lo resuelve el BFF con Cognito (Cliente y Admin)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('Cliente', 'Admin')")
    public OrderResponse create(@RequestBody OrderRequest request, JwtAuthenticationToken authentication) {
        return orderService.create(authentication, request);
    }

    @Operation(summary = "Cambia el estado de una orden (Admin y Operador de esa sucursal). Acepta /estado con {\"estado\"} y /status con {\"status\"}, el N° de orden o el id, y el estado con o sin tilde")
    @PutMapping({"/{id}/estado", "/{id}/status"})
    @PreAuthorize("hasAnyRole('Admin', 'Operador')")
    public OrderResponse cambiarEstado(
            @PathVariable String id,
            @RequestBody EstadoRequest request,
            JwtAuthenticationToken authentication,
            @RequestParam(required = false) String sucursal) {
        return orderService.cambiarEstado(id, request.estado(), authentication, sucursal);
    }
}
