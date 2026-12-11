# SAD - smart agent development

Система для постановки задач агентам и фиксации результата выполнения.

Локальный Spring Boot backend для программных агентов. Сервис хранит задачи,
результаты, журнал действий, затронутые классы и простую scrum-доску.

## Стек

- Java 21, Spring Boot 4.1.2, Spring Web MVC;
- Spring Data JPA/Hibernate без Spring Security;
- PostgreSQL 16 и Liquibase;
- Maven Wrapper, Docker и Docker Compose.

## Запуск

Для локальной Java-сборки требуется JDK 21:

```sh
./mvnw verify
```

Для локального запуска через Docker Compose выполните команды.

```sh
docker compose up -d --build
curl http://localhost:8080/actuator/health
```

Контейнер PostgreSQL создаёт базу из `POSTGRES_DB` при первом запуске с пустым томом.
При использовании существующего тома выберите уже созданную базу.
Spring Boot подключается к ней и запускает миграции Liquibase. Hibernate проверяет схему.

Для запуска приложения с отдельной PostgreSQL передайте
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD`.
Учётной записи приложения нужны права для миграций в выбранной базе.

| Переменная Compose | Назначение |
|---|---|
| `APP_PORT` | Внешний порт приложения. По умолчанию 8080 |
| `POSTGRES_DB` | Имя базы приложения. По умолчанию `auto_dev_app` |
| `POSTGRES_USER` | Пользователь PostgreSQL для локального запуска |
| `POSTGRES_PASSWORD` | Пароль пользователя PostgreSQL |
| `POSTGRES_EXPOSED_PORT` | Порт PostgreSQL на локальной машине. По умолчанию 65432 |
| `DB_POOL_SIZE` | Максимум соединений HikariCP. По умолчанию 10 |

Compose также принимает прежние имена `POSTGRES_APP_DB`, `POSTGRES_ADMIN_USER`
и `POSTGRES_ADMIN_PASSWORD`, если соответствующие новые переменные не заданы.

## HTML-интерфейс

После запуска откройте `http://localhost:8080/ui`.

- `/ui` — обзор состояний и последних записей;
- `/ui/tasks` — read-only список задач агентов с фильтрами;
- `/ui/tasks/{id}` — постановка, результат, затронутые классы и журнал действий;
- `/ui/scrum` — scrum-очередь и форма создания новой задачи для агента.

HTML-интерфейс не создаёт и не изменяет основные задачи, результаты, действия или
затронутые классы. Единственная операция записи из браузера — создание записи в
`scrum_board_item`; редактирование и удаление scrum-записей через HTML не доступны.

## API

Базовый prefix: `/api/v1`.

### Неделимость задач

- Перед созданием задачи агент обязан найти существующую SAD-задачу, постановка или контекст которой соответствует текущему запросу пользователя, и продолжить работу в ней.
- Одна пользовательская задача является одной неделимой SAD-задачей. Исследование, реализация, проверки, повторные попытки, исправления, обновления документации или правил, обнаруженные по ходу инциденты и связанные уточнения фиксируются действиями и результатом этой же задачи.
- Нельзя создавать отдельные SAD-задачи для подзадач, этапов, проверок или вспомогательных действий, которые служат одному запрошенному результату.
- Новая SAD-задача создаётся только по явному указанию пользователя выделить отдельную задачу либо для действительно независимой работы с отдельным запрошенным результатом.
- Если дубликат создан ошибочно, его историю нельзя удалять: запись переводится в терминальный статус с явной ссылкой на основную задачу, а дальнейшие действия ведутся только в основной задаче.

### Задачи

- `POST /tasks`
- `GET /tasks?module=planner&status=IN_PROGRESS`
- `GET /tasks/{taskId}`
- `PUT /tasks/{taskId}`
- `PATCH /tasks/{taskId}/result`
- `DELETE /tasks/{taskId}`
- `GET /tasks/{taskId}/history`

Создание задачи:

```sh
curl -X POST http://localhost:8080/api/v1/tasks \
  -H 'Content-Type: application/json' \
  -d '{"title":"Добавить API","specification":"Реализовать историю","module":"planner"}'
```

Запись результата:

```sh
curl -X PATCH http://localhost:8080/api/v1/tasks/1/result \
  -H 'Content-Type: application/json' \
  -d '{"status":"COMPLETED","resultDescription":"API создано и проверено"}'
```

Состояния задачи: `PLANNED`, `IN_PROGRESS`, `COMPLETED`, `FAILED`.

### Затронутые классы

- `POST /tasks/{taskId}/affected-classes`
- `GET /tasks/{taskId}/affected-classes`
- `PUT /tasks/{taskId}/affected-classes/{classId}`
- `DELETE /tasks/{taskId}/affected-classes/{classId}`

```sh
curl -X POST http://localhost:8080/api/v1/tasks/1/affected-classes \
  -H 'Content-Type: application/json' \
  -d '{"className":"ru.example.TaskService","changeDescription":"Добавлен журнал"}'
```

### Журнал действий

- `POST /tasks/{taskId}/actions`
- `GET /tasks/{taskId}/actions`
- `PUT /tasks/{taskId}/actions/{actionId}`
- `DELETE /tasks/{taskId}/actions/{actionId}`

```sh
curl -X POST http://localhost:8080/api/v1/tasks/1/actions \
  -H 'Content-Type: application/json' \
  -d '{"actionDescription":"Создана миграция","actionResult":"Таблицы готовы"}'

curl http://localhost:8080/api/v1/tasks/1/history
```

### Scrum-доска

- `POST /scrum-items`
- `GET /scrum-items?module=planner`
- `GET /scrum-items/{itemId}`
- `PUT /scrum-items/{itemId}`
- `DELETE /scrum-items/{itemId}`

```sh
curl -X POST http://localhost:8080/api/v1/scrum-items \
  -H 'Content-Type: application/json' \
  -d '{"title":"История агента","description":"Добавить API","module":"planner"}'
```

Ошибки возвращаются единообразно: `timestamp`, `status`, `error`, `message`,
`path`, `fieldErrors`.

## CI-заготовки

Скрипты находятся в `ci/`. По умолчанию `sh ci/pipeline.sh` только тестирует,
собирает JAR и вычисляет версию. Tag, image push и deploy требуют отдельных
opt-in переменных. Полный контракт описан в `ci/README.md`.

К проекту намеренно не подключены `.gitlab-ci.yml`, Telegram, SonarQube,
Kubernetes, Swarm или frontend.
