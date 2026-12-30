package com.lakshan.order_service.handler;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

import java.util.HashMap;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.exception.PaymentFailedException;

import jakarta.persistence.EntityNotFoundException;

@RestControllerAdvice 
public class GlobalExceptionHandler {
    
    @ExceptionHandler (BusinessException.class)
    public ResponseEntity<String> handle(BusinessException e) {
        return ResponseEntity
            .status(BAD_REQUEST)
            .body(e.getMsg());

    }

    @ExceptionHandler (PaymentFailedException.class)
    public ResponseEntity<String> handle(PaymentFailedException e) {
        return ResponseEntity
            .status(BAD_GATEWAY)
            .body(e.getMessage());

    }

    @ExceptionHandler (EntityNotFoundException.class)
    public ResponseEntity<String> handle(EntityNotFoundException e) {
        return ResponseEntity
            .status(BAD_REQUEST)
            .body(e.getMessage());

    }

    @ExceptionHandler (MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handle(MethodArgumentNotValidException e) {

        var errors = new HashMap<String, String>();
        e.getBindingResult().getAllErrors().forEach(error -> {
            var filedName = ((FieldError) error).getField();
            var errorMessage = error.getDefaultMessage();
            errors.put(filedName, errorMessage);
        });

        return ResponseEntity
            .status(BAD_REQUEST)
            .body(new ErrorResponse(errors));

    }
}
