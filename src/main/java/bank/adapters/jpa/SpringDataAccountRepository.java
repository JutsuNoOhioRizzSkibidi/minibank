package bank.adapters.jpa;

import bank.adapters.jpa.entity.AccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface SpringDataAccountRepository extends JpaRepository<AccountEntity, Long>{
    Optional<AccountEntity> findByAccountNumberAndClosedFalse(String accountNumber);
    List<AccountEntity> findAllByClosedFalse();
    long countByClosedFalse();
    Optional<AccountEntity> findByAccountNumber(String accountNumber);
    boolean existsByAccountNumber(String accountNumber);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AccountEntity a WHERE a.accountNumber = :number AND a.closed = false")
    Optional<AccountEntity> findByNumberForUpdate(@Param("number") String number);
}