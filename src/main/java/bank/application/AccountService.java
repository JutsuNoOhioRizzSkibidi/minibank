package bank.application;

import bank.ports.Repository;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.annotations.RequiresRole;

import java.util.Optional;

public class AccountService{
    private final Repository<AccountNumber, BankAccount> accounts;
    public AccountService(Repository<AccountNumber, BankAccount> accounts){
        this.accounts = accounts;
    }
    public void open(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть нулл");
        }
        accounts.create(account);
    }
    public Optional<BankAccount> find(AccountNumber number){
        return Optional.ofNullable(accounts.findById(number));
    }
    @RequiresRole("ADMIN")
    public boolean close(AccountNumber number){
        return accounts.deleteById(number);
    }
    public void deposit(AccountNumber number, double amount){
        BankAccount account = accounts.findById(number);
        if (account == null){
            throw new IllegalArgumentException("счет не найден");
        }
        account.deposit(amount);
        accounts.save(account);
    }
    public void withdraw(AccountNumber number, double amount){
        BankAccount account = accounts.findById(number);
        if (account == null){
            throw new IllegalArgumentException("счет не найден");
        }
        account.withdraw(amount);
        accounts.save(account);
    }
}