package bank.config;

import bank.adapters.ConsoleNotificationService;
import bank.adapters.InMemoryRepository;
import bank.application.BankService;
import bank.application.BlockedAccountRegistry;
import bank.application.TransactionJournal;
import bank.application.TransferService;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CommissionPolicy;
import bank.domain.NoCommission;
import bank.ports.NotificationService;
import bank.ports.Repository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BankConfig{
    @Bean
    public Repository<AccountNumber, BankAccount> accountRepository(){
        return new InMemoryRepository<>();
    }
    @Bean
    public CommissionPolicy commissionPolicy(){
        return new NoCommission();
    }
    @Bean
    public NotificationService notificationService(){
        return new ConsoleNotificationService();
    }
    @Bean
    public BlockedAccountRegistry blockedAccountRegistry(){
        return new BlockedAccountRegistry();
    }
    @Bean
    public TransactionJournal transactionJournal(){
        return new TransactionJournal();
    }
    @Bean
    public TransferService transferService(
            CommissionPolicy commissionPolicy,
            NotificationService notificationService,
            BlockedAccountRegistry blockedAccounts,
            TransactionJournal journal){
        return new TransferService(
                commissionPolicy,
                notificationService,
                blockedAccounts,
                journal
        );
    }
    @Bean
    public BankService bankService(
            Repository<AccountNumber, BankAccount> accounts,
            TransferService transferService,
            BlockedAccountRegistry blockedAccounts){

        return new BankService(
                accounts,
                transferService,
                blockedAccounts
        );
    }
}