package bank.config;

import bank.adapters.ConsoleNotificationService;
import bank.adapters.InMemoryRepository;
import bank.adapters.jpa.SpringDataAccountRepository;
import bank.adapters.jpa.SpringJpaAccountRepository;
import bank.adapters.jpa.PostgresAccountNumberGenerator;
import bank.application.BankService;
import bank.application.BlockedAccountRegistry;
import bank.application.TransactionJournal;
import bank.application.TransferService;
import bank.application.AccountNumberGenerator;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.domain.CommissionPolicy;
import bank.domain.NoCommission;
import bank.domain.AccountFactory;
import bank.domain.DefaultAccountFactory;
import bank.domain.PercentCommission;
import bank.ports.NotificationService;
import bank.ports.Repository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class BankConfig{
    @Bean
    public Repository<AccountNumber, BankAccount> accountRepository(
            SpringDataAccountRepository repository){
        return new SpringJpaAccountRepository(repository);
    }
    @Bean
    public CommissionPolicy commissionPolicy(){return new NoCommission();}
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
            BlockedAccountRegistry blockedAccounts,
            AccountFactory accountFactory,
            AccountNumberGenerator numberGenerator){

        return new BankService(
                accounts,
                transferService,
                blockedAccounts,
                accountFactory,
                numberGenerator
        );
    }
    @Bean
    public AccountNumberGenerator accountNumberGenerator(
            JdbcTemplate jdbcTemplate){
        return new PostgresAccountNumberGenerator(jdbcTemplate);
    }
    @Bean
    public AccountFactory accountFactory(){
        return new DefaultAccountFactory();
    }
}