package bank.application;

import bank.domain.AccountNumber;
import java.util.concurrent.atomic.AtomicLong;

public class AccountNumberGenerator{
    private final AtomicLong counter = new AtomicLong(1234567890L);
    public AccountNumber generate(){
        long number = counter.getAndIncrement();

        if (number > 9999999999L){
            throw new IllegalStateException("номера счетов закончились");
        }
        return new AccountNumber(String.valueOf(number));
    }
}