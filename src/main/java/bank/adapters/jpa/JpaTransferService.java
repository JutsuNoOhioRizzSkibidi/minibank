package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import bank.adapters.jpa.entity.TransactionEntity;
import bank.domain.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class JpaTransferService{
    private final EntityManagerFactory factory;
    private final JpaAccountRepository accounts;

    public JpaTransferService(EntityManagerFactory factory,
                              JpaAccountRepository accounts){
        this.factory = factory;
        this.accounts = accounts;
    }
    public void transfer(AccountNumber from,
                         AccountNumber to,
                         double amount){
        if (!Double.isFinite(amount) || amount <= 0){
            throw new IllegalArgumentException("сумма должна быть положительной");
        }
        if (from.equals(to)){
            throw new IllegalArgumentException("нельзя переводить самому себе");
        }
        try (EntityManager entityManager = factory.createEntityManager()){
            EntityTransaction transaction = entityManager.getTransaction();
            try{
                transaction.begin();
                AccountEntity senderEntity;
                AccountEntity receiverEntity;
                if (from.value().compareTo(to.value()) < 0){
                    senderEntity = accounts.findByIdForUpdate(entityManager, from);
                    receiverEntity = accounts.findByIdForUpdate(entityManager, to);
                }
                else{
                    receiverEntity = accounts.findByIdForUpdate(entityManager, to);
                    senderEntity = accounts.findByIdForUpdate(entityManager, from);
                }
                if (senderEntity == null){
                    throw new IllegalArgumentException("счет отправителя не найден");
                }
                if (receiverEntity == null){
                    throw new IllegalArgumentException("счет получателя не найден");
                }

                BankAccount sender = accounts.mapAccount(senderEntity);
                BankAccount receiver = accounts.mapAccount(receiverEntity);
                sender.withdraw(amount);
                receiver.deposit(amount);
                senderEntity.setBalance(toMoney(sender.getBalance()));
                receiverEntity.setBalance(toMoney(receiver.getBalance()));
                TransactionEntity operation = new TransactionEntity();
                operation.setFromAccount(from.value());
                operation.setToAccount(to.value());
                operation.setAmount(toMoney(amount));
                operation.setCommission(toMoney(0));
                operation.setTransactionType(TransactionType.TRANSFER);
                operation.setStatus(TransactionStatus.SUCCESS);
                entityManager.persist(operation);
                transaction.commit();
//                entityManager.persist(operation);
//                entityManager.flush();
//                if (amount == 100){
//                    throw new IllegalStateException("искусственная ошибка");
//                }
//                transaction.commit();
                System.out.println("commit выполнен");
            }
            catch (RuntimeException e){
                if (transaction.isActive()){
                    transaction.rollback();
                    System.out.println("rollback выполнен");
                }
                throw e;
            }
        }
    }
    private BigDecimal toMoney(double amount){
        return BigDecimal.valueOf(amount)
                .setScale(2, RoundingMode.UNNECESSARY);
    }
}