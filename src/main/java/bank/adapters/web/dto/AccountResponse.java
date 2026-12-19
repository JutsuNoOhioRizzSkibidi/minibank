package bank.adapters.web.dto;

import bank.domain.*;
import java.math.BigDecimal;

public record AccountResponse(
        String accountNumber,
        String owner,
        AccountType accountType,
        BigDecimal balance
){
    public static AccountResponse fromDomain(BankAccount account){
        AccountType type = switch (account){
            case DebitAccount debit -> AccountType.DEBIT;
            case SavingsAccount savings -> AccountType.SAVINGS;
            case CreditAccount credit -> AccountType.CREDIT;
            default -> throw new IllegalArgumentException(
                    "неизвестный тип счета"
            );
        };
        return new AccountResponse(
                account.getId().value(),
                account.getOwner(),
                type,
                BigDecimal.valueOf(account.getBalance())
        );
    }
}