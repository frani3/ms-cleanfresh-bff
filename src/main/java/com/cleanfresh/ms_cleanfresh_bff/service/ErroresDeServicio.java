package com.cleanfresh.ms_cleanfresh_bff.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduce lo que responde un microservicio (Specs 048 y 050) a lo que el BFF le devuelve al frontend: conserva los códigos
 * 400, 404, 409 y 503 y el mensaje que explica el motivo ("Sin cupos de…", "No se puede pasar la orden…"), para que la
 * pantalla lo muestre. Cualquier otra falla se informa como 502 sin exponer detalles internos.
 */
final class ErroresDeServicio {

    // {"...","message":"texto"...}: el texto puede traer comillas escapadas.
    private static final Pattern MENSAJE = Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private ErroresDeServicio() {
    }

    static ResponseStatusException traducir(RestClientException error, String porDefecto) {
        if (error instanceof RestClientResponseException respuesta) {
            int codigo = respuesta.getStatusCode().value();
            if (codigo == 400 || codigo == 404 || codigo == 409 || codigo == 503) {
                return new ResponseStatusException(HttpStatus.valueOf(codigo), mensaje(respuesta, porDefecto));
            }
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY, porDefecto);
        }
        if (error instanceof ResourceAccessException) {
            return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio no está disponible");
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, porDefecto);
    }

    /** El mensaje de la respuesta del microservicio ({@code {"message": "..."}}) o, si no viene, el texto por defecto. */
    private static String mensaje(RestClientResponseException respuesta, String porDefecto) {
        String cuerpo = respuesta.getResponseBodyAsString();
        if (cuerpo != null) {
            Matcher encontrado = MENSAJE.matcher(cuerpo);
            if (encontrado.find() && !encontrado.group(1).isBlank()) {
                return encontrado.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
            }
        }
        return porDefecto;
    }
}
