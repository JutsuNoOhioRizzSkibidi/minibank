package bank;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class VirtualThreadsExperiment{
    private static final int TASKS = 1000;
    private static final int DELAY = 20;

    public static void main(String[] args){
        System.out.println("=== ЭКСПЕРИМЕНТ С ПОТОКАМИ ===");
        System.out.println("количество задач: " + TASKS);
        System.out.println("задержка: " + DELAY + " мс");
        runExperiment(
                "FixedThreadPool",
                Executors.newFixedThreadPool(4)
        );
        runExperiment(
                "Virtual Threads",
                Executors.newVirtualThreadPerTaskExecutor()
        );
    }
    private static void runExperiment(
            String name,
            ExecutorService executor){

        AtomicInteger completed = new AtomicInteger();
        long startTime = System.nanoTime();

        try (executor){
            for (int i = 0; i < TASKS; i++){
                executor.submit(() -> {
                    try{
                        Thread.sleep(DELAY);
                        completed.incrementAndGet();
                    }
                    catch (InterruptedException e){
                        Thread.currentThread().interrupt();
                        System.out.println("задача прервана");
                    }
                });
            }
        }

        long endTime = System.nanoTime();
        double executionTime =
                (endTime - startTime) / 1_000_000.0;
        System.out.println();
        System.out.println("режим: " + name);
        System.out.println("завершено задач: " + completed.get());
        System.out.printf("время выполнения: %.2f мс%n", executionTime);
        System.out.println("все задачи выполнены: "
                + (completed.get() == TASKS));
        System.out.println("исполнитель завершен: "
                + executor.isTerminated());
    }
}
