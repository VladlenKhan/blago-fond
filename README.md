# Благотворительный фонд — информационная система

**КР № 3.** Веб-кабинет, REST API и запуск через Docker описаны в [backend/README.md](backend/README.md).

**КР № 4.** Android-клиент на Java и инструкция по сборке находятся в [android-client](android-client/README.md).

Учебный проект команды: **Java + JavaFX + PostgreSQL (JDBC)**, многослойная архитектура.

Система учитывает **доноров** (жертвователей) и их **пожертвования**:
создание, просмотр, изменение, удаление, поиск, фильтрация, сортировка,
статистика и экспорт данных в Excel/CSV.

| Работа | Что сделано |
|---|---|
| КР №1 | База данных PostgreSQL + консольное приложение (`ru.mirea.fund.Main`) |
| КР №2 | Настольное приложение JavaFX (`ru.mirea.fund.fx.FundApplication`) поверх той же базы |

JavaFX-клиент подключается к базе **напрямую через JDBC**, без REST API:
`JavaFX → Controller → Service → Repository (JDBC) → PostgreSQL`.

---

## 1. Требования

| Компонент | Версия |
|---|---|
| JDK | 21 или выше |
| Maven | 3.9+ |
| PostgreSQL | 13 или выше (или Docker) |
| Docker | для запуска PostgreSQL в контейнере |
| JavaFX | 21.0.8 (ставится Maven автоматически) |

Зависимости (ставятся Maven автоматически): `javafx-controls`, `javafx-fxml`,
драйвер `postgresql`, библиотека `Apache POI` для Excel.

---

## 2. Подготовка базы данных

Создать базу данных (один раз):

```bash
psql -U postgres -f database/create_database.sql
```

или вручную в psql / pgAdmin:

```sql
CREATE DATABASE charity_fund
    TEMPLATE template0
    ENCODING 'UTF8'
    LC_COLLATE 'ru_RU.UTF-8'
    LC_CTYPE 'ru_RU.UTF-8';
```

> Локаль `ru_RU.UTF-8` важна: с локалью `C` функция `LOWER()` не понимает
> кириллицу и поиск по русским словам без учёта регистра работать не будет.

Создать таблицы и загрузить тестовые данные (6 доноров, 12 пожертвований):

```bash
psql -U postgres -d charity_fund -f database/schema.sql
```

Консольное приложение из КР №1 умеет делать это само при первом запуске
(`DatabaseManager.initSchemaIfNeeded`).

---

## 2a. Запуск базы данных в Docker (вариант вместо локальной установки)

ТЗ допускает запуск базы КР №1 в Docker — тогда JDBC-подключение выполняется
к опубликованному порту контейнера. В корне проекта есть `docker-compose.yml`
и шаблон `.env.example`. Создайте локальный `.env` с параметрами ниже
или используйте уже настроенный файл.

Запуск:

```bash
docker compose --env-file .env up -d --wait
```

Контейнер сам создаёт базу `charity_fund` и при первом старте выполняет
`database/schema.sql` — таблицы и тестовые данные загружаются автоматически.
Команда завершится только после того, как healthcheck сообщит, что PostgreSQL
готов принимать подключения.

Проверка состояния:

```bash
docker compose ps
docker exec blago-fond-postgres psql -U postgres -d charity_fund -c "\dt"
```

Пример параметров `.env` для локальной базы КР № 1–2:

```properties
POSTGRES_DB=charity_fund
POSTGRES_USER=postgres
POSTGRES_PASSWORD=12345
POSTGRES_PORT=55432
```

Порт **55432** выбран, чтобы контейнер не конфликтовал с PostgreSQL,
установленным на компьютере. Внутри Docker-сети база по-прежнему слушает 5432.

Чтобы приложение работало с базой из контейнера, в `src/main/resources/db.properties`
укажите параметры из своего `.env`:

```properties
db.url=jdbc:postgresql://localhost:55432/charity_fund
db.user=postgres
db.password=12345
```

Остановка без потери данных:

```bash
docker compose --env-file .env down
```

Данные лежат в Docker-томе `blago-fond_postgres-data` и переживают остановку.
Удалять том (`down -v`) нужно только если требуется пересоздать базу с нуля —
скрипт `schema.sql` выполняется лишь при инициализации пустого тома.

---

## 3. Настройка подключения

Параметры подключения вынесены из кода в файл `src/main/resources/db.properties`:

```properties
db.url=jdbc:postgresql://localhost:5432/charity_fund
db.user=postgres
db.password=12345
```

Укажите здесь свой пароль пользователя PostgreSQL. Если база запущена в Docker,
укажите опубликованный порт контейнера.

---

## 4. Запуск JavaFX-приложения (КР №2)

### Способ 1 — через Maven (рекомендуется)

```bash
cd путь/к/blago-fond
mvn clean compile
mvn javafx:run
```

Дальше при повторных запусках достаточно `mvn javafx:run`.

### Способ 2 — собрать jar и запустить его

```bash
mvn clean package
java -jar target/blago-fond-2.0.jar
```

`mvn package` собирает **самодостаточный jar** (около 27 МБ): внутрь попадают
JavaFX, драйвер PostgreSQL и Apache POI, поэтому отдельно настраивать
`--module-path` не нужно.

### Способ 3 — IntelliJ IDEA

Открыть проект (IDEA сама подхватит Maven) и запустить класс
`ru.mirea.fund.fx.Launcher`. Если IDEA ругается на модули JavaFX — используйте
панель Maven → `blago-fond` → Plugins → `javafx` → `javafx:run`.

### Важно: версия Java

Проект компилируется под **Java 21**, поэтому Maven и `java` должны работать
на JDK 21 или новее. Проверить, какую JDK берёт Maven:

```bash
mvn -v
```

Если в выводе версия ниже 21, сборка упадёт с ошибкой:

```
Fatal error compiling: error: release version 21 not supported
```

А запуск готового jar на старой JDK даст:

```
UnsupportedClassVersionError: ... class file version 65.0,
this version of the Java Runtime only recognizes class file versions up to 52.0
```

Лечится указанием правильной JDK. Для macOS с Homebrew:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
```

Чтобы не вводить это в каждом новом окне терминала, добавьте обе строки
в конец файла `~/.zshrc`.

> **Не используйте** `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`:
> если JDK 21 в системе не зарегистрирована, эта команда не сообщает об ошибке,
> а молча возвращает любую другую установленную JDK (например, Java 8),
> и сборка ломается.

> В zsh символ `#` в интерактивной строке не начинает комментарий.
> Если скопировать команду вместе с пояснением после `#`, получите
> `export: not an identifier`. Копируйте команды без комментариев.

Установить именно JDK 21 (необязательно, но ближе к требованиям работы):

```bash
brew install openjdk@21
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
```

Если PostgreSQL не запущен, приложение покажет понятное диалоговое окно
с описанием ошибки, а не стек вызовов.

### Запуск консольного приложения (КР №1)

```bash
mvn compile exec:java -Dexec.mainClass=ru.mirea.fund.Main
```

---

## 5. Возможности интерфейса

### Вкладка «Пожертвования»

- **TableView** с колонками: №, донор, назначение, направление, статус, сумма, дата.
  Статусы раскрашены через CSS, суммы выровнены по правому краю.
- **Поиск** по четырём смысловым полям сразу: назначение, ФИО донора, направление, статус.
- **Фильтры** (больше двух): направление, статус, донор, период дат, диапазон сумм.
- **Сортировка** (больше двух параметров): по дате (в обе стороны), по сумме (в обе стороны),
  по донору, по назначению. Дополнительно работает штатная сортировка по заголовкам таблицы.
- **CRUD**: добавление и редактирование в отдельных диалоговых окнах, удаление с подтверждением,
  смена статуса через `ChoiceDialog` с учётом разрешённых переходов.
- **Панель подробностей** под таблицей показывает выбранное пожертвование вместе
  с данными связанного донора (город, email, телефон).
- **Статистика** и **экспорт** рассчитываются по текущей выборке в таблице.

### Вкладка «Доноры»

- TableView доноров, поиск по ФИО/email/городу, фильтр по городу, три варианта сортировки.
- CRUD с валидацией и подтверждением удаления.
- Нижняя таблица показывает **пожертвования выбранного донора** — связанные данные
  (`donations.donor_id → donors.id`).

### Статистика (отдельное окно)

Больше пяти показателей по текущей выборке:

1. всего доноров в базе;
2. всего пожертвований в выборке;
3. общая сумма пожертвований;
4. сумма завершённых пожертвований;
5. средняя сумма пожертвования;
6. максимальное и минимальное пожертвование;
7. доля завершённых пожертвований в процентах;
8. количество пожертвований за последние 30 дней;
9. разрезы: количество по статусам, сумма по направлениям, топ-3 донора.

### Экспорт

Кнопка «Экспорт» открывает `FileChooser`: пользователь сам выбирает путь и формат
(`.xlsx` или `.csv`). Жёстко прописанных путей в коде нет — класс экспорта
получает готовый `File`.

---

## 6. Структура проекта

```
src/main/java/ru/mirea/fund/
├── Main.java                          — точка входа консольного приложения (КР №1)
├── fx/                                — слой JavaFX (КР №2)
│   ├── FundApplication.java           — класс Application, Stage и Scene
│   ├── Launcher.java                  — точка входа для запуска собранного jar
│   ├── Dialogs.java                   — единые диалоги: ошибка, предупреждение, подтверждение
│   └── controller/
│       ├── MainController.java        — главное окно: таблицы, фильтры, действия
│       ├── DonationDialogController.java — форма пожертвования
│       ├── DonorDialogController.java    — форма донора
│       └── StatisticsController.java     — окно статистики
├── model/                             — предметная модель
│   ├── Donor.java                     — донор
│   ├── Donation.java                  — пожертвование (основная сущность)
│   ├── DonationStatus.java            — enum: статусы + правила переходов
│   └── DonationCategory.java          — enum: направления помощи
├── repository/                        — работа с БД (только SQL)
│   ├── CrudRepository.java            — общий интерфейс
│   ├── DonorRepository.java
│   └── DonationRepository.java
├── service/                           — бизнес-логика и проверки
│   ├── DonorService.java
│   ├── DonationService.java           — в том числе составной фильтр
│   ├── DonationFilter.java            — условия отбора одним объектом
│   ├── StatisticsService.java         — расчёт показателей
│   └── Metric.java                    — показатель «название — значение»
├── exception/                         — собственные исключения
│   ├── BusinessException.java
│   ├── EntityNotFoundException.java
│   └── DataAccessException.java
├── util/
│   ├── DatabaseManager.java           — подключение JDBC, инициализация схемы
│   ├── Exporter.java                  — интерфейс экспорта (принимает File)
│   ├── ExcelExporter.java             — реализация .xlsx (Apache POI)
│   └── CsvExporter.java               — реализация .csv
└── ui/
    ├── ConsoleApp.java                — консольное меню КР №1 (без SQL)
    └── ConsoleInput.java              — безопасный ввод с консоли

src/main/resources/
├── fx/
│   ├── main.fxml                      — разметка главного окна
│   ├── donation-dialog.fxml           — форма пожертвования
│   ├── donor-dialog.fxml              — форма донора
│   ├── statistics.fxml                — окно статистики
│   └── styles.css                     — всё оформление интерфейса
├── db.properties                      — настройки подключения
└── schema.sql                         — таблицы + тестовые данные

database/                              — SQL-скрипты для защиты
docs/ER-diagram.md                     — ER-диаграмма
```

Слои: `FXML / Controller` → `Service` → `Repository (JDBC)` → `PostgreSQL`.
SQL-запросов в контроллерах нет, бизнес-правила в контроллерах не дублируются.

---

## 7. Бизнес-правила

