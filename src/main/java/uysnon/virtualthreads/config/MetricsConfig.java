package uysnon.virtualthreads.config;

import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/**
 * Конфигурация дополнительных метрик для мониторинга.
 *
 * <p>Регистрирует кастомные метрики для отслеживания:
 * <ul>
 *   <li>Количества потоков в JVM</li>
 *   <li>Использования памяти</li>
 *   <li>Метрик виртуальных потоков</li>
 * </ul>
 * </p>
 */
@Configuration
public class MetricsConfig {

    /**
     * Включает поддержку аннотации @Timed для методов.
     *
     * @param meterRegistry реестр метрик
     * @return TimedAspect для AOP
     */
    @Bean
    public TimedAspect timedAspect(MeterRegistry meterRegistry) {
        return new TimedAspect(meterRegistry);
    }

    /**
     * Регистрирует метрики JVM потоков.
     *
     * @return MeterBinder для метрик потоков
     */
    @Bean
    public MeterBinder jvmThreadMetricsCustom() {
        return registry -> {
            ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

            // Общее количество потоков
            Gauge.builder("jvm_threads_total", threadMXBean, ThreadMXBean::getThreadCount)
                    .description("Total number of live threads in JVM")
                    .register(registry);

            // Количество daemon потоков
            Gauge.builder("jvm_threads_daemon", threadMXBean, ThreadMXBean::getDaemonThreadCount)
                    .description("Number of daemon threads in JVM")
                    .register(registry);

            // Пиковое количество потоков
            Gauge.builder("jvm_threads_peak", threadMXBean, ThreadMXBean::getPeakThreadCount)
                    .description("Peak thread count since JVM start")
                    .register(registry);

            // Метрика для проверки поддержки виртуальных потоков
            Gauge.builder("jvm_virtual_threads_supported", () ->
                            Runtime.version().feature() >= 21 ? 1.0 : 0.0)
                    .description("Whether virtual threads are supported (1=yes, 0=no)")
                    .register(registry);
        };
    }

    /**
     * Регистрирует метрики памяти.
     *
     * @return MeterBinder для метрик памяти
     */
    @Bean
    public MeterBinder memoryMetrics() {
        return registry -> {
            Runtime runtime = Runtime.getRuntime();

            Gauge.builder("jvm_memory_used_bytes", runtime,
                            r -> r.totalMemory() - r.freeMemory())
                    .description("Used JVM memory in bytes")
                    .register(registry);

            Gauge.builder("jvm_memory_free_bytes", runtime, Runtime::freeMemory)
                    .description("Free JVM memory in bytes")
                    .register(registry);

            Gauge.builder("jvm_memory_max_bytes", runtime, Runtime::maxMemory)
                    .description("Maximum JVM memory in bytes")
                    .register(registry);
        };
    }
}