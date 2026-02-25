package uysnon.virtualthreads.controller;

import lombok.extern.slf4j.Slf4j;
import uysnon.virtualthreads.service.TaskProcessingService;
import uysnon.virtualthreads.service.TaskProcessingService.*;
import io.micrometer.core.annotation.Timed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * REST контроллер для работы с задачами через виртуальные потоки.
 *
 * <p>Предоставляет API для:
 * <ul>
 *   <li>Batch-обработки задач в виртуальных потоках</li>
 *   <li>Сравнения производительности виртуальных и платформенных потоков</li>
 *   <li>Просмотра информации о текущем потоке</li>
 * </ul>
 * </p>
 *
 * <h2>Эндпоинты:</h2>
 * <pre>
 * POST /api/tasks/process    - Обработать batch задач
 * GET  /api/tasks/compare    - Сравнить производительность потоков
 * GET  /api/tasks/thread-info - Информация о текущем потоке
 * GET  /api/tasks/health     - Проверка здоровья сервиса
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskProcessingService taskProcessingService;

    // Счётчики для метрик
    private final AtomicLong requestCounter = new AtomicLong(0);
    private final Map<String, AtomicLong> endpointCounters = new ConcurrentHashMap<>();

    /**
     * Конструктор контроллера.
     *
     * @param taskProcessingService сервис обработки задач
     */
    public TaskController(TaskProcessingService taskProcessingService) {
        this.taskProcessingService = taskProcessingService;
    }

    /**
     * Обрабатывает batch задач с использованием виртуальных потоков.
     *
     * <p>Этот эндпоинт демонстрирует основное преимущество виртуальных потоков:
     * возможность эффективно обрабатывать большое количество конкурентных
     * I/O-bound задач.</p>
     *
     * <h3>Пример запроса:</h3>
     * <pre>
     * POST /api/tasks/process
     * {
     *   "taskCount": 1000,
     *   "delayMs": 100
     * }
     * </pre>
     *
     * @param request параметры batch-обработки
     * @return результат обработки с метриками
     */
    @PostMapping("/process")
    @Timed(value = "endpoint.tasks.process", description = "Task processing endpoint")
    public ResponseEntity<BatchResult> processTasks(@RequestBody TaskRequest request) {
        incrementCounter("process");

        log.info("Received request to process {} tasks with {}ms delay",
                request.taskCount(), request.delayMs());


        // Обработка через виртуальные потоки
        BatchResult result = taskProcessingService.processBatch(
                request.taskCount(),
                request.delayMs()
        );

        log.info("Request completed: {} tasks processed in {}ms",
                result.totalTasks(), result.totalTimeMs());

        return ResponseEntity.ok(result);
    }

    /**
     * Сравнивает производительность виртуальных и платформенных потоков.
     *
     * <p>Полезно для демонстрации преимуществ виртуальных потоков
     * при обработке I/O-bound задач.</p>
     *
     * <h3>Пример запроса:</h3>
     * <pre>
     * GET /api/tasks/compare?taskCount=500&delayMs=50
     * </pre>
     *
     * @param taskCount количество задач (по умолчанию 100)
     * @param delayMs задержка на задачу в мс (по умолчанию 50)
     * @return результат сравнения
     */
    @GetMapping("/compare")
    @Timed(value = "endpoint.tasks.compare", description = "Thread comparison endpoint")
    public ResponseEntity<ComparisonResult> compareThreads(
            @RequestParam(defaultValue = "100") int taskCount,
            @RequestParam(defaultValue = "50") long delayMs) {

        incrementCounter("compare");

        log.info("Starting thread comparison: {} tasks, {}ms delay", taskCount, delayMs);

        ComparisonResult result = taskProcessingService.compareThreadTypes(taskCount, delayMs);

        log.info("Comparison complete: Virtual={}ms, Platform={}ms, Speedup={:.2f}x",
                result.virtualThreadTimeMs(),
                result.platformThreadTimeMs(),
                result.speedupFactor());

        return ResponseEntity.ok(result);
    }

    /**
     * Возвращает информацию о текущем потоке, обрабатывающем запрос.
     *
     * <p>Полезно для проверки того, что запросы действительно
     * обрабатываются виртуальными потоками.</p>
     *
     * @return информация о потоке
     */
    @GetMapping("/thread-info")
    @Timed(value = "endpoint.tasks.thread_info", description = "Thread info endpoint")
    public ResponseEntity<ThreadInfo> getThreadInfo() {
        incrementCounter("thread-info");

        Thread currentThread = Thread.currentThread();

        ThreadInfo info = new ThreadInfo(
                currentThread.getName(),
                currentThread.threadId(),
                currentThread.isVirtual(),
                currentThread.getState().name(),
                Thread.activeCount(),
                requestCounter.get()
        );

        log.debug("Thread info requested: {}", info);

        return ResponseEntity.ok(info);
    }

    /**
     * Проверка здоровья сервиса.
     *
     * @return статус сервиса
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        incrementCounter("health");

        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "virtualThreadsSupported", Thread.currentThread().isVirtual() ||
                        Runtime.version().feature() >= 21,
                "totalRequests", requestCounter.get(),
                "endpointStats", endpointCounters
        ));
    }

    /**
     * Инкрементирует счётчик запросов.
     */
    private void incrementCounter(String endpoint) {
        requestCounter.incrementAndGet();
        endpointCounters.computeIfAbsent(endpoint, k -> new AtomicLong(0)).incrementAndGet();
    }

    // =========================================================================
    // Вложенные record-классы для API
    // =========================================================================

    /**
     * Запрос на обработку batch задач.
     */
    public record TaskRequest(
            int taskCount,
            long delayMs
    ) {}

    /**
     * Информация о текущем потоке.
     */
    public record ThreadInfo(
            String threadName,
            long threadId,
            boolean isVirtualThread,
            String threadState,
            int activeThreadCount,
            long totalRequests
    ) {}
}