package com.example.gps.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Xu ly loi toan cuc cho tat ca REST endpoint.
 *
 * <p>Dam bao khi co loi, API tra ve JSON co cau truc ro rang thay vi
 * HTTP 500 voi stack trace khong ro rang.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Loi parse JSON: body sai dinh dang hoac khong phai mang.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBadJson(HttpMessageNotReadableException ex) {
        return new ErrorResponse(
                "INVALID_JSON",
                "Body phai la mang GpsPoint JSON hop le. Chi tiet: " + ex.getMostSpecificCause().getMessage());
    }

    /**
     * Loi vehicleProfile khong hop le (enum khong tim thay).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return new ErrorResponse(
                "INVALID_PARAM",
                "Tham so '" + ex.getName() + "' khong hop le: '" + ex.getValue()
                        + "'. Cac gia tri chap nhan: MAC_DINH, XE_MAY, O_TO, TAU_HOA");
    }

    /**
     * Loi validation (@Valid, @Size, ...).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .findFirst()
                .orElse(ex.getMessage());
        return new ErrorResponse("VALIDATION_ERROR", detail);
    }

    /**
     * Loi IllegalArgumentException tu pipeline (vi du: dau vao rong sau filter).
     */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleIllegalArg(IllegalArgumentException ex) {
        return new ErrorResponse("INVALID_INPUT", ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorResponse handleIllegalState(IllegalStateException ex) {
        return new ErrorResponse("SERVICE_UNAVAILABLE", ex.getMessage());
    }

    /**
     * Loi HTTP co chu dinh tu controller/service (vi du persistence chua bat).
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        return ResponseEntity.status(status).body(new ErrorResponse(
                status.name(),
                ex.getReason() != null ? ex.getReason() : ex.getMessage()));
    }

    /**
     * Loi ngoai y muon trong pipeline (fallback chung).
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleGeneral(Exception ex) {
        return new ErrorResponse(
                "PIPELINE_ERROR",
                "Loi xu ly pipeline: " + ex.getMessage());
    }

    /**
     * Cau truc loi chuan tra ve tu API.
     *
     * @param code    Ma loi ngan gon (vi du INVALID_JSON)
     * @param message Mo ta loi cho nguoi dung/dev
     */
    public record ErrorResponse(String code, String message) {}
}
