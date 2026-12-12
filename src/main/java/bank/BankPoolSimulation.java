package bank;

import bank.adapters.InMemoryRepository;
import bank.application.*;
import bank.domain.*;
import bank.ports.NotificationService;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;

public class BankPoolSimulation {
    public static void main(String[] args){
        List<BankAccount> accounts = List.of(
                new DebitAccount(new AccountNumber("1234567890"), "sanya", 100000),
                new DebitAccount(new AccountNumber("1234567891"), "sanya1", 100000),
                new DebitAccount(new AccountNumber("1234567892"), "sanya2", 100000),
                new DebitAccount(new AccountNumber("1234567893"), "sanya3", 100000),
                new DebitAccount(new AccountNumber("1234567894"), "sanya4", 100000)
        );

        InMemoryRepository<AccountNumber, BankAccount> repository =
                new InMemoryRepository<>();
        double initialTotal = 0;
        for (BankAccount account : accounts){
            repository.save(account);
            initialTotal = initialTotal + account.getBalance();
        }
//        boolean testError = args.length > 1
//                && args[1].equals("error");
        NotificationService notification = message -> {};
        TransferService transferService = new TransferService(
//                amount -> {
//                    if (amount == 123) {
//                        throw new IllegalStateException("тестовая техническая ошибка");
//                    }
//                    return 0;
//                },
//                testError ? amount -> {
//                    if (amount == 123){
//                        throw new IllegalStateException("тестовая техническая ошибка");
//                    }
//                    return 0;
//                } : new NoCommission(),
                new NoCommission(),
                notification, new BlockedAccountRegistry(),
                new TransactionJournal()
        );
        TransferApplicationService applicationService = new TransferApplicationService(repository, transferService);
        String mode = "fixed";
        if (args.length > 0){
            mode = args[0];
        }
        List<TransferRequest> requests = new ArrayList<>();
        for (int i = 1; i <= 1000; i++){
            int fromIndex = i % accounts.size();
            int toIndex = (fromIndex + 1) % accounts.size();
            AccountNumber from = accounts.get(fromIndex).getId();
            AccountNumber to = accounts.get(toIndex).getId();
            double amount = 100;
//            if (testError && i == 2){
//                amount = 123;
//            }
//            if (i == 2){
//                amount = 123;
//            }
            if (i % 100 == 0){
                amount = -100;
            }
            if (i % 100 == 1){
                to = new AccountNumber("9999999999");
            }
            requests.add(new TransferRequest(from, to, amount));
        }
        TransferDispatcher dispatcher;
        Map<Long, Future<TransferResult>> futures =
                new LinkedHashMap<>();
        List<TransferResult> results;
        System.out.println("режим работы: " + mode);
        long startTime = System.nanoTime();
        boolean workerTerminated;
        ScheduledExecutorService scheduler =
                Executors.newSingleThreadScheduledExecutor();
        ScheduledFuture<?> monitorTask = null;
        try (scheduler){
            ExecutorService executor = createExecutor(mode);
            try (executor){
                dispatcher = new TransferDispatcher(
                        executor,
                        applicationService,
                        mode.equals("overload") ? 50 : 2
                );
                ScheduledBankMonitor monitor = new ScheduledBankMonitor(
                        dispatcher,
                        accounts,
                        initialTotal
                );
                monitorTask = scheduler.scheduleAtFixedRate(
                        monitor,
                        0,
                        1,
                        TimeUnit.SECONDS
                );
                for (TransferRequest request : requests){
                    Future<TransferResult> future =
                            dispatcher.submit(request);
                    futures.put(request.id(), future);
                    if (dispatcher.getReceived() % 250 == 0){
                        System.out.println("поступило: "
                                + dispatcher.getReceived()
                                + ", передано: "
                                + dispatcher.getSubmitted()
                                + ", отклонено из-за перегрузки: "
                                + dispatcher.getOverloaded());
                    }
                }
                executor.shutdown();
                results = collectResults(futures);
            }
            finally{
                if (monitorTask != null){
                    monitorTask.cancel(false);
                }
            }
            workerTerminated = executor.isTerminated();
        }
        boolean monitorCancelled =
                monitorTask != null && monitorTask.isCancelled();
        boolean schedulerTerminated = scheduler.isTerminated();
        long endTime = System.nanoTime();
        double executionTime = (endTime - startTime) / 1_000_000.0;
        double expectedTotal = initialTotal;
        String finalReport;

        ExecutorService reportExecutor = Executors.newFixedThreadPool(2);
        try (reportExecutor){
            CompletableFuture<ReportPart> statisticsFuture =
                    CompletableFuture.supplyAsync(
                            () -> buildStatisticsReport(results, dispatcher),
                            reportExecutor
                    ).exceptionally(e -> new ReportPart(
                            "статистика недоступна: " + e.getMessage(),
                            false
                    ));
            CompletableFuture<ReportPart> bankFuture =
                    CompletableFuture.supplyAsync(
                            () -> buildBankReport(accounts, expectedTotal),
                            reportExecutor
                    ).exceptionally(e -> new ReportPart(
                            "состояние банка недоступно: " + e.getMessage(),
                            false
                    ));
            CompletableFuture<String> reportFuture =
                    statisticsFuture.thenCombine(
                            bankFuture,
                            (statistics, bank) -> {
                                boolean complete =
                                        statistics.complete() && bank.complete();

                                return statistics.text() + "\n"
                                        + bank.text() + "\n"
                                        + "отчет: "
                                        + (complete ? "полный" : "неполный");
                            }
                    );
            finalReport = reportFuture.join();
        }
        boolean reportTerminated = reportExecutor.isTerminated();
        System.out.println();
        System.out.println("=== ИТОГОВЫЙ ОТЧЕТ ===");
        System.out.println("режим: " + mode);
        System.out.println("уникальных потоков: " + dispatcher.getWorkerCount());
        System.out.println("максимум ожидающих задач: " + dispatcher.getMaxWaiting());
        System.out.printf("время выполнения: %.2f мс%n", executionTime);
        System.out.println();
        System.out.println(finalReport);
        boolean allTerminated = workerTerminated
                && schedulerTerminated
                && reportTerminated
                && monitorCancelled;
        System.out.println();
        System.out.println("=== GRACEFUL SHUTDOWN ===");
        System.out.println("исполнитель переводов завершен: "
                + workerTerminated);
        System.out.println("мониторинг отменен: "
                + monitorCancelled);
        System.out.println("планировщик завершен: "
                + schedulerTerminated);
        System.out.println("исполнитель отчетов завершен: "
                + reportTerminated);
        System.out.println("все заявки учтены: "
                + (results.size() == dispatcher.getReceived()));
        System.out.println("все принятые заявки завершены: "
                + (dispatcher.getCompleted() == dispatcher.getSubmitted()));
        System.out.println("ожидающих заявок: "
                + dispatcher.getWaiting());
        System.out.println("все исполнители завершены: "
                + allTerminated);
        System.out.println("корректное завершение: "
                + (allTerminated
                && results.size() == dispatcher.getReceived()
                && dispatcher.getCompleted() == dispatcher.getSubmitted()
                && dispatcher.getWaiting() == 0));
    }
    private static ReportPart buildStatisticsReport(
            List<TransferResult> results,
            TransferDispatcher dispatcher){
        int successful = 0;
        int rejected = 0;
        int errors = 0;
        int overloaded = 0;
        for (TransferResult result : results){
            if (result.overloaded()){
                overloaded++;
                continue;
            }
            switch (result.status()){
                case SUCCESS -> successful++;
                case REJECTED -> {
                    rejected++;
                    System.out.println("заявка " + result.requestId()
                            + " отклонена: " + result.message());
                }
                case ERROR -> {
                    errors++;
                    System.out.println("техническая ошибка заявки "
                            + result.requestId() + ": " + result.message());
                }
            }
        }
        boolean allResults = results.size() == dispatcher.getReceived()
                && successful + rejected + errors + overloaded == results.size();
        boolean acceptedOk = successful + rejected + errors
                == dispatcher.getSubmitted();
        boolean overloadOk = overloaded == dispatcher.getOverloaded();
        String text = "=== СТАТИСТИКА ЗАЯВОК ===\n"
                + "поступило заявок: " + dispatcher.getReceived() + "\n"
                + "передано исполнителю: " + dispatcher.getSubmitted() + "\n"
                + "завершено заявок: " + dispatcher.getCompleted() + "\n"
                + "ожидают обработки: " + dispatcher.getWaiting() + "\n"
                + "успешных переводов: " + successful + "\n"
                + "бизнес-отказов: " + rejected + "\n"
                + "технических ошибок: " + errors + "\n"
                + "отклонено из-за перегрузки: " + overloaded + "\n"
                + "получено результатов: " + results.size() + "\n"
                + "все результаты получены: " + allResults + "\n"
                + "принятые заявки учтены: " + acceptedOk + "\n"
                + "перегрузка учтена корректно: " + overloadOk + "\n";
        return new ReportPart(text, true);
    }
    private static ReportPart buildBankReport(
            List<BankAccount> accounts,
            double initialTotal){
//        if (!accounts.isEmpty()){
//            throw new IllegalStateException("тестовая ошибка получения баланса");
//        }
        double finalTotal = 0;
        for (BankAccount account : accounts){
            finalTotal = finalTotal + account.getBalance();
        }
        boolean invariantOk =
                Double.compare(initialTotal, finalTotal) == 0;
        String text = "=== СОСТОЯНИЕ БАНКА ===\n"
                + "начальный баланс: " + initialTotal + "\n"
                + "конечный баланс: " + finalTotal + "\n"
                + "разница: " + (finalTotal - initialTotal) + "\n"
                + "инвариант сохранен: " + invariantOk + "\n";
        return new ReportPart(text, true);
    }
    private static List<TransferResult> collectResults(
            Map<Long, Future<TransferResult>> futures){
        List<TransferResult> results = new ArrayList<>();
        boolean interrupted = false;
        try{
            for (Map.Entry<Long, Future<TransferResult>> entry
                    : futures.entrySet()){
                long id = entry.getKey();
                Future<TransferResult> future = entry.getValue();
                while (true){
                    try{
                        TransferResult result =
                                future.get(1, TimeUnit.SECONDS);

                        results.add(result);
                        break;
                    }
                    catch (ExecutionException e){
                        results.add(new TransferResult(
                                id,
                                TransferStatus.ERROR,
                                e.getCause().toString()
                        ));
                        break;
                    }
                    catch (TimeoutException e){
                        System.out.println("заявка " + id
                                + ": время ожидания истекло");
                    }
                    catch (InterruptedException e){
                        interrupted = true;
                        System.out.println("ожидание результата прервано");
                    }
                }
            }
        }
        finally{
            if (interrupted){
                Thread.currentThread().interrupt();
            }
        }
        return results;
    }
    private static ExecutorService createExecutor(String mode){
        return switch (mode){
            case "single" -> Executors.newSingleThreadExecutor();
            case "fixed" -> Executors.newFixedThreadPool(4);
            case "cached" -> Executors.newCachedThreadPool();
            case "overload" -> new ThreadPoolExecutor(
                    2,
                    2,
                    30,
                    TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(20),
                    new ThreadPoolExecutor.AbortPolicy()
            );
            default -> throw new IllegalArgumentException("неизвестный режим");
        };
    }
    private record ReportPart(String text, boolean complete){}

}
