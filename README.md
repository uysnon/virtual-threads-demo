# Virtual Threads Demo - Spring Boot Application

## 📖 Описание

Демонстрационный проект Spring Boot, показывающий использование **виртуальных потоков Java 21** (Project Loom) с метриками **Prometheus**.

### ✨ Возможности

- 🚀 **Виртуальные потоки** для обработки HTTP-запросов
- 📊 **Метрики Prometheus** для мониторинга
- 🔄 **Batch-обработка** задач в виртуальных потоках
- 📈 **Сравнение производительности** виртуальных и платформенных потоков

---

## 🏗️ Структура проекта

```
virtual-threads-demo/
├── build.gradle                           # Конфигурация сборки
├── settings.gradle                        # Настройки проекта
├── src/main/
│   ├── java/uysnon/virtualthreads/
│   │   ├── VirtualThreadsDemoApplication.java  # Главный класс
│   │   ├── config/
│   │   │   ├── VirtualThreadConfig.java        # Конфигурация виртуальных потоков
│   │   │   └── MetricsConfig.java              # Конфигурация метрик
│   │   ├── controller/
│   │   │   └── TaskController.java             # REST API контроллер
│   │   └── service/
│   │       └── TaskProcessingService.java      # Сервис обработки задач
│   └── resources/
│       └── application.yaml                    # Конфигурация приложения
└── README.md
```

---

## 🔧 Требования

| Компонент | Версия |
|-----------|--------|
| **Java** | 21+ |
| **Gradle** | 8.0+ |
| **Spring Boot** | 3.2+ |

---

## 🚀 Инструкция по запуску

### 1. Клонирование и настройка

```bash

### 2. Сборка проекта

```bash
# С помощью Gradle Wrapper (если есть)
./gradlew build

# Или напрямую через Gradle
gradle build
```

### 3. Запуск приложения

```bash
# Вариант 1: через Gradle
./gradlew bootRun

# Вариант 2: через JAR-файл
java -jar build/libs/virtual-threads-demo-1.0.0.jar

# Вариант 3: с явным указанием JVM параметров
java --enable-preview \
     -Djdk.virtualThreadScheduler.parallelism=4 \
     -Djdk.virtualThreadScheduler.maxPoolSize=256 \
     -jar build/libs/virtual-threads-demo-1.0.0.jar
```

## 📡 API Endpoints

### 1. Обработка batch задач

**POST** `/api/tasks/process`

Обрабатывает указанное количество задач в виртуальных потоках.

```bash
curl -X POST http://localhost:8080/api/tasks/process \
  -H "Content-Type: application/json" \
  -d '{"taskCount": 1000, "delayMs": 100}'
```

**Пример ответа:**
```json
{
  "totalTasks": 1000,
  "successCount": 1000,
  "failCount": 0,
  "totalTimeMs": 156,
  "results": [...]
}
```

### 2. Сравнение типов потоков

**GET** `/api/tasks/compare?taskCount=500&delayMs=50`

Сравнивает производительность виртуальных и платформенных потоков.

```bash
curl "http://localhost:8080/api/tasks/compare?taskCount=500&delayMs=50"
```

**Пример ответа:**
```json
{
  "taskCount": 500,
  "delayPerTaskMs": 50,
  "virtualThreadTimeMs": 112,
  "platformThreadTimeMs": 2534,
  "platformThreadPoolSize": 100,
  "speedupFactor": 22.6
}
```

### 3. Информация о потоке

**GET** `/api/tasks/thread-info`

```bash
curl http://localhost:8080/api/tasks/thread-info
```

**Пример ответа:**
```json
{
  "threadName": "tomcat-handler-0",
  "threadId": 42,
  "isVirtualThread": true,
  "threadState": "RUNNABLE",
  "activeThreadCount": 15,
  "totalRequests": 5
}
```

### 4. Health Check

**GET** `/api/tasks/health`

```bash
curl http://localhost:8080/api/tasks/health
```



## 5. Деплой в локальный докер
Полная пересборка и перезапуск:

```bash
docker compose up --build -d
````
Перезапуск контейнера без пересборки:
```bash
docker compose restart app
```

---

## 🧪 Тестирование производительности

### Нагрузочный тест с ApacheBench

```bash
# 10000 запросов, 100 одновременных
ab -n 10000 -c 100 -p request.json -T application/json \
   http://localhost:8080/api/tasks/process
```

### Нагрузочный тест с wrk

```bash
wrk -t12 -c400 -d30s http://localhost:8080/api/tasks/thread-info
```

---

## 🔍 Как работают виртуальные потоки

### Архитектура

```
┌─────────────────────────────────────────────────────────┐
│                    JVM (Java 21+)                       │
│  ┌─────────────────────────────────────────────────┐   │
│  │           Virtual Thread Scheduler               │   │
│  │  ┌─────┐ ┌─────┐ ┌─────┐ ┌─────┐ ┌─────┐      │   │
│  │  │ VT1 │ │ VT2 │ │ VT3 │ │ VT4 │ │ ... │      │   │
│  │  └──┬──┘ └──┬──┘ └──┬──┘ └──┬──┘ └─────┘      │   │
│  │     │       │       │       │                   │   │
│  │  ┌──▼───────▼───────▼───────▼──┐               │   │
│  │  │     Carrier Threads (FJP)   │               │   │
│  │  │  ┌────┐ ┌────┐ ┌────┐      │               │   │
│  │  │  │ PT1│ │ PT2│ │ PT3│      │               │   │
│  │  │  └────┘ └────┘ └────┘      │               │   │
│  │  └────────────────────────────┘               │   │
│  └─────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────┘
```

### Преимущества

| Характеристика | Platform Thread | Virtual Thread |
|----------------|-----------------|----------------|
| Память на поток | ~1 MB | ~1 KB |
| Создание | Медленное | Быстрое |
| Макс. количество | Тысячи | Миллионы |
| I/O блокировка | Блокирует OS thread | Освобождает carrier |

---

## ⚙️ Конфигурация JVM

### Основные параметры

```bash
# Количество carrier threads (по умолчанию = кол-во CPU)
-Djdk.virtualThreadScheduler.parallelism=8

# Максимальный размер пула carrier threads
-Djdk.virtualThreadScheduler.maxPoolSize=256

# Включить preview features (для Java < 21)
--enable-preview
```
