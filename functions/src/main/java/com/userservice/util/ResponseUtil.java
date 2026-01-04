package com.userservice.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.functions.HttpResponse;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ResponseUtil {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static void success(HttpResponse response, Object data) throws IOException {
        writeResponse(response, 200, data);
    }

    public static void created(HttpResponse response, Object data) throws IOException {
        writeResponse(response, 201, data);
    }

    public static void noContent(HttpResponse response) throws IOException {
        response.setStatusCode(204);
        addCorsHeaders(response);
    }

    public static void badRequest(HttpResponse response, String message) throws IOException {
        writeError(response, 400, message);
    }

    public static void notFound(HttpResponse response, String message) throws IOException {
        writeError(response, 404, message);
    }

    public static void unauthorized(HttpResponse response, String message) throws IOException {
        writeError(response, 401, message);
    }

    public static void forbidden(HttpResponse response, String message) throws IOException {
        writeError(response, 403, message);
    }

    public static void conflict(HttpResponse response, String message) throws IOException {
        writeError(response, 409, message);
    }

    public static void internalServerError(HttpResponse response, String message) throws IOException {
        writeError(response, 500, message);
    }

    private static void writeResponse(HttpResponse response, int statusCode, Object data) throws IOException {
        response.setStatusCode(statusCode);
        response.setContentType("application/json");
        addCorsHeaders(response);

        try {
            String body = objectMapper.writeValueAsString(data);
            BufferedWriter writer = response.getWriter();
            writer.write(body);
        } catch (JsonProcessingException e) {
            writeError(response, 500, "Error serializing response: " + e.getMessage());
        }
    }

    private static void writeError(HttpResponse response, int statusCode, String message) throws IOException {
        response.setStatusCode(statusCode);
        response.setContentType("application/json");
        addCorsHeaders(response);

        Map<String, String> errorBody = new HashMap<>();
        errorBody.put("error", message);

        try {
            String body = objectMapper.writeValueAsString(errorBody);
            BufferedWriter writer = response.getWriter();
            writer.write(body);
        } catch (JsonProcessingException e) {
            BufferedWriter writer = response.getWriter();
            writer.write("{\"error\":\"Internal server error\"}");
        }
    }

    private static void addCorsHeaders(HttpResponse response) {
        response.appendHeader("Access-Control-Allow-Origin", "*");
        response.appendHeader("Access-Control-Allow-Methods", "GET, POST, DELETE, PUT, OPTIONS");
        response.appendHeader("Access-Control-Allow-Headers", "Content-Type,Authorization");
    }
}
