package com.cleanfresh.ms_cleanfresh_bff.repository;

import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_bff.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_bff.dto.StockRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Llama a ms-cleanfresh-catalog (http://localhost:8082 por defecto).
 * Asume que expone las mismas rutas relativas que el BFF republica
 * (/api/catalog, /api/catalog/{id}, /api/catalog/disponibles y, desde las Specs 048 y 050,
 * la creación, edición y eliminación de servicios y sus cupos);
 * ajustar si el contrato real del microservicio difiere.
 */
@Repository
public class CatalogRepository {

    private final RestClient restClient;

    public CatalogRepository(@Qualifier("catalogRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public List<ServiceResponse> findAll() {
        return restClient.get()
                .uri("/api/catalog")
                .retrieve()
                .body(new ParameterizedTypeReference<List<ServiceResponse>>() {
                });
    }

    public ServiceResponse findById(Long id) {
        return restClient.get()
                .uri("/api/catalog/{id}", id)
                .retrieve()
                .body(ServiceResponse.class);
    }

    public List<ServiceResponse> findDisponibles() {
        return restClient.get()
                .uri("/api/catalog/disponibles")
                .retrieve()
                .body(new ParameterizedTypeReference<List<ServiceResponse>>() {
                });
    }

    public ServiceResponse create(ServiceRequest request) {
        return restClient.post()
                .uri("/api/catalog")
                .body(request)
                .retrieve()
                .body(ServiceResponse.class);
    }

    public ServiceResponse update(Long id, ServiceRequest request) {
        return restClient.put()
                .uri("/api/catalog/{id}", id)
                .body(request)
                .retrieve()
                .body(ServiceResponse.class);
    }

    public void delete(Long id) {
        restClient.delete()
                .uri("/api/catalog/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }

    public ServiceResponse updateStock(Long id, StockRequest request) {
        return restClient.put()
                .uri("/api/catalog/{id}/stock", id)
                .body(request)
                .retrieve()
                .body(ServiceResponse.class);
    }
}
