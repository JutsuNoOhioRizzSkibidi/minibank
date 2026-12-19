package bank.adapters.web.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank
        @Pattern(regexp = "\\d{10}")
        String fromId,
        @NotBlank
        @Pattern(regexp = "\\d{10}")
        String toId,
        @NotNull
        @Positive
        @Digits(integer = 17, fraction = 2)
        BigDecimal amount
){
}