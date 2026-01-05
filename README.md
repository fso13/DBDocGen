# PGDocGen - PostgreSQL Database Documentation Generator

Плагин для IntelliJ IDEA, позволяющий подключаться к PostgreSQL базам данных, анализировать их структуру и генерировать документацию в различных форматах.

## Требования

- **JDK 21** или выше
- **IntelliJ IDEA 2024.2** или выше (для разработки)
- **Gradle** (используется Gradle Wrapper, включен в проект)

## Сборка плагина

### Через командную строку

1. **Сборка проекта:**
   ```bash
   ./gradlew build
   ```

2. **Создание плагина (ZIP файл):**
   ```bash
   ./gradlew buildPlugin
   ```
   
   Плагин будет создан в `build/distributions/PGDocGen-1.0-SNAPSHOT.zip`

### Через IntelliJ IDEA

1. Откройте проект в IntelliJ IDEA
2. Дождитесь индексации и синхронизации Gradle
3. В окне **Gradle** (View → Tool Windows → Gradle) найдите задачу:
   - `build` → `build` - для сборки
   - `buildPlugin` → `buildPlugin` - для создания плагина

## Запуск плагина в режиме разработки

### Через командную строку

```bash
./gradlew runIde
```

Эта команда:
- Соберет плагин
- Запустит новую инстанцию IntelliJ IDEA с установленным плагином
- Позволит тестировать плагин в изолированной среде

### Через IntelliJ IDEA

1. Откройте проект в IntelliJ IDEA
2. В окне **Gradle** найдите задачу `runIde` → `runIde`
3. Дважды кликните на задачу или используйте контекстное меню → Run

Альтернативно:
1. Создайте Run Configuration:
   - Run → Edit Configurations...
   - Нажмите "+" → Gradle
   - Название: "Run Plugin"
   - Gradle project: выберите проект
   - Tasks: `runIde`
   - Нажмите OK
2. Запустите конфигурацию через Run → Run "Run Plugin"

## Установка плагина вручную

1. Соберите плагин: `./gradlew buildPlugin`
2. В IntelliJ IDEA:
   - File → Settings → Plugins
   - Нажмите ⚙️ → Install Plugin from Disk...
   - Выберите файл `build/distributions/PGDocGen-1.0-SNAPSHOT.zip`
   - Перезапустите IDE

## Использование плагина

После запуска плагина:

1. **Откройте Tool Window:**
   - View → Tool Windows → PGDocGen
   - Или используйте горячую клавишу: `Ctrl+Alt+P` (Windows/Linux) / `Cmd+Alt+P` (Mac)

2. **Подключитесь к базе данных:**
   - Нажмите кнопку "Connect" в Tool Window
   - Заполните данные подключения:
     - Host (по умолчанию: localhost)
     - Port (по умолчанию: 5432)
     - Database
     - Username
     - Password
   - Опционально: включите SSL, сохраните пароль
   - Нажмите "Test Connection" для проверки
   - Нажмите "OK" для подключения

3. **Просмотр структуры БД:**
   - После подключения структура базы данных отобразится в дереве
   - Можно просматривать схемы, таблицы, колонки

4. **Генерация документации:**
   - Кнопка "Generate Documentation" (в разработке)

## Структура проекта

```
PGDocGen/
├── src/
│   ├── main/
│   │   ├── kotlin/
│   │   │   └── ru/fso13/pgdocgen/
│   │   │       ├── core/          # Ядро плагина
│   │   │       │   ├── connection/    # Управление подключениями
│   │   │       │   ├── metadata/      # Модели данных
│   │   │       │   └── analyzer/      # Анализаторы БД
│   │   │       ├── ui/            # Пользовательский интерфейс
│   │   │       │   ├── toolwindow/    # Tool Window
│   │   │       │   ├── dialogs/      # Диалоги
│   │   │       │   └── tree/         # Дерево БД
│   │   │       └── utils/         # Утилиты
│   │   └── resources/
│   │       ├── META-INF/
│   │       │   └── plugin.xml     # Конфигурация плагина
│   │       └── messages*.properties  # Локализация
├── build.gradle.kts              # Конфигурация Gradle
└── settings.gradle.kts           # Настройки проекта
```

## Разработка

### Добавление новых функций

1. Создайте классы в соответствующих пакетах
2. Зарегистрируйте расширения в `plugin.xml`
3. Добавьте локализацию в `messages.properties` и `messages_ru.properties`
4. Перезапустите плагин через `runIde`

### Отладка

1. Запустите плагин через `runIde`
2. В новой инстанции IDE установите breakpoints
3. Используйте стандартные инструменты отладки IntelliJ IDEA

### Логирование

Логи плагина доступны через:
- Help → Show Log in Files
- Или через консоль при запуске через `runIde`

## Публикация плагина

Для публикации в JetBrains Marketplace:

1. Обновите версию в `build.gradle.kts`
2. Обновите `changeNotes` в `plugin.xml`
3. Соберите плагин: `./gradlew buildPlugin`
4. Загрузите на https://plugins.jetbrains.com

## Известные проблемы

- Плагин находится в активной разработке
- Некоторые функции еще не реализованы (см. TODO в коде)

## Лицензия

[Указать лицензию]

## Контакты

[Контактная информация]

