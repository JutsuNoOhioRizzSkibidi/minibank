
package bank;

import bank.adapters.InMemoryRepository;
import bank.application.*;
import bank.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

public class ConcurrentBankTest{
    private List<BankAccount> accounts;

    @BeforeEach
    void setUp(){
        accounts = List.of(
                new DebitAccount(new AccountNumber("1234567890"), "sanya", 100000),
                new DebitAccount(new AccountNumber("1234567891"), "sanya1", 100000),
                new DebitAccount(new AccountNumber("1234567892"), "sanya2", 100000),
                new DebitAccount(new AccountNumber("1234567893"), "sanya3", 100000),
                new DebitAccount(new AccountNumber("1234567894"), "sanya4", 100000)
        );
    }
    private TransferDispatcher createDispatcher(
            ExecutorService executor,
            CommissionPolicy commission){
        InMemoryRepository<AccountNumber, BankAccount> repository =
                new InMemoryRepository<>();
        for (BankAccount account : accounts){
            repository.save(account);
        }
        TransferService transferService = new TransferService(
                commission,
                message -> {},
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        TransferApplicationService applicationService =
                new TransferApplicationService(repository, transferService);

        return new TransferDispatcher(executor, applicationService);
    }
    private Map<Long, Future<TransferResult>> submitLoad(
            TransferDispatcher dispatcher){
        Map<Long, Future<TransferResult>> futures =
                new LinkedHashMap<>();
        for (int i = 1; i <= 1000; i++){
            AccountNumber from =
                    accounts.get(i % accounts.size()).getId();

            AccountNumber to =
                    accounts.get((i + 1) % accounts.size()).getId();

            double amount = 100;

            if (i % 100 == 0){
                amount = -100;
            }

            if (i % 100 == 1){
                to = new AccountNumber("9999999999");
            }

            TransferRequest request =
                    new TransferRequest(from, to, amount);

            futures.put(request.id(), dispatcher.submit(request));
        }
        return futures;
    }

    @Test
    void concurrentTransfersTest(){
        TransferDispatcher dispatcher;
        List<TransferResult> results;
        Map<Long, Future<TransferResult>> futures;
        try (ExecutorService executor =
                     Executors.newFixedThreadPool(4)){

            dispatcher = createDispatcher(executor, new NoCommission());

            futures = submitLoad(dispatcher);

            executor.shutdown();

            results = BankPoolSimulation.collectResults(futures);
        }

        double total = 0;

        for (BankAccount account : accounts){
            total = total + account.getBalance();
        }
        assertEquals(500000.0, total, 0.000001);
        assertEquals(1000, results.size());
        Set<Long> ids = new HashSet<>();

        int successful = 0;
        int rejected = 0;

        for (TransferResult result : results){
            assertTrue(ids.add(result.requestId()));
            assertFalse(result.overloaded());
            switch (result.status()){
                case SUCCESS -> successful++;
                case REJECTED -> rejected++;
                case ERROR -> fail("неожиданная техническая ошибка");
            }
        }

        assertEquals(futures.keySet(), ids);
        assertEquals(980, successful);
        assertEquals(20, rejected);
        assertEquals(1000, dispatcher.getReceived());
        assertEquals(1000, dispatcher.getSubmitted());
        assertEquals(1000, dispatcher.getCompleted());
        assertEquals(0, dispatcher.getOverloaded());
        assertEquals(0, dispatcher.getWaiting());
    }

    @Test
    void overloadTest() throws Exception{
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                1,
                1,
                0,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1),
                new ThreadPoolExecutor.AbortPolicy()
        );

