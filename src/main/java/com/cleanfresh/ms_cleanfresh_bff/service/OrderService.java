package com.cleanfresh.ms_cleanfresh_bff.service;

import com.cleanfresh.ms_cleanfresh_bff.dto.OrderCreateRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.OrderRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.OrderResponse;
import com.cleanfresh.ms_cleanfresh_bff.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final AccesoPorRol acceso;
    private final ClienteNombreResolver nombreResolver;

    public OrderService(OrderRepository orderRepository, AccesoPorRol acceso, ClienteNombreResolver nombreResolver) {
        this.orderRepository = orderRepository;
        this.acceso = acceso;
        this.nombreResolver = nombreResolver;
    }

    public List<OrderResponse> getAll(JwtAuthenticationToken authentication, String sucursalSolicitada) {
        return filtrarPorSucursalSiCorresponde(orderRepository.findAll(), authentication, sucursalSolicitada);
    }

    /**
     * Lista con los filtros del caso (GET /api/orders?status=&from=&to=): estado (con o sin tilde) y rango de fechas de creación,
     * ambos extremos incluidos (fecha o fecha y hora ISO). Se aplican después del filtro por rol y sucursal. Una fecha inválida es 400.
     */
    public List<OrderResponse> getAll(JwtAuthenticationToken authentication, String sucursalSolicitada,
                                      String status, String from, String to) {
        List<OrderResponse> ordenes = getAll(authentication, sucursalSolicitada);
        String estado = normalizarEstado(status);
        LocalDate desde = parsearFecha(from, "from");
        LocalDate hasta = parsearFecha(to, "to");
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rango de fechas es inválido: from es posterior a to");
        }
        return ordenes.stream()
                .filter(o -> estado == null || estado.isEmpty() || estado.equals(o.estado()))
                .filter(o -> desde == null || fechaDe(o) != null && !fechaDe(o).isBefore(desde))
                .filter(o -> hasta == null || fechaDe(o) != null && !fechaDe(o).isAfter(hasta))
                .toList();
    }

    private static LocalDate fechaDe(OrderResponse orden) {
        try {
            return orden.fecha() == null ? null : LocalDate.parse(orden.fecha().substring(0, Math.min(10, orden.fecha().length())));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalDate parsearFecha(String valor, String parametro) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valor.trim().substring(0, Math.min(10, valor.trim().length())));
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fecha inválida en " + parametro + ": " + valor + " (formato AAAA-MM-DD)");
        }
    }

    /** "EN_PREPARACIÓN", "en preparacion" y "En-Preparación" son el estado EN_PREPARACION: sin tildes, en mayúsculas y con guion bajo. */
    static String normalizarEstado(String estado) {
        if (estado == null) {
            return null;
        }
        String sinTildes = Normalizer.normalize(estado.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
    }

    /**
     * Una orden por su N° (ORD-0007) o por su id numérico: el caso usa {@code /api/orders/{id}} sin decir cuál. Devuelve null si no
     * existe o si el Operador no la puede ver (como {@link #getById(Long, JwtAuthenticationToken)}).
     */
    public OrderResponse getByIdentificador(String id, JwtAuthenticationToken authentication) {
        if (id != null && id.matches("\\d{1,18}")) {
            return getById(Long.valueOf(id), authentication);
        }
        return orderRepository.findAll().stream()
                .filter(o -> id != null && id.equalsIgnoreCase(o.numeroOrden()))
                .filter(o -> !acceso.esOperador(authentication) || esDeLaSucursalDelOperador(o, authentication, null))
                .findFirst()
                .orElse(null);
    }

    public OrderResponse getById(Long id, JwtAuthenticationToken authentication) {
        OrderResponse orden = orderRepository.findById(id);
        if (orden == null) {
            return null;
        }
        if (acceso.esOperador(authentication) && !esDeLaSucursalDelOperador(orden, authentication, null)) {
            return null;
        }
        return orden;
    }

    public List<OrderResponse> getByEstado(
            String estado, JwtAuthenticationToken authentication, String sucursalSolicitada) {
        return filtrarPorSucursalSiCorresponde(
                orderRepository.findByEstado(estado), authentication, sucursalSolicitada);
    }

    private List<OrderResponse> filtrarPorSucursalSiCorresponde(
            List<OrderResponse> ordenes, JwtAuthenticationToken authentication, String sucursalSolicitada) {
        if (!acceso.esOperador(authentication)) {
            return ordenes;
        }
        String sucursal = acceso.resolverSucursal(authentication, sucursalSolicitada);
        if (sucursal == null) {
            return List.of();
        }
        return ordenes.stream()
                .filter(orden -> sucursal.equalsIgnoreCase(orden.sucursal()))
                .toList();
    }

    private String resolverNumeroOrden(String identificador) {
        if (identificador != null && identificador.matches("\\d{1,18}")) {
            try {
                OrderResponse orden = orderRepository.findById(Long.valueOf(identificador));
                if (orden != null && orden.numeroOrden() != null) {
                    return orden.numeroOrden();
                }
            } catch (HttpClientErrorException.NotFound e) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada");
            }
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada");
        }
        return identificador;
    }

    private boolean esDeLaSucursalDelOperador(
            OrderResponse orden, JwtAuthenticationToken authentication, String sucursalSolicitada) {
        String sucursal = acceso.resolverSucursal(authentication, sucursalSolicitada);
        return sucursal != null && sucursal.equalsIgnoreCase(orden.sucursal());
    }

    // Spec 025: el cliente arma su propio pedido (servicio/precio/sucursal),
    // pero de quién es lo decide el JWT, no el body — así no puede crear
    // un pedido "a nombre de" otra persona.
    public OrderResponse create(JwtAuthenticationToken authentication, OrderRequest request) {
        String cliente = acceso.username(authentication);
        // Spec 032: el nombre legible lo resuelve el BFF desde Cognito, nunca el cuerpo
        // de la petición, para que nadie pueda poner el nombre que quiera.
        return orderRepository.create(
                new OrderCreateRequest(cliente, request.servicio(), request.total(), request.sucursal(),
                        nombreResolver.resolver(authentication))
        );
    }

    /**
     * Spec 030: cambia el estado de una orden. El Admin puede con cualquiera; el
     * Operador solo con las de la sucursal que tiene en turno (403 si es de otra,
     * 404 si no existe). Un estado inválido lo rechaza orders (400).
     */
    public OrderResponse cambiarEstado(
            String identificador, String estadoPedido, JwtAuthenticationToken authentication, String sucursalSolicitada) {
        // El caso llama a PUT /api/orders/{id}/status con el estado escrito como EN_PREPARACIÓN: se acepta el N° de orden o el id numérico
        // y el estado con o sin tilde.
        String numeroOrden = resolverNumeroOrden(identificador);
        String estado = normalizarEstado(estadoPedido);
        if (acceso.esOperador(authentication) && !acceso.esAdmin(authentication)) {
            OrderResponse orden = orderRepository.findAll().stream()
                    .filter(o -> numeroOrden.equalsIgnoreCase(o.numeroOrden()))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada"));
            if (!esDeLaSucursalDelOperador(orden, authentication, sucursalSolicitada)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La orden es de otra sucursal");
            }
        }
        try {
            return orderRepository.updateEstado(numeroOrden, estado);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada");
        } catch (HttpClientErrorException.BadRequest e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado inválido");
        } catch (HttpClientErrorException.Conflict | HttpServerErrorException.ServiceUnavailable e) {
            // Spec 048: 409 si el salto no está permitido o no quedan cupos; 503 si el catálogo no responde. Va con su motivo.
            throw ErroresDeServicio.traducir(e, "No se pudo cambiar el estado de la orden");
        }
    }
}
