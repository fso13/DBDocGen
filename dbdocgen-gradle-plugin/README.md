# DBDocGen Gradle Plugin

Gradle Kotlin plugin для генерации документации PostgreSQL из текущего проекта.

## Публикация в локальный Maven

Из корня репозитория PGDocGen:

```bash
./gradlew publishToMavenLocal
```

Будут опубликованы артефакты:
- `ru.fso13:dbdocgen-core:0.2.7` — библиотека ядра
- `ru.fso13:dbdocgen-gradle-plugin:0.2.7` — плагин и маркер для `plugins { id("ru.fso13.dbdocgen") }`

После этого в других проектах можно подключать плагин по версии из локального Maven (без `includeBuild`).

## Параметры

| Параметр    | Тип           | По умолчанию | Описание |
|------------|----------------|--------------|----------|
| `host`     | String         | localhost    | Хост PostgreSQL |
| `port`     | Int            | 5432        | Порт |
| `database` | String         | —           | Имя БД (обязательно) |
| `user`     | String         | —           | Пользователь (обязательно) |
| `password` | String         | ""          | Пароль (можно задать через env `DBDOCGEN_PASSWORD`) |
| `schemas`  | List\<String\> | []          | Список схем (пусто = все схемы) |
| `format`   | String         | html        | Формат: `html`, `pdf`, `markdown` |
| `outputDir`| Directory      | build/db-docs | Каталог вывода |
| `useSsl`   | Boolean        | false       | Использовать SSL |

## Использование

### Подключение плагина из текущего репозитория (includeBuild)

В проекте, где нужна генерация документации:

**settings.gradle.kts:**
```kotlin
rootProject.name = "my-project"
includeBuild("../PGDocGen")  // путь к репозиторию PGDocGen
```

**build.gradle.kts:**
```kotlin
plugins {
    id("ru.fso13.dbdocgen")  // версия из includeBuild
}

dbdocgen {
    host.set("localhost")
    port.set(5432)
    database.set("mydb")
    user.set("postgres")
    password.set(project.findProperty("dbPassword")?.toString() ?: "")
    schemas.set(listOf("public", "app"))
    format.set("html")  // html | pdf | markdown
    outputDir.set(layout.buildDirectory.dir("db-docs"))
}

// Запуск: ./gradlew generateDatabaseDocumentation
```

### Подключение без includeBuild (после публикации в Maven)

```kotlin
plugins {
    id("ru.fso13.dbdocgen") version "0.2.7"
}

dbdocgen {
    database.set("mydb")
    user.set("postgres")
    password.set(System.getenv("DBDOCGEN_PASSWORD"))
    schemas("public", "app")
    format.set("markdown")
}
```

### Только нужные схемы

```kotlin
dbdocgen {
    database.set("mydb")
    user.set("postgres")
    schemas.set(listOf("public"))  // или schemas("public")
    format.set("pdf")
    outputDir.set(layout.buildDirectory.dir("docs/database"))
}
```

## Задача

- **generateDatabaseDocumentation** — группа `documentation`, генерирует документацию по настройкам блока `dbdocgen`.

Запуск:
```bash
./gradlew generateDatabaseDocumentation
```

Результат:
- **html** — каталог `outputDir/html/` с `index.html` и страницами по схемам/таблицам.
- **pdf** — файл в `outputDir/` с именем `{database}_documentation.pdf`.
- **markdown** — каталог `outputDir/markdown/` с `README.md` и файлами по схемам/таблицам.