        CountDownLatch workerStarted = new CountDownLatch(1);
        CountDownLatch releaseWorker = new CountDownLatch(1);
        try (executor){
            TransferDispatcher dispatcher =
                    createDispatcher(executor, new NoCommission());
            Future<TransferResult> businessFuture;
            Future<TransferResult> overloadFuture;
            TransferRequest businessRequest = new TransferRequest(
                    accounts.get(0).getId(),
                    accounts.get(1).getId(),
                    -100
            );
            TransferRequest overloadRequest = new TransferRequest(
                    accounts.get(0).getId(),
                    accounts.get(1).getId(),
                    100
            );

            executor.execute(() -> {
                workerStarted.countDown();
                try{
                    releaseWorker.await();
                }
                catch (InterruptedException e){
                    Thread.currentThread().interrupt();
                }
            });
            try{
                assertTrue(workerStarted.await(5, TimeUnit.SECONDS));

                businessFuture = dispatcher.submit(businessRequest);
                overloadFuture = dispatcher.submit(overloadRequest);

                assertEquals(1, executor.getQueue().size());
                assertEquals(1, dispatcher.getOverloaded());
            }
            finally{
                releaseWorker.countDown();
            }
            TransferResult businessResult =
                    businessFuture.get(5, TimeUnit.SECONDS);

            TransferResult overloadResult =
                    overloadFuture.get(5, TimeUnit.SECONDS);

            assertEquals(TransferStatus.REJECTED, businessResult.status());
            assertFalse(businessResult.overloaded());
            assertEquals(TransferStatus.REJECTED, overloadResult.status());
            assertTrue(overloadResult.overloaded());
            assertEquals(businessRequest.id(), businessResult.requestId());
            assertEquals(overloadRequest.id(), overloadResult.requestId());
            assertEquals(2, dispatcher.getReceived());
            assertEquals(1, dispatcher.getSubmitted());
            assertEquals(1, dispatcher.getCompleted());
            assertEquals(1, dispatcher.getOverloaded());
            assertEquals(0, dispatcher.getWaiting());
        }
        assertTrue(executor.isTerminated());
    }
    @Test
    void technicalErrorTest(){
        TransferDispatcher dispatcher;
        List<TransferResult> results;
        TransferRequest errorRequest = new TransferRequest(
                accounts.get(0).getId(),
                accounts.get(1).getId(),
                123
        );
        TransferRequest normalRequest = new TransferRequest(
                accounts.get(0).getId(),
                accounts.get(1).getId(),
                100
        );
        try (ExecutorService executor =
                     Executors.newSingleThreadExecutor()){

            dispatcher = createDispatcher(executor, amount -> {
                if (amount == 123){
                    throw new IllegalStateException("тестовая техническая ошибка");
                }

                return 0;
            });

            Map<Long, Future<TransferResult>> futures =
                    new LinkedHashMap<>();
            futures.put(errorRequest.id(), dispatcher.submit(errorRequest));
            futures.put(normalRequest.id(), dispatcher.submit(normalRequest));
            executor.shutdown();
            results = BankPoolSimulation.collectResults(futures);
        }
        assertEquals(2, results.size());
        assertEquals(errorRequest.id(), results.get(0).requestId());
        assertEquals(TransferStatus.ERROR, results.get(0).status());
        assertTrue(results.get(0).message()
                .contains("тестовая техническая ошибка"));
        assertEquals(normalRequest.id(), results.get(1).requestId());
        assertEquals(TransferStatus.SUCCESS, results.get(1).status());
        assertEquals(2, dispatcher.getCompleted());
        assertEquals(0, dispatcher.getOverloaded());
        assertEquals(99900.0, accounts.get(0).getBalance(), 0.000001);
        assertEquals(100100.0, accounts.get(1).getBalance(), 0.000001);
    }
    @Test
    void consistentSnapshotTest() throws Exception{
        try (ExecutorService executor =
                     Executors.newFixedThreadPool(4)){
            TransferDispatcher dispatcher =
                    createDispatcher(executor, new NoCommission());
            ScheduledBankMonitor monitor = new ScheduledBankMonitor(
                    dispatcher,
                    accounts,
                    500000.0
            );
            Map<Long, Future<TransferResult>> futures =
                    submitLoad(dispatcher);
            for (int i = 0; i < 50; i++){
                double total = monitor.snapshotTotal();

                assertEquals(500000.0, total, 0.000001);

                Thread.sleep(1);
            }

            executor.shutdown();
            BankPoolSimulation.collectResults(futures);
            assertEquals(500000.0, monitor.snapshotTotal(), 0.000001);
        }
    }
    @Test
    void gracefulShutdownTest(){
        checkShutdown("single", "error");
        checkShutdown("overload");
    }
    private void checkShutdown(String... args){
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        try (PrintStream output =
                     new PrintStream(buffer, true, StandardCharsets.UTF_8)){

            System.setOut(output);

            BankPoolSimulation.main(args);
        }
        finally{
            System.setOut(originalOut);
        }
        String report = buffer.toString(StandardCharsets.UTF_8);
        System.out.println(report);
        assertTrue(report.contains("исполнитель переводов завершен: true"));
        assertTrue(report.contains("мониторинг отменен: true"));
        assertTrue(report.contains("планировщик завершен: true"));
        assertTrue(report.contains("исполнитель отчетов завершен: true"));
        assertTrue(report.contains("все заявки учтены: true"));
        assertTrue(report.contains("все принятые заявки завершены: true"));
        assertTrue(report.contains("ожидающих заявок: 0"));
        assertTrue(report.contains("получено результатов: 1000"));
        assertTrue(report.contains("инвариант сохранен: true"));
        assertTrue(report.contains("отчет: полный"));
        assertTrue(report.contains("корректное завершение: true"));
        if (args.length > 1 && args[1].equals("error")){
            assertTrue(report.contains("технических ошибок: 1"));
        }
    }
}
