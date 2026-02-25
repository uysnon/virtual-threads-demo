package uysnon.virtualthreads;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Главный класс приложения для демонстрации виртуальных потоков Java 21.
 *
 * <p>Виртуальные потоки (Virtual Threads) - это легковесные потоки, представленные
 * в Java 21 (Project Loom). Они позволяют эффективно обрабатывать большое количество
 * конкурентных задач с минимальным потреблением ресурсов.</p>
 *
 * <h2>Преимущества виртуальных потоков:</h2>
 * <ul>
 *   <li>Низкое потребление памяти (~1KB vs ~1MB для платформенных потоков)</li>
 *   <li>Быстрое создание и переключение контекста</li>
 *   <li>Возможность создавать миллионы потоков</li>
 *   <li>Упрощённая модель программирования (thread-per-request)</li>
 * </ul>
 *
 * @author Virtual Threads Demo
 * @version 1.0.0
 * @since Java 21
 */
@SpringBootApplication
public class VirtualThreadsDemoApplication {

    /**
     * Точка входа в приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        // Выводим информацию о версии Java
        System.out.println("=".repeat(60));
        System.out.println("Java Version: " + System.getProperty("java.version"));
        System.out.println("Virtual Threads Support: " +
                (Runtime.version().feature() >= 21 ? "YES" : "NO"));
        System.out.println("=".repeat(60));

        SpringApplication.run(VirtualThreadsDemoApplication.class, args);
    }
}