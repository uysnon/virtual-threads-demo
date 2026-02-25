package uysnon.virtualthreads.service;

import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.stream.IntStream;

/**
 * Сервис обработки задач с использованием виртуальных потоков.
 *
 * <p>Демонстрирует преимущества виртуальных потоков при обработке
 * большого количества I/O-bound задач. Включает метрики Prometheus
 * для мониторинга производительности.</p>
 *
 * <h2>Метрики:</h2>
 * <ul>
 *   <li>tasks_processed_total - счётчик обработанных задач</li>
 *   <li>tasks_processing_time - время обработки задач</li>
 *   <li>virtual_threads_active - количество активных виртуальных потоков</li>
 * </ul>
 */
@Slf4j
@Service
public class TaskProcessingService {
    private final ExecutorService virtualThreadExecutor;
    private final Counter tasksProcessedCounter;
    private final Counter tasksFailedCounter;
    private final Timer processingTimer;
    private final MeterRegistry meterRegistry;

    /**
     * Конструктор сервиса с внедрением зависимостей.
     *
     * @param virtualThreadExecutor executor для виртуальных потоков
     * @param meterRegistry реестр метрик Micrometer
     */
    public TaskProcessingService(ExecutorService virtualThreadExecutor,
                                 MeterRegistry meterRegistry) {
        this.virtualThreadExecutor = virtualThreadExecutor;
        this.meterRegistry = meterRegistry;

        // Регистрация метрик Prometheus
        this.tasksProcessedCounter = Counter.builder("tasks_processed_total")
                .description("Total number of successfully processed tasks")
                .tag("service", "task-processing")
                .register(meterRegistry);

        this.tasksFailedCounter = Counter.builder("tasks_failed_total")
                .description("Total number of failed tasks")
                .tag("service", "task-processing")
                .register(meterRegistry);

        this.processingTimer = Timer.builder("tasks_processing_time")
                .description("Time spent processing tasks")
                .tag("service", "task-processing")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);
    }

    /**
     * Обрабатывает batch задач параллельно с использованием виртуальных потоков.
     *
     * <p>Каждая задача выполняется в отдельном виртуальном потоке.
     * Метод демонстрирует, как виртуальные потоки эффективно обрабатывают
     * блокирующие I/O операции.</p>
     *
     * @param taskCount количество задач для обработки
     * @param delayMs задержка (симуляция I/O) в миллисекундах
     * @return результат обработки с метриками
     */
    @Timed(value = "batch_processing", description = "Batch processing time")
    public BatchResult processBatch(int taskCount, long delayMs) {
        log.info("Starting batch processing: {} tasks with {}ms delay each", taskCount, delayMs);

        Instant start = Instant.now();
        List<Future<TaskResult>> futures = new ArrayList<>();

        // Создаём задачи для обработки в виртуальных потоках
        IntStream.range(0, taskCount).forEach(taskId -> {
            Future<TaskResult> future = virtualThreadExecutor.submit(() ->
                    processTask(taskId, delayMs)
            );
            futures.add(future);
        });

        // Собираем результаты
        List<TaskResult> results = new ArrayList<>();
        int successCount = 0;
        int failCount = 0;

        for (Future<TaskResult> future : futures) {
            try {
                TaskResult result = future.get(30, TimeUnit.SECONDS);
                results.add(result);
                if (result.success()) {
                    successCount++;
                    tasksProcessedCounter.increment();
                } else {
                    failCount++;
                    tasksFailedCounter.increment();
                }
            } catch (Exception e) {
                failCount++;
                tasksFailedCounter.increment();
                log.error("Task execution failed", e);
            }
        }

        Duration totalTime = Duration.between(start, Instant.now());

        log.info("Batch completed: {} successful, {} failed, total time: {}ms",
                successCount, failCount, totalTime.toMillis());

        return new BatchResult(
                taskCount,
                successCount,
                failCount,
                totalTime.toMillis(),
                results
        );
    }

    /**
     * Обрабатывает одну задачу с симуляцией I/O операции.
     *
     * <p>Виртуальный поток будет "отмонтирован" во время Thread.sleep(),
     * позволяя carrier thread выполнять другие виртуальные потоки.</p>
     *
     * @param taskId идентификатор задачи
     * @param delayMs задержка в миллисекундах
     * @return результат выполнения задачи
     */
    private TaskResult processTask(int taskId, long delayMs) {
        Timer.Sample sample = Timer.start(meterRegistry);
        String threadInfo = Thread.currentThread().toString();

        log.debug("Task {} started on thread: {}", taskId, threadInfo);

        try {
            // Симулируем I/O операцию (например, запрос к БД или внешнему API)
            // Во время sleep() виртуальный поток освобождает carrier thread
            Thread.sleep(delayMs);

            // Симуляция какой-то полезной работы
            String result = "Task " + taskId + " completed by " + threadInfo;

            sample.stop(processingTimer);
            log.debug("Task {} completed", taskId);

            return new TaskResult(taskId, true, result, threadInfo);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Task {} interrupted", taskId);
            return new TaskResult(taskId, false, "Interrupted", threadInfo);
        }
    }

    /**
     * Демонстрирует разницу между обычными и виртуальными потоками.
     *
     * @param taskCount количество задач
     * @param delayMs задержка на задачу
     * @return сравнительный результат
     */
    public ComparisonResult compareThreadTypes(int taskCount, long delayMs) {
        log.info("Comparing platform threads vs virtual threads");

        // Тест с виртуальными потоками
        long virtualStart = System.currentTimeMillis();
        try (ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<? extends Future<?>> futures = IntStream.range(0, taskCount)
                    .mapToObj(i -> virtualExecutor.submit(() -> simulateWork(delayMs)))
                    .toList();

            for (Future<?> f : futures) {
                try { f.get(); } catch (Exception ignored) {}
            }
        }
        long virtualTime = System.currentTimeMillis() - virtualStart;

        // Тест с платформенными потоками (ограниченный пул)
        int poolSize = Math.min(taskCount, 100); // Ограничиваем пул
        long platformStart = System.currentTimeMillis();
        try (ExecutorService platformExecutor = Executors.newFixedThreadPool(poolSize)) {
            List<? extends Future<?>> futures = IntStream.range(0, taskCount)
                    .mapToObj(i -> platformExecutor.submit(() -> simulateWork(delayMs)))
                    .toList();

            for (Future<?> f : futures) {
                try { f.get(); } catch (Exception ignored) {}
            }
        }
        long platformTime = System.currentTimeMillis() - platformStart;

        return new ComparisonResult(
                taskCount,
                delayMs,
                virtualTime,
                platformTime,
                poolSize
        );
    }

    private void simulateWork(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // =========================================================================
    // Вложенные record-классы для результатов
    // =========================================================================

    /**
     * Результат выполнения одной задачи.
     */
    public record TaskResult(
            int taskId,
            boolean success,
            String result,
            String threadInfo
    ) {}

    /**
     * Результат batch-обработки.
     */
    public record BatchResult(
            int totalTasks,
            int successCount,
            int failCount,
            long totalTimeMs,
            List<TaskResult> results
    ) {}

    /**
     * Результат сравнения типов потоков.
     */
    public record ComparisonResult(
            int taskCount,
            long delayPerTaskMs,
            long virtualThreadTimeMs,
            long platformThreadTimeMs,
            int platformThreadPoolSize
    ) {
        public double speedupFactor() {
            return (double) platformThreadTimeMs / virtualThreadTimeMs;
        }
    }
}