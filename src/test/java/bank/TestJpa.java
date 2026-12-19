package bank;

import bank.adapters.jpa.JpaConfig;
import bank.adapters.jpa.JpaAccountRepository;
import bank.application.AccountService;
import bank.domain.*;
import jakarta.persistence.EntityManagerFactory;
import bank.adapters.jpa.JpaTransferService;

public class TestJpa{
    public static void main(String[] args){
        try (EntityManagerFactory factory =
                     JpaConfig.createEntityManagerFactory()){
            JpaAccountRepository accounts =
                    new JpaAccountRepository(factory);
            AccountService accountService =
                    new AccountService(accounts);
            JpaTransferService transferService =
                    new JpaTransferService(factory, accounts);
            if (args.length > 0 && args[0].equals("create")){
                accountService.open(new DebitAccount(
                        new AccountNumber("1234567893"),
                        "sanya3",
                        5000
                ));
                System.out.println("счет успешно создан через JPA");
            }
            if (args.length > 0 && args[0].equals("update")){
                BankAccount account = accounts.findById(
                        new AccountNumber("1234567893")
                );
                account.deposit(1000);
                accounts.save(account);
                System.out.println("баланс успешно обновлен через JPA");
            }
            if (args.length > 0 && args[0].equals("close")){
                boolean closed = accounts.deleteById(
                        new AccountNumber("1234567893")
                );
                System.out.println("счет закрыт: " + closed);
            }
            if (args.length > 0 && args[0].equals("transfer")){
                transferService.transfer(
                        new AccountNumber("1234567890"),
                        new AccountNumber("1234567891"),
                        200
                );
                System.out.println("перевод через JPA успешно выполнен");
            }
            if (args.length > 0 && args[0].equals("invalidTransfer")){
                try{
                    transferService.transfer(
                            new AccountNumber("1234567890"),
                            new AccountNumber("1234567891"),
                            1000
                    );
                }
                catch (InsufficientFundsException e){
                    System.out.println("ошибка: " + e.getMessage());
                }
            }
//            if (args.length > 0 && args[0].equals("rollback")){
//                try{
//                    transferService.transfer(
//                            new AccountNumber("1234567890"),
//                            new AccountNumber("1234567891"),
//                            100
//                    );
//                }
//                catch (IllegalStateException e){
//                    System.out.println("ошибка: " + e.getMessage());
//                }
//            }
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
            System.out.println("закрытый счет: " + accountService.find(
                    new AccountNumber("1234567892")
            ));
        }
    }
}