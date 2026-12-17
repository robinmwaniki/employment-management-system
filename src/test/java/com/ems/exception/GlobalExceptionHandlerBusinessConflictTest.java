package com.ems.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerBusinessConflictTest {

    @Test
    void mapsBusinessInvariantConflictToHttp409() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        ResponseEntity<ApiError> response = handler.handleBusinessConflict(
                new BusinessConflictException("The last enabled administrator cannot be removed."));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("The last enabled administrator cannot be removed.",
                response.getBody().getMessage());
        assertEquals(false, response.getBody().isSuccess());
    }
}
