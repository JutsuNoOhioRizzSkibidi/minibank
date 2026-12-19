package bank.integration;

import bank.adapters.jpa.JpaTransferService;
import bank.domain.AccountNumber;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class JpaBankClient implements Runnable{
    private final int clientId;
    private final List<AccountNumber> accounts;
    private final JpaTransferService transferService;
    private final AtomicInteger successfulTransfers;
    private final AtomicInteger failedTransfers;
    private int deadlocks;
    private int conflicts;
    public JpaBankClient(int clientId,
                         List<AccountNumber> accounts,
                         JpaTransferService transferService,
                         AtomicInteger successfulTransfers,
                         AtomicInteger failedTransfers){
        this.clientId = clientId;
        this.accounts = accounts;
        this.transferService = transferService;
        this.successfulTransfers = successfulTransfers;
        this.failedTransfers = failedTransfers;
    }
    @Override
    public void run(){
        for (int i = 0; i < 200; i++){
            if (Thread.currentThread().isInterrupted()){
                break;
            }
            int fromIndex = (clientId + i) % accounts.size();
            int toIndex = (fromIndex + 1) % accounts.size();
            AccountNumber from = accounts.get(fromIndex);
            AccountNumber to = accounts.get(toIndex);
            if (clientId % 2 != 0){
                AccountNumber temp = from;
                from = to;
                to = temp;
            }
            double amount = 100;
            try{
                transferWithRetry(from, to, amount);
                successfulTransfers.incrementAndGet();
            }
            catch (RuntimeException e){
                failedTransfers.incrementAndGet();
                System.out.println("ошибка клиента " + clientId
                        + ": " + e.getMessage());
            }
        }
        System.out.println("клиент " + clientId
                + " завершил работу"
                + ", deadlock: " + deadlocks
                + ", конфликтов: " + conflicts);
    }
    private void transferWithRetry(AccountNumber from,
                                   AccountNumber to,
                                   double amount){
        for (int attempt = 1; attempt <= 3; attempt++){
            try{
                transferService.transfer(from, to, amount);
                return;
            }
            catch (RuntimeException e){
                Throwable cause = e;
                while (cause != null && !(cause instanceof SQLException)){
                    cause = cause.getCause();
                }
                if (!(cause instanceof SQLException sql)){
                    throw e;
                }
                String state = sql.getSQLState();
                if ("40P01".equals(state)){
                    deadlocks++;
                }
                else if ("40001".equals(state)){
                    conflicts++;
                }
                else{
                    throw e;
                }
                if (attempt == 3){
                    throw e;
                }
                System.out.println("повторная попытка перевода клиента "
                        + clientId);
            }
        }
    }
}