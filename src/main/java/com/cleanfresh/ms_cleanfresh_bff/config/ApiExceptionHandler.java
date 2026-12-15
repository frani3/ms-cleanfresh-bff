package com.cleanfresh.ms_cleanfresh_bff.config;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Las respuestas de error que el BFF decide a propósito (404, 409, 503...) llevan su motivo en {@code message}
 * ("Sin cupos de Planchado en Providencia"), para que la pantalla se lo muestre al usuario. Spring Boot no lo incluye por
 * defecto; se agrega solo para {@link ResponseStatusException}, que son mensajes propios, y no para errores inesperados.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> respuestaDeError(ResponseStatusException error) {
        HttpStatusCode codigo = error.getStatusCode();
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", codigo.value());
        cuerpo.put("message", error.getReason() == null ? "" : error.getReason());
        return ResponseEntity.status(codigo).body(cuerpo);
    }
}
