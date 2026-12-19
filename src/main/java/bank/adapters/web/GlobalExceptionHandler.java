package bank.adapters.web;

import bank.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler{
    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(
            AccountNotFoundException e){
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", e.getMessage()));
    }
    @ExceptionHandler({
            InsufficientFundsException.class,
            BlockedAccountException.class,
            TransferLimitExceededException.class
    })
    public ResponseEntity<Map<String, String>> handleConflict(
            RuntimeException e){
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", e.getMessage()));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(
            IllegalArgumentException e){
        return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
    }
}