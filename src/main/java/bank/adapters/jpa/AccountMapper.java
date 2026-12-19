package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import bank.domain.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class AccountMapper{
    public static BankAccount mapAccount(AccountEntity entity) {
        AccountNumber number =
                new AccountNumber(entity.getAccountNumber());
        String owner = entity.getOwner();
        double balance = entity.getBalance().doubleValue();
        return switch (entity.getAccountType()) {
            case DEBIT -> new DebitAccount(
                    number, owner, balance
            );
            case SAVINGS -> new SavingsAccount(
                    number, owner, balance,
                    entity.getMinimumBalance().doubleValue()
            );
            case CREDIT -> {
                CreditAccount account = new CreditAccount(
                        number, owner, Math.max(balance, 0),
                        entity.getCreditLimit().doubleValue()
                );
                if (balance < 0) {
                    account.withdraw(-balance);
                }
                yield account;
            }
        };
    }
    public static void fillEntity(AccountEntity entity, BankAccount account){
        entity.setAccountNumber(account.getId().value());
        entity.setOwner(account.getOwner());
        entity.setBalance(toMoney(account.getBalance()));
        entity.setMinimumBalance(null);
        entity.setCreditLimit(null);
        if (account instanceof DebitAccount){
            entity.setAccountType(AccountType.DEBIT);
        }
        else if (account instanceof SavingsAccount savings){
            entity.setAccountType(AccountType.SAVINGS);
            entity.setMinimumBalance(toMoney(savings.getMinimumBalance()));
        }
        else if (account instanceof CreditAccount credit){
            entity.setAccountType(AccountType.CREDIT);
            entity.setCreditLimit(toMoney(credit.getCreditLimit()));
        }
        else{
            throw new IllegalArgumentException("неизвестный тип счета");
        }
    }
    private static BigDecimal toMoney(double amount){
        return BigDecimal.valueOf(amount)
                .setScale(2, RoundingMode.UNNECESSARY);
    }
}