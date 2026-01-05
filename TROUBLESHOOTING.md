# Решение проблем - PGDocGen

## Ошибка: "No suitable driver found for jdbc:postgresql"

Эта ошибка означает, что PostgreSQL JDBC драйвер не найден в classpath плагина.

### Решение:

1. **Пересоберите плагин:**
   ```bash
   ./gradlew clean buildPlugin
   ```

2. **Перезапустите плагин:**
   ```bash
   ./gradlew runIde
   ```

3. **Проверьте, что драйвер включен:**
   - Откройте собранный плагин: `build/distributions/PGDocGen-1.0-SNAPSHOT.zip`
   - Распакуйте и проверьте, что в `lib/` есть файл `postgresql-42.7.3.jar`

4. **Если драйвер все еще не найден:**
   - Убедитесь, что в `build.gradle.kts` есть зависимость:
     ```kotlin
     implementation("org.postgresql:postgresql:42.7.3")
     ```
   - Очистите кэш Gradle:
     ```bash
     ./gradlew clean
     rm -rf .gradle
     ./gradlew buildPlugin
     ```

### Примечание:

Код уже содержит явную загрузку драйвера через `Class.forName("org.postgresql.Driver")`, но если драйвер не включен в плагин, это не поможет. Убедитесь, что плагин пересобран после добавления зависимостей.

### Важно для runIde:

При использовании `runIde` зависимости должны автоматически включаться в плагин. Если они не включаются:

1. **Очистите и пересоберите:**
   ```bash
   ./gradlew clean
   ./gradlew buildPlugin
   ./gradlew runIde
   ```

2. **Проверьте структуру плагина:**
   - Откройте: `build/idea-sandbox/plugins/PGDocGen-1.0-SNAPSHOT/`
   - Должна быть папка `lib/` с файлами зависимостей
   - Проверьте наличие `postgresql-42.7.3.jar` в папке `lib/`

3. **Если зависимости отсутствуют:**
   - Убедитесь, что используется IntelliJ Platform Plugin версии 2.3.0
   - Проверьте, что зависимости указаны как `implementation` в `build.gradle.kts`
   - Попробуйте удалить папку `build/idea-sandbox` и пересобрать

## Другие проблемы

### Плагин не запускается

1. Проверьте логи: **Help** → **Show Log in Files**
2. Убедитесь, что используется правильная версия IntelliJ IDEA (2024.2+)
3. Проверьте, что все зависимости загружены: **File** → **Project Structure** → **Libraries**

### Ошибки компиляции

1. Синхронизируйте Gradle: **File** → **Sync Project with Gradle Files**
2. Инвалидируйте кэши: **File** → **Invalidate Caches...**
3. Пересоберите проект: `./gradlew clean build`

