package uysnon.virtualthreads.config;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.embedded.tomcat.TomcatProtocolHandlerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Конфигурация виртуальных потоков для Spring Boot приложения.
 *
 * <p>Этот класс настраивает использование виртуальных потоков для:
 * <ul>
 *   <li>HTTP-сервера Tomcat (обработка входящих запросов)</li>
 *   <li>Асинхронных задач (@Async)</li>
 *   <li>Пользовательского ExecutorService</li>
 * </ul>
 * </p>
 *
 * <h2>Принцип работы виртуальных потоков:</h2>
 * <p>Виртуальные потоки работают поверх пула платформенных потоков (carrier threads).
 * Когда виртуальный поток блокируется (I/O операция), он "отмонтируется" от
 * платформенного потока, освобождая его для выполнения других виртуальных потоков.</p>
 */
@Slf4j
@Configuration
@EnableAsync
public class VirtualThreadConfig {

    /**
     * Настраивает Tomcat для использования виртуальных потоков.
     *
     * <p>Каждый входящий HTTP-запрос будет обрабатываться отдельным
     * виртуальным потоком, что позволяет обрабатывать тысячи
     * конкурентных соединений без блокировки.</p>
     *
     * @return кастомайзер протокола Tomcat
     */
    @Bean
    public TomcatProtocolHandlerCustomizer<?> protocolHandlerVirtualThreadExecutorCustomizer() {
        return protocolHandler -> {
            log.info("Configuring Tomcat to use Virtual Threads");
            protocolHandler.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        };
    }

    /**
     * Создаёт ExecutorService на базе виртуальных потоков.
     *
     * <p>Этот executor создаёт новый виртуальный поток для каждой задачи.
     * Виртуальные потоки очень легковесные, поэтому нет необходимости
     * использовать пул потоков.</p>
     *
     * @return ExecutorService с виртуальными потоками
     */
    @Bean(name = "virtualThreadExecutor")
    public ExecutorService virtualThreadExecutor() {
        log.info("Creating Virtual Thread Executor Service");
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * Создаёт AsyncTaskExecutor для Spring @Async аннотаций.
     *
     * <p>Позволяет использовать виртуальные потоки для асинхронных
     * методов, помеченных аннотацией @Async.</p>
     *
     * @param virtualThreadExecutor базовый executor
     * @return AsyncTaskExecutor для Spring
     */
    @Bean
    public AsyncTaskExecutor asyncTaskExecutor(ExecutorService virtualThreadExecutor) {
        log.info("Creating Async Task Executor with Virtual Threads");
        return new TaskExecutorAdapter(virtualThreadExecutor);
    }
}