package bank.adapters.jpa;

import bank.domain.*;
import bank.application.BlockedAccountRegistry;
import bank.application.TransferEventPublisher;
import bank.application.TransferNotificationListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import bank.adapters.jpa.entity.AccountEntity;
import bank.adapters.jpa.entity.TransactionEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import bank.ports.NotificationService;

@Service
public class SpringTransferService{
    private final SpringDataAccountRepository accounts;
    private final SpringDataTransactionRepository transactions;
    private final CommissionPolicy commissionPolicy;
    private final BlockedAccountRegistry blockedAccounts;
    private final TransferEventPublisher publisher;
    public SpringTransferService(
            SpringDataAccountRepository accounts,
            SpringDataTransactionRepository transactions,
            CommissionPolicy commissionPolicy,
            BlockedAccountRegistry blockedAccounts,
            NotificationService notificationService){
        this.accounts = accounts;
        this.transactions = transactions;
        this.commissionPolicy = commissionPolicy;
        this.blockedAccounts = blockedAccounts;
        this.publisher = new TransferEventPublisher();
        publisher.subscribe(
                new TransferNotificationListener(notificationService)
        );
    }
    private BigDecimal toMoney(double amount){
        return BigDecimal.valueOf(amount)
                .setScale(2, RoundingMode.HALF_UP);
    }
    @Transactional
    public void transfer(AccountNumber from,
                         AccountNumber to,
                         BigDecimal amount){

        if (from == null || to == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        if (amount == null || amount.signum() <= 0){
            throw new IllegalArgumentException("сумма должна быть положительной");
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (from.equals(to)){
            throw new IllegalArgumentException("нельзя перевести на тот же счет");
        }
        if (amount.compareTo(BigDecimal.valueOf(50_000)) > 0){
            throw new TransferLimitExceededException("превышен лимит перевода");
        }
        AccountEntity senderEntity;
        AccountEntity receiverEntity;

        if (from.value().compareTo(to.value()) < 0){
            senderEntity = accounts.findByNumberForUpdate(from.value()).orElse(null);
            receiverEntity = accounts.findByNumberForUpdate(to.value()).orElse(null);
        }
        else{
            receiverEntity = accounts.findByNumberForUpdate(to.value()).orElse(null);
            senderEntity = accounts.findByNumberForUpdate(from.value()).orElse(null);
        }
        if (senderEntity == null){
            throw new AccountNotFoundException("счет отправителя не найден");
        }
        if (receiverEntity == null){
            throw new AccountNotFoundException("счет получателя не найден");
        }
        if (blockedAccounts.isBlocked(from)){
            throw new BlockedAccountException("данный счет заблокирован");
        }
        BankAccount sender = AccountMapper.mapAccount(senderEntity);
        BankAccount receiver = AccountMapper.mapAccount(receiverEntity);
        BigDecimal commission = BigDecimal.valueOf(
                commissionPolicy.calculate(amount.doubleValue())
        ).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = amount.add(commission);
        sender.withdraw(totalAmount.doubleValue());
        receiver.deposit(amount.doubleValue());
        senderEntity.setBalance(toMoney(sender.getBalance()));
        receiverEntity.setBalance(toMoney(receiver.getBalance()));
        TransactionEntity operation = new TransactionEntity();
        operation.setFromAccount(from.value());
        operation.setToAccount(to.value());
        operation.setAmount(amount);
        operation.setCommission(commission);
        operation.setTransactionType(TransactionType.TRANSFER);
        operation.setStatus(TransactionStatus.SUCCESS);
        transactions.save(operation);
        Transaction event = new Transaction(
                operation.getId(),
                TransactionType.TRANSFER,
                from,
                amount.doubleValue(),
                TransactionStatus.SUCCESS
        );
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization(){
                    @Override
                    public void afterCommit(){
                        publisher.publish(event);
                    }
                }
        );
//        transactions.saveAndFlush(operation);
//        if (amount.compareTo(BigDecimal.valueOf(100)) == 0){
//            throw new IllegalStateException("искусственная ошибка");
//        }
    }
}