package bank.adapters.web.dto;

import bank.domain.AccountType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateAccountRequest(
        @NotBlank(message = "имя владельца не может быть пустым")
        @Size(max = 200, message = "имя не должно превышать 200 символов")
        String owner,
        @NotNull(message = "тип счета обязателен")
        AccountType accountType,
        @NotNull(message = "начальный баланс обязателен")
        @PositiveOrZero(message = "баланс не может быть отрицательным")
        @Digits(integer = 17, fraction = 2,
                message = "некорректный формат суммы")
        BigDecimal initialBalance
){
}