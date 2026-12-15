package com.cleanfresh.ms_cleanfresh_bff.service;

import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_bff.repository.CatalogRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.util.List;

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
            return catalogRepository.create(request);
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo crear el servicio");
        }
    }

    public ServiceResponse actualizar(Long id, ServiceRequest request) {
        try {
            return catalogRepository.update(id, request);
        } catch (RestClientException e) {
            throw ErroresDeServicio.traducir(e, "No se pudo editar el servicio");
        }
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
