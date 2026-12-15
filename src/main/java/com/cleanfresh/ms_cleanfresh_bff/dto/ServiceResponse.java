package com.cleanfresh.ms_cleanfresh_bff.dto;

import java.util.Map;

/**
 * Espejo del recurso Service (item de catalogo) expuesto por ms-cleanfresh-catalog.
 * {@code cupos} (Spec 048) es el stock disponible por sucursal.
 */
public record ServiceResponse(
        Long id,
        String nombre,
        String descripcion,
        Double precio,
        Double duracionHoras,
        Boolean disponible,
        Map<String, Boolean> sucursales,
        Map<String, Integer> cupos
) {
}
