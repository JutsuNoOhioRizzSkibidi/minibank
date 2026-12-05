package bank.application;

import bank.domain.BlockedAccountException;
import bank.domain.InsufficientFundsException;
import bank.domain.TransferLimitExceededException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.CompletableFuture;

public class TransferDispatcher {
    private final ExecutorService executor;
    private final TransferApplicationService transferService;
    private final int delay;
    private final AtomicInteger received = new AtomicInteger();
    private final AtomicInteger submitted = new AtomicInteger();
    private final AtomicInteger completed = new AtomicInteger();
    private final AtomicInteger overloaded = new AtomicInteger();
    private final Set<String> workerThreads = ConcurrentHashMap.newKeySet();
    private final AtomicInteger waiting = new AtomicInteger();
    private final AtomicInteger maxWaiting = new AtomicInteger();

    public TransferDispatcher(
            ExecutorService executor,
            TransferApplicationService transferService){
        this(executor, transferService, 2);
    }
    public TransferDispatcher(
            ExecutorService executor,
            TransferApplicationService transferService,
            int delay){
        this.executor = executor;
        this.transferService = transferService;
        this.delay = delay;
    }
    public Future<TransferResult> submit(TransferRequest request){
        int number = received.incrementAndGet();
        waiting.incrementAndGet();
        Callable<TransferResult> task = () -> {
                waiting.decrementAndGet();
                String threadName = Thread.currentThread().getName();
                workerThreads.add(threadName);
                if (number <= 12){
                    System.out.println("заявка " + request.id() + ", поток: " + threadName);
                }
                try{
                    Thread.sleep(delay);
                    transferService.transfer(
                            request.from(),
                            request.to(),
                            request.amount()
                    );
                    return new TransferResult(
                            request.id(),
                            TransferStatus.SUCCESS,
                            "перевод выполнен"
                    );
                }
                catch (IllegalArgumentException
                       | InsufficientFundsException
                       | TransferLimitExceededException
                       | BlockedAccountException e){

                    return new TransferResult(
                            request.id(),
                            TransferStatus.REJECTED,
                            e.getMessage()
                    );
                }
                finally{
                    completed.incrementAndGet();
                }
        };
        try{
            Future<TransferResult> future = executor.submit(task);
            submitted.incrementAndGet();
            maxWaiting.accumulateAndGet(
                    waiting.get(),
                    Math::max
            );
            return future;
        }
        catch (RejectedExecutionException e){
            waiting.decrementAndGet();
            if (executor.isShutdown()){
                throw e;
            }
            overloaded.incrementAndGet();
            return CompletableFuture.completedFuture(
                    new TransferResult(
                            request.id(),
                            TransferStatus.REJECTED,
                            "исполнитель перегружен",
                            true
                    )
            );
        }
    }
    public int getReceived(){
        return received.get();
    }
    public int getSubmitted(){
        return submitted.get();
    }
    public int getWorkerCount(){
        return workerThreads.size();
    }
    public int getWaiting(){
        return waiting.get();
    }
    public int getMaxWaiting(){
        return maxWaiting.get();
    }
    public int getCompleted(){
        return completed.get();
    }
    public int getOverloaded(){return overloaded.get();}
}
