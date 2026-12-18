package bank;

import bank.adapters.jdbc.DatabaseConfig;
import bank.adapters.jdbc.JdbcAccountRepository;
import bank.application.AccountService;
import bank.domain.*;
import bank.ports.Repository;
import javax.sql.DataSource;
import bank.adapters.jdbc.JdbcTransferService;
import bank.adapters.jdbc.JdbcTransactionRepository;
import bank.adapters.jdbc.JdbcAccountService;

public class TestJdbc{
    public static void main(String[] args){
        DataSource dataSource = DatabaseConfig.createDataSource();
        JdbcAccountRepository accounts =
                new JdbcAccountRepository(dataSource);
        AccountService accountService = new AccountService(accounts);
        JdbcTransactionRepository transactions =
                new JdbcTransactionRepository();
        JdbcTransferService transferService =
                new JdbcTransferService(dataSource, accounts, transactions);
        JdbcAccountService jdbcAccountService =
                new JdbcAccountService(dataSource, accounts, transactions);

        if (args.length > 0 && args[0].equals("create")){
            accountService.open(new DebitAccount(
                    new AccountNumber("1234567890"), "sanya", 1000
            ));
            accountService.open(new SavingsAccount(
                    new AccountNumber("1234567891"), "sanya1", 2000, 500
            ));
            accountService.open(new CreditAccount(
                    new AccountNumber("1234567892"), "sanya2", 3000, 5000
            ));
        }
        if (args.length > 0 && args[0].equals("deposit")){
            jdbcAccountService.deposit(
                    new AccountNumber("1234567890"), 500
            );
            System.out.println("пополнение выполнено");
        }
        if (args.length > 0 && args[0].equals("withdraw")){
            jdbcAccountService.withdraw(
                    new AccountNumber("1234567890"), 300
            );
            System.out.println("списание выполнено");
        }
        if (args.length > 0 && args[0].equals("invalidWithdraw")){
            try{
                jdbcAccountService.withdraw(
                        new AccountNumber("1234567890"), 10000
                );
            }
            catch (InsufficientFundsException e){
                System.out.println("ошибка: " + e.getMessage());
            }
        }
        if (args.length > 0 && args[0].equals("invalidDeposit")){
            try{
                jdbcAccountService.deposit(
                        new AccountNumber("1234567890"), -500
                );
            }
            catch (IllegalArgumentException e){
                System.out.println("ошибка: " + e.getMessage());
            }
        }
        if (args.length > 0 && args[0].equals("closedDeposit")){
            try{
                jdbcAccountService.deposit(
                        new AccountNumber("1234567892"), 500
                );
            }
            catch (IllegalArgumentException e){
                System.out.println("ошибка: " + e.getMessage());
            }
        }
        if (args.length > 0 && args[0].equals("transfer")){
            transferService.transfer(
                    new AccountNumber("1234567890"),
                    new AccountNumber("1234567891"),
                    500
            );
            System.out.println("перевод успешно выполнен");
        }
        if (args.length > 0 && args[0].equals("close")){
            boolean closed = accounts.deleteById(
                    new AccountNumber("1234567892")
            );

            System.out.println("счет закрыт: " + closed);
        }

        System.out.println("=== ВСЕ СЧЕТА ===");

        for (BankAccount account : accounts.findAll()){
            System.out.println(account);
        }
        System.out.println("количество счетов: " + accounts.size());
        System.out.println("найденный счет: " + accountService.find(
                new AccountNumber("1234567890")
        ));
        System.out.println("несуществующий счет: " + accountService.find(
                new AccountNumber("1234567899")
        ));
    }
}