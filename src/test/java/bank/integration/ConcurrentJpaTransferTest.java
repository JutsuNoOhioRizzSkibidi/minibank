package bank.integration;

import bank.adapters.jpa.JpaAccountRepository;
import bank.adapters.jpa.JpaTransferService;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

public class ConcurrentJpaTransferTest {
    private DataSource dataSource;
    private JpaAccountRepository accounts;
    private JpaTransferService transferService;
    private static EntityManagerFactory factory;
    private final List<AccountNumber> numbers = List.of(
            new AccountNumber("1234567890"),
            new AccountNumber("1234567891"),
            new AccountNumber("1234567892"),
            new AccountNumber("1234567893"),
            new AccountNumber("1234567894")
    );
    @BeforeAll
    static void createFactory(){
        factory = TestJpaConfig.createEntityManagerFactory();
    }
    @AfterAll
    static void closeFactory(){
        if (factory != null){
            factory.close();
        }
    }
    @BeforeEach
    void setUp() throws SQLException{
        dataSource = TestDatabaseConfig.createDataSource();
        accounts = new JpaAccountRepository(factory);
        transferService = new JpaTransferService(
                factory, accounts
        );
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()){
            try (ResultSet result = statement.executeQuery(
                    "SELECT current_database()"
            )){
                if (!result.next() || !"bank_test".equals(result.getString(1))){
                    throw new IllegalStateException("подключена не тестовая база");
                }
            }

            statement.executeUpdate("TRUNCATE TABLE public.transactions, public.accounts RESTART IDENTITY");
        }
        accounts.create(new DebitAccount(numbers.get(0), "sanya", 100000));
        accounts.create(new DebitAccount(numbers.get(1), "sanya1", 100000));
        accounts.create(new DebitAccount(numbers.get(2), "sanya2", 100000));
        accounts.create(new DebitAccount(numbers.get(3), "sanya3", 100000));
        accounts.create(new DebitAccount(numbers.get(4), "sanya4", 100000));
    }
    private double totalBalance() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT SUM(balance) FROM accounts WHERE closed = FALSE"
             )){

            result.next();

            return result.getDouble(1);
        }
    }
    private int negativeBalances() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COUNT(*) FROM accounts WHERE balance < 0"
             )){
            result.next();
            return result.getInt(1);
        }
    }
    private int transactionCount() throws SQLException{
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COUNT(*) FROM transactions"
             )){
            result.next();
            return result.getInt(1);
        }
    }
    @Test
    void concurrentTransfers() throws Exception{
        double initialTotal = totalBalance();
        AtomicInteger successfulTransfers = new AtomicInteger();
        AtomicInteger failedTransfers = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(5);
        List<Future<?>> futures = new ArrayList<>();
        long start = System.nanoTime();
        try{
            for (int i = 0; i < 5; i++){
                JpaBankClient client = new JpaBankClient(
                        i, numbers, transferService,
                        successfulTransfers, failedTransfers
                );
                futures.add(executor.submit(client));
            }
            executor.shutdown();
            if (!executor.awaitTermination(5, TimeUnit.MINUTES)){
                fail("превышено время ожидания клиентов");
            }

            for (Future<?> future : futures){
                future.get();
            }
        }
        finally{
            executor.shutdownNow();
        }
        long end = System.nanoTime();
        double finalTotal = totalBalance();
        int successful = successfulTransfers.get();
        int failed = failedTransfers.get();
        int totalAttempts = 5 * 200;
        int operations = transactionCount();
        int negative = negativeBalances();

        System.out.println("=== ИТОГОВЫЙ ОТЧЕТ ===");
        System.out.println("начальный баланс: " + initialTotal);
        System.out.println("конечный баланс: " + finalTotal);
        System.out.println("успешных переводов: " + successful);
        System.out.println("неуспешных переводов: " + failed);
        System.out.println("всего попыток: " + totalAttempts);
        System.out.println("записей в журнале: " + operations);
        System.out.println("отрицательных балансов: " + negative);
        System.out.println("инвариант сохранен: "
                + (initialTotal == finalTotal));
        System.out.println("все потоки завершены: "
                + executor.isTerminated());
        System.out.printf("время выполнения: %.2f мс%n",
                (end - start) / 1000000.0);
        assertEquals(500000, initialTotal, 0.01);
        assertEquals(initialTotal, finalTotal, 0.01);
        assertEquals(totalAttempts, successful + failed);
        assertEquals(successful, operations);
        assertEquals(0, negative);
        assertEquals(0, failed);
        assertTrue(executor.isTerminated());
    }
    @Test
    void oppositeTransfers() throws Exception{
        AccountNumber first = numbers.get(0);
        AccountNumber second = numbers.get(1);
        double initialTotal = totalBalance();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch ready = new CountDownLatch(2);
        try{
            Future<?> firstClient = executor.submit(() -> {
                ready.countDown();
                start.await();
                for (int i = 0; i < 100; i++){
                    transferService.transfer(first, second, 100);
                }
                return null;
            });
            Future<?> secondClient = executor.submit(() -> {
                ready.countDown();
                start.await();
                for (int i = 0; i < 100; i++){
                    transferService.transfer(second, first, 100);
                }
                return null;
            });
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(
                    2, TimeUnit.MINUTES
            ), "возможен deadlock");

            firstClient.get();
            secondClient.get();
        }
        finally{
            executor.shutdownNow();
        }
        double finalTotal = totalBalance();
        System.out.println("=== ВСТРЕЧНЫЕ ПЕРЕВОДЫ ===");
        System.out.println("начальный баланс: " + initialTotal);
        System.out.println("конечный баланс: " + finalTotal);
        System.out.println("записей в журнале: " + transactionCount());
        System.out.println("потоки завершены: " + executor.isTerminated());
        assertEquals(initialTotal, finalTotal, 0.01);
        assertEquals(100000, accounts.findById(first).getBalance(), 0.01);
        assertEquals(100000, accounts.findById(second).getBalance(), 0.01);
        assertEquals(200, transactionCount());
        assertEquals(0, negativeBalances());
    }
}