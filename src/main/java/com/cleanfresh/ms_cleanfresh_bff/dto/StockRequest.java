package com.cleanfresh.ms_cleanfresh_bff.dto;

/** Fija los cupos de un servicio en una sucursal (Spec 048). */
public record StockRequest(String sucursal, Integer cupos) {
}
