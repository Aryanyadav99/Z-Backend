package com.z.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

/** Safe, consistent error bodies: {"error": "..."}. Never echoes internals. */
@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private static ResponseEntity<Map<String, String>> err(HttpStatus s, String m) { return ResponseEntity.status(s).body(Map.of("error", m)); }

  @ExceptionHandler(AiUnavailableException.class) ResponseEntity<Map<String, String>> ai(AiUnavailableException e) { return err(HttpStatus.BAD_GATEWAY, e.getMessage()); }
  @ExceptionHandler(RateLimitedException.class) ResponseEntity<Map<String, String>> rate(RateLimitedException e) { return err(HttpStatus.TOO_MANY_REQUESTS, e.getMessage()); }
  @ExceptionHandler(NotFoundException.class) ResponseEntity<Map<String, String>> nf(NotFoundException e) { return err(HttpStatus.NOT_FOUND, e.getMessage()); }
  @ExceptionHandler(ApiException.class) ResponseEntity<Map<String, String>> api(ApiException e) { return err(e.status(), e.getMessage()); }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
    var f = e.getBindingResult().getFieldError();
    return err(HttpStatus.BAD_REQUEST, f == null ? "Invalid input" : f.getField() + ": " + f.getDefaultMessage());
  }
  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
  ResponseEntity<Map<String, String>> unreadable(Exception e) { return err(HttpStatus.BAD_REQUEST, "Invalid input"); }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Map<String, String>> other(Exception e) {
    log.error("Unhandled error: {}", e.getClass().getSimpleName(), e);
    return err(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
  }
}
