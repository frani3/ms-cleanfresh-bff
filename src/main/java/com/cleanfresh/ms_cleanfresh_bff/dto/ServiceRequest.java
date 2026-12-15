package com.cleanfresh.ms_cleanfresh_bff.dto;

import java.util.Map;

/** Cuerpo para crear o editar un servicio del catálogo (Spec 050). {@code cupos} es opcional. */
public record ServiceRequest(
        String nombre,
        String descripcion,
        Double precio,
        Double duracionHoras,
        Boolean disponible,
        Map<String, Boolean> sucursales,
        Map<String, Integer> cupos
) {
}
