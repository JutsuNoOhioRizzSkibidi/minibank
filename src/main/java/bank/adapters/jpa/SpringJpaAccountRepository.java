package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.ports.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public class SpringJpaAccountRepository implements Repository<AccountNumber, BankAccount>{
    private final SpringDataAccountRepository repository;
    public SpringJpaAccountRepository(SpringDataAccountRepository repository){
        this.repository = repository;
    }
    @Override
    public BankAccount findById(AccountNumber number){
        return repository.findByAccountNumberAndClosedFalse(number.value())
                .map(AccountMapper::mapAccount)
                .orElse(null);
    }
    @Override
    public List<BankAccount> findAll(){
        return repository.findAllByClosedFalse()
                .stream()
                .map(AccountMapper::mapAccount)
                .toList();
    }
    @Override
    public boolean existsById(AccountNumber number){
        return repository.findByAccountNumberAndClosedFalse(number.value())
                .isPresent();
    }
    @Override
    public int size(){
        return Math.toIntExact(repository.countByClosedFalse());
    }
    @Override
    @Transactional
    public void create(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        if (repository.existsByAccountNumber(account.getId().value())){
            throw new IllegalArgumentException("счет уже существует");
        }
        AccountEntity entity = new AccountEntity();
        AccountMapper.fillEntity(entity, account);
        entity.setClosed(false);
        repository.save(entity);
    }
    @Override
    @Transactional
    public void save(BankAccount account){
        if (account == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        AccountEntity entity = repository
                .findByAccountNumber(account.getId().value())
                .orElseGet(AccountEntity::new);
        if (entity.isClosed()){
            throw new IllegalStateException("счет закрыт");
        }
        AccountMapper.fillEntity(entity, account);
        repository.save(entity);
    }
    @Override
    @Transactional
    public boolean deleteById(AccountNumber number){
        AccountEntity entity = repository
                .findByAccountNumberAndClosedFalse(number.value())
                .orElse(null);
        if (entity == null){
            return false;
        }
        entity.setClosed(true);
        return true;
    }
}