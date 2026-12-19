package bank.adapters.jpa;

import bank.adapters.jpa.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataTransactionRepository
        extends JpaRepository<TransactionEntity, Long>{
}