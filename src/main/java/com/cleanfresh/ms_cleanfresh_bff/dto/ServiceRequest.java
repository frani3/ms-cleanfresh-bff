package com.cleanfresh.ms_cleanfresh_bff.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Cuerpo para crear o editar un servicio del catálogo (Specs 050 y 051). Al editar, los campos que no se mandan se conservan
 * (el caso pide actualizar solo "precio/stock"). {@code cupos} fija el stock sucursal por sucursal; {@code stock} es un solo número
 * que se aplica a todas las sucursales del servicio.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ServiceRequest(
        String nombre,
        String descripcion,
        Double precio,
        Double duracionHoras,
        Boolean disponible,
        Map<String, Boolean> sucursales,
        Map<String, Integer> cupos,
        Integer stock
) {

    public ServiceRequest(String nombre, String descripcion, Double precio, Double duracionHoras,
                          Boolean disponible, Map<String, Boolean> sucursales, Map<String, Integer> cupos) {
        this(nombre, descripcion, precio, duracionHoras, disponible, sucursales, cupos, null);
    }
}