1. **Назначение пожертвования обязательно** — от 3 до 150 символов (`DonationService.validate`).
2. **Сумма строго больше нуля и не более 1 000 000 руб.** (`DonationService.validate`).
3. **Донор должен существовать** — перед созданием пожертвования проверяется его ID
   (`DonationService.create`), на уровне БД дублируется внешним ключом.
   В интерфейсе донор выбирается из `ComboBox`, ввести ID вручную нельзя.
4. **Разрешены только переходы `NEW → CONFIRMED → COMPLETED`**, отмена возможна
   до завершения (`DonationStatus.canChangeTo`).
5. **Завершённое пожертвование нельзя изменить или удалить** — оно входит
   в отчётность фонда (`DonationService.update/delete`).
6. **Email донора уникален и должен быть корректным** (`DonorService.validate` + `UNIQUE` в БД).
7. **ФИО и город донора обязательны**, ФИО — от 3 до 100 символов, телефон проверяется по шаблону.

---

## 8. Валидация и обработка ошибок в JavaFX

| Ситуация | Реакция приложения |
|---|---|
| Пустое или короткое поле формы | красная подсказка в самой форме, окно не закрывается |
| Текст вместо суммы | «Сумма должна быть числом, например 15000 или 7500.50» |
| Дата начала позже даты окончания | предупреждение «Некорректные условия отбора» |
| Не выбрана строка в таблице | предупреждение «Запись не выбрана» |
| Нарушено бизнес-правило | `BusinessException` → текст правила в диалоге |
| Нет записи с таким ID | `EntityNotFoundException` → понятное сообщение |
| Ошибка подключения к БД / SQL | `DataAccessException` → диалог с описанием, без стека вызовов |

Пустых `catch` и вывода stack trace пользователю в проекте нет.

---

## 9. Что объяснять на защите

| Вопрос | Ответ по коду |
|---|---|
| Stage, Scene, Node | `FundApplication.start`: `Stage` — окно, `Scene` — содержимое, узлы — элементы из FXML |
| Зачем FXML | разметка отделена от логики: `src/main/resources/fx/*.fxml` |
| Как FXML связан с Controller | атрибут `fx:controller`, поля с `@FXML` по `fx:id`, методы в `onAction="#..."` |
| Как обновляется TableView | таблица привязана к `ObservableList`, метод `setAll()` перерисовывает её автоматически |
| Зачем ObservableList | список сам уведомляет таблицу об изменениях, ручной перерисовки нет |
| Где бизнес-логика | пакет `service/`, в контроллерах её нет |
| Где работа с данными | пакет `repository/`, только там SQL и `PreparedStatement` |
| Как обрабатываются исключения | свои исключения из `exception/` ловятся в контроллере и показываются через `Dialogs` |
| Как проверяются данные | формат — в контроллере формы, бизнес-правила — в сервисе |
| Как реализован поиск и фильтрация | `DonationFilter` + `DonationService.filter` (Stream API) |
| Как считается статистика | `StatisticsService.buildMetrics` по текущей выборке |
| Как запускается БД в Docker | `docker compose --env-file .env up -d --wait`, healthcheck `pg_isready`, порт 55432 |
| Как выполняется экспорт | `FileChooser` → `Exporter` (`ExcelExporter` / `CsvExporter`) по выбранному расширению |
| Полиморфизм | `ExcelExporter` и `CsvExporter` вызываются через тип `Exporter` |
| Enum | `DonationStatus` (с `canChangeTo`), `DonationCategory` |
| Связи таблиц | `donations.donor_id → donors.id`, `ON DELETE CASCADE` |

---

## 10. Файлы для сдачи

- исходный код — `src/`
- `docker-compose.yml` и локальный `.env` — развертывание PostgreSQL
- `pom.xml`
- SQL-скрипты — `database/create_database.sql`, `database/schema.sql`
- ER-диаграмма — `docs/ER-diagram.md`
- пример экспорта — `export_fund.xlsx`, `export_fund.csv`
- инструкция по запуску — этот файл
