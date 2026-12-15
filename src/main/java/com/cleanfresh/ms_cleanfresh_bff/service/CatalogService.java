package com.cleanfresh.ms_cleanfresh_bff.service;

import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_bff.repository.CatalogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CatalogService {

    private final CatalogRepository catalogRepository;

    public CatalogService(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    public List<ServiceResponse> getAll() {
        return catalogRepository.findAll();
    }

    public ServiceResponse getById(Long id) {
        return catalogRepository.findById(id);
    }

    public List<ServiceResponse> getDisponibles() {
        return catalogRepository.findDisponibles();
    }

    // ---- Solo Admin (Specs 048 y 050): conservan los códigos y el motivo que informa catalog ----

    public ServiceResponse crear(ServiceRequest request) {
        try {
            return catalogRepository.create(conCuposDeStock(request));
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo crear el servicio");
        }
    }

    /** Si se manda un solo {@code stock} y no {@code cupos}, se aplica a cada sucursal del servicio. */
    private static ServiceRequest conCuposDeStock(ServiceRequest request) {
        if (request.cupos() != null || request.stock() == null || request.sucursales() == null) {
            return request;
        }
        Map<String, Integer> cupos = new LinkedHashMap<>();
        request.sucursales().keySet().forEach(sucursal -> cupos.put(sucursal, request.stock()));
        return new ServiceRequest(request.nombre(), request.descripcion(), request.precio(), request.duracionHoras(),
                request.disponible(), request.sucursales(), cupos);
    }

    /**
     * Edita un servicio. Lo que no se manda se conserva (el caso actualiza solo "precio/stock"): se parte del servicio actual y se
     * le pisan los campos recibidos. Si viene {@code stock} (un número) se aplica a todas las sucursales del servicio.
     */
    public ServiceResponse actualizar(Long id, ServiceRequest request) {
        try {
            ServiceResponse actual = catalogRepository.findById(id);
            if (actual == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el servicio " + id);
            }
            return catalogRepository.update(id, combinar(actual, request));
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo editar el servicio");
        }
    }

    static ServiceRequest combinar(ServiceResponse actual, ServiceRequest nuevo) {
        Map<String, Boolean> sucursales = nuevo.sucursales() != null ? nuevo.sucursales() : actual.sucursales();
        Map<String, Integer> cupos;
        if (nuevo.cupos() != null) {
            cupos = nuevo.cupos();
        } else if (nuevo.stock() != null) {
            cupos = new LinkedHashMap<>();
            sucursales.keySet().forEach(sucursal -> cupos.put(sucursal, nuevo.stock()));
        } else {
            cupos = actual.cupos();
        }
        return new ServiceRequest(
                nuevo.nombre() != null ? nuevo.nombre() : actual.nombre(),
                nuevo.descripcion() != null ? nuevo.descripcion() : actual.descripcion(),
                nuevo.precio() != null ? nuevo.precio() : actual.precio(),
                nuevo.duracionHoras() != null ? nuevo.duracionHoras() : actual.duracionHoras(),
                nuevo.disponible() != null ? nuevo.disponible() : actual.disponible(),
                sucursales,
                cupos);
    }

    public void eliminar(Long id) {
        try {
            catalogRepository.delete(id);
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo eliminar el servicio");
        }
    }

    public ServiceResponse fijarCupos(Long id, StockRequest request) {
        try {
            return catalogRepository.updateStock(id, request);
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo actualizar el stock");
        }
    }
}
