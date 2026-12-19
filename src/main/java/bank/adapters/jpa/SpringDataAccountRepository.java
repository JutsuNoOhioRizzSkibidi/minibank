package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SpringDataAccountRepository extends JpaRepository<AccountEntity, Long>{
    Optional<AccountEntity> findByAccountNumberAndClosedFalse(String accountNumber);
    List<AccountEntity> findAllByClosedFalse();
    long countByClosedFalse();
    Optional<AccountEntity> findByAccountNumber(String accountNumber);
    boolean existsByAccountNumber(String accountNumber);
}