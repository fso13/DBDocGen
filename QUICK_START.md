# Быстрый старт - PGDocGen

## Быстрая инструкция по запуску

### 1. Сборка проекта

```bash
./gradlew build
```

### 2. Запуск плагина в режиме разработки

```bash
./gradlew runIde
```

Эта команда:
- ✅ Соберет плагин автоматически
- ✅ Запустит новую инстанцию IntelliJ IDEA
- ✅ Установит плагин в эту инстанцию
- ✅ Позволит тестировать плагин

### 3. Использование в запущенной IDE

1. **Откройте Tool Window:**
   - `View` → `Tool Windows` → `PGDocGen`
   - Или `Ctrl+Alt+P` (Windows/Linux) / `Cmd+Alt+P` (Mac)

2. **Подключитесь к PostgreSQL:**
   - Нажмите кнопку **"Connect"**
   - Заполните данные:
     - **Host:** localhost (или ваш сервер)
     - **Port:** 5432
     - **Database:** имя вашей БД
     - **Username:** ваш пользователь
     - **Password:** ваш пароль
   - Нажмите **"Test Connection"** для проверки
   - Нажмите **"OK"** для подключения

3. **Просмотр структуры:**
   - После подключения структура БД появится в дереве слева
   - Можно раскрывать схемы → таблицы → колонки

## Через IntelliJ IDEA (GUI)

### Запуск через Gradle Tool Window:

1. Откройте проект в IntelliJ IDEA
2. Дождитесь синхронизации Gradle (внизу справа)
3. Откройте **Gradle Tool Window** (View → Tool Windows → Gradle)
4. Найдите задачу: `intellijPlatform` → `runIde`
5. Дважды кликните или правый клик → Run

### Создание Run Configuration:

1. **Run** → **Edit Configurations...**
2. Нажмите **"+"** → выберите **Gradle**
3. Заполните:
   - **Name:** `Run Plugin`
   - **Gradle project:** выберите ваш проект
   - **Tasks:** `runIde`
4. Нажмите **OK**
5. Запустите через **Run** → **Run 'Run Plugin'**

## Создание плагина для установки

```bash
./gradlew buildPlugin
```

Плагин будет в: `build/distributions/PGDocGen-1.0-SNAPSHOT.zip`

## Установка собранного плагина

1. **File** → **Settings** (или `Ctrl+Alt+S`)
2. **Plugins**
3. Нажмите **⚙️** → **Install Plugin from Disk...**
4. Выберите `build/distributions/PGDocGen-1.0-SNAPSHOT.zip`
5. Перезапустите IDE

## Решение проблем

### Ошибка: "Unable to locate a Java Runtime"

Убедитесь, что установлен JDK 21:
- Проверьте: `java -version`
- Если нужно, установите JDK 21

### Ошибка: "instrumentCode FAILED" или "Packages does not exist"

Эта ошибка связана с задачей инструментации байт-кода. Решение:

1. **Уже исправлено в проекте** - задача `instrumentCode` отключена в `build.gradle.kts`
2. Если ошибка все еще возникает:
   - Очистите проект: `./gradlew clean`
   - Удалите папку `.gradle` (если есть)
   - Пересоберите: `./gradlew build`

### Ошибка при сборке

1. Синхронизируйте Gradle: **File** → **Sync Project with Gradle Files**
2. Очистите проект: `./gradlew clean`
3. Пересоберите: `./gradlew build`

### Плагин не появляется после запуска

1. Проверьте логи: **Help** → **Show Log in Files**
2. Убедитесь, что плагин зарегистрирован в `plugin.xml`
3. Перезапустите через `runIde`

## Полезные команды

```bash
# Очистка проекта
./gradlew clean

# Сборка без тестов
./gradlew build -x test

# Просмотр всех задач
./gradlew tasks

# Запуск с отладкой
./gradlew runIde --debug
```

