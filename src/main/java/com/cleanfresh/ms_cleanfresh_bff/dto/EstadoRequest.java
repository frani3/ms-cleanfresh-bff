package com.cleanfresh.ms_cleanfresh_bff.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * Cuerpo de PUT /api/orders/{numeroOrden}/estado, igual al de ms-cleanfresh-orders. También se acepta como
 * {@code {"status": "..."}}, que es como lo escribe el caso del profesor (PUT /api/orders/{id}/status).
 */
public record EstadoRequest(@JsonAlias("status") String estado) {
}
