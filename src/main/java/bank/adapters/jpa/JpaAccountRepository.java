package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import bank.domain.*;
import bank.ports.Repository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

public class JpaAccountRepository implements Repository<AccountNumber, BankAccount>{
    private final EntityManagerFactory factory;
    public JpaAccountRepository(EntityManagerFactory factory){
        this.factory = factory;
    }
    public BankAccount mapAccount(AccountEntity entity){
        AccountNumber number =
                new AccountNumber(entity.getAccountNumber());
        String owner = entity.getOwner();
        double balance = entity.getBalance().doubleValue();
        return switch (entity.getAccountType()){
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
                if (balance < 0){
                    account.withdraw(-balance);
                }
                yield account;
            }
        };
    }
    private void fillEntity(AccountEntity entity, BankAccount account){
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
    private BigDecimal toMoney(double amount){
        return BigDecimal.valueOf(amount)
                .setScale(2, RoundingMode.UNNECESSARY);
    }
    private AccountEntity findEntity(EntityManager entityManager,
                                     AccountNumber number){
        List<AccountEntity> result = entityManager.createQuery(
                        """
                        SELECT a FROM AccountEntity a
                        WHERE a.accountNumber = :number
                        """,
                        AccountEntity.class
                )
                .setParameter("number", number.value())
                .getResultList();
        if (result.isEmpty()){
            return null;
        }
        return result.getFirst();
    }
    public AccountEntity findByIdForUpdate(
            EntityManager entityManager,
            AccountNumber number){
        List<AccountEntity> result = entityManager.createQuery(
                        """
                        SELECT a FROM AccountEntity a
                        WHERE a.accountNumber = :number
                        AND a.closed = false
                        """,
                        AccountEntity.class
                )
                .setParameter("number", number.value())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        if (result.isEmpty()){
            return null;
        }
        return result.getFirst();
    }
    @Override
    public void create(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        try (EntityManager entityManager = factory.createEntityManager()){
            EntityTransaction transaction = entityManager.getTransaction();
            try{
                transaction.begin();
                if (findEntity(entityManager, account.getId()) != null){
                    throw new IllegalArgumentException("счет уже существует");
                }
                AccountEntity entity = new AccountEntity();
                fillEntity(entity, account);
                entity.setClosed(false);
                entityManager.persist(entity);
                transaction.commit();
            }
            catch (RuntimeException e){
                if (transaction.isActive()){
                    transaction.rollback();
                }

                throw e;
            }
        }
    }
    @Override
    public BankAccount findById(AccountNumber number){
        try (EntityManager entityManager = factory.createEntityManager()){
            List<AccountEntity> result = entityManager.createQuery(
                            """
                            SELECT a FROM AccountEntity a
                            WHERE a.accountNumber = :number
                            AND a.closed = false
                            """,
                            AccountEntity.class
                    )
                    .setParameter("number", number.value())
                    .getResultList();
            if (result.isEmpty()){
                return null;
            }
            return mapAccount(result.getFirst());
        }
    }
    @Override
    public List<BankAccount> findAll(){
        try (EntityManager entityManager = factory.createEntityManager()){
            return entityManager.createQuery(
                            """
                            SELECT a FROM AccountEntity a
                            WHERE a.closed = false
                            ORDER BY a.accountNumber
                            """,
                            AccountEntity.class
                    )
                    .getResultList()
                    .stream()
                    .map(this::mapAccount)
                    .toList();
        }
    }
    @Override
    public boolean existsById(AccountNumber number){
        return findById(number) != null;
    }
    @Override
    public int size(){
        try (EntityManager entityManager = factory.createEntityManager()){
            Long count = entityManager.createQuery(
                    """
                    SELECT COUNT(a) FROM AccountEntity a
                    WHERE a.closed = false
                    """,
                    Long.class
            ).getSingleResult();
            return Math.toIntExact(count);
        }
    }
    @Override
    public void save(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        try (EntityManager entityManager = factory.createEntityManager()){
            EntityTransaction transaction = entityManager.getTransaction();
            try{
                transaction.begin();

                AccountEntity entity = findEntity(
                        entityManager, account.getId()
                );

                if (entity == null){
                    entity = new AccountEntity();

                    fillEntity(entity, account);
                    entity.setClosed(false);

                    entityManager.persist(entity);
                }
                else{
                    if (entity.isClosed()){
                        throw new IllegalStateException("счет закрыт");
                    }
                    fillEntity(entity, account);
                }

                transaction.commit();
            }
            catch (RuntimeException e){
                if (transaction.isActive()){
                    transaction.rollback();
                }
                throw e;
            }
        }
    }
    @Override
    public boolean deleteById(AccountNumber number){
        try (EntityManager entityManager = factory.createEntityManager()){
            EntityTransaction transaction = entityManager.getTransaction();
            try{
                transaction.begin();

                AccountEntity entity = findEntity(
                        entityManager, number
                );
                if (entity == null || entity.isClosed()){
                    transaction.commit();
                    return false;
                }

                entity.setClosed(true);

                transaction.commit();

                return true;
            }
            catch (RuntimeException e){
                if (transaction.isActive()){
                    transaction.rollback();
                }
                throw e;
            }
        }
    }

}