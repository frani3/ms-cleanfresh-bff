package com.cleanfresh.ms_cleanfresh_bff.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Arma el query string que se reenvía a reportes y auditoría cuando la consulta llega por las rutas del caso del profesor
 * (Spec 051): traduce el nombre de los filtros (por ejemplo {@code from} a {@code desde}) y deja pasar los que ya tienen el nombre del
 * servicio. Un filtro que no se conoce se descarta, así el BFF no reenvía nada que no haya aprobado.
 */
final class AliasDeConsulta {

    private AliasDeConsulta() {
    }

    /** @param nombres filtro del caso -> filtro del servicio; los filtros del servicio también se aceptan con su nombre propio */
    static String consulta(HttpServletRequest request, Map<String, String> nombres) {
        List<String> partes = new ArrayList<>();
        request.getParameterMap().forEach((clave, valores) -> {
            String destino = nombres.containsKey(clave) ? nombres.get(clave) : nombres.containsValue(clave) ? clave : null;
            if (destino == null) {
                return;
            }
            for (String valor : valores) {
                partes.add(UriUtils.encodeQueryParam(destino, StandardCharsets.UTF_8) + "="
                        + UriUtils.encodeQueryParam(valor, StandardCharsets.UTF_8));
            }
        });
        return partes.isEmpty() ? "" : "?" + String.join("&", partes);
    }
}
