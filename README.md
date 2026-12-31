# Bank Cards REST API

REST-приложение на Spring Boot для управления банковскими картами: регистрация и вход с JWT в cookie, выпуск карт, переводы между картами, роли `ADMIN`/`USER`, маскирование номеров и ежедневная деактивация просроченных карт.

## О проекте

Учебный backend банка:

- аутентификация через `POST /auth/signIn` — JWT (HS256, `jjwt`) кладётся в cookie `JWT` и проверяется фильтром `TokenFilter` на каждом запросе;
- роли хранятся в `users.role_id`: `BANNED = 0`, `USER = 1`, `ADMIN = 2` (enum `RoleType`), при регистрации выдаётся `USER`;
- карты: генерация номера вида `1189 XXXX XXXX NNNN`, срок действия 2 года, статусы `ACTIVE` / `DEACTIVATED`; раз в день планировщик переводит просроченные карты в `DEACTIVATED`;
- переводы между картами с проверкой владельца и достаточности баланса;
- схема БД создаётся Liquibase-миграциями из `src/main/resources/db/changelog`;
- OpenAPI/Swagger UI через `springdoc`.

Диаграмма классов: [`uml-bank-card.png`](uml-bank-card.png) (исходник — [`uml-bank-card.puml`](uml-bank-card.puml), также есть [`uml-bank-card.svg`](uml-bank-card.svg)).

## Стек

| Технология | Версия / примечание |
| --- | --- |
| Java | 21 (`java.version` в `pom.xml`) |
| Spring Boot | 3.5.7 |
| Spring Web, Data JPA, Security, Validation, Mail | стартеры Spring Boot |
| PostgreSQL | драйвер `org.postgresql:postgresql` (runtime) |
| Liquibase | 5.0.1 |
| JWT | `io.jsonwebtoken` jjwt-api / jjwt-impl / jjwt-jackson 0.13.0 |
| OpenAPI | `springdoc-openapi-starter-webmvc-ui` 2.8.14 |
| Lombok | `org.projectlombok:lombok` |
| Тесты | `spring-boot-starter-test` (JUnit 5, Mockito, AssertJ), `spring-restdocs-mockmvc` |
| Сборка | Maven Wrapper (`mvnw` / `mvnw.cmd`), Maven 3.9.16 |
| Инфраструктура | Docker Compose (`docker-compose.yml`, `alt-docker-compose.yml`) |

## Структура

```
src/main/java/com/example/bankcards
├── BankRestMainApplication.java
├── config/
│   ├── SecurityConfig.java        # stateless-цепочка, CORS для localhost:3000, TokenFilter перед UsernamePasswordAuthenticationFilter
│   ├── OpenApiConfig.java         # заголовок "Bank Cards API"
│   └── SchedulerConfig.java       # @EnableScheduling (отключается свойством scheduler.enabled=false)
├── controller/
│   ├── SecurityController.java    # /auth: signUp, signIn (выдаёт JWT-cookie)
│   ├── CardController.java        # /api/card: выпуск карты
│   ├── UserController.java        # /user: карты пользователя, переводы
│   └── AdminController.java       # /admin: пользователи, все карты, удаление карты
├── service/
│   ├── UserService.java           # UserDetailsService, роли, карты по email
│   └── CardService.java           # генерация номера, маскирование, перевод, удаление
├── repository/                    # UserRepository, CardRepository (Spring Data JPA)
├── entity/                        # User, Card, Role
├── dto/                           # SignUp, SignIn, DeleteCardDto, SendMoneyDto, CardResponseDto, UserViewDto
├── security/
│   ├── JWT.java                   # генерация и разбор токена, извлечение cookie JWT
│   ├── TokenFilter.java           # OncePerRequestFilter: cookie -> SecurityContext
│   └── UserDetailsImpl.java
└── util/
    ├── RoleType.java              # BANNED(0), USER(1), ADMIN(2), fromCode(...)
    ├── ConstStatus.java           # ACTIVE, INACTIVE, DELETED, BLOCKED
    └── SchedulerCard.java         # @Scheduled(cron = "@daily"): просроченные карты -> DEACTIVATED

src/main/resources/
├── application.yml
└── db/changelog/                  # db.changelog-master.yaml + changeset/ и migration/

docs/                              # статический Swagger UI для GitHub Pages
```

## Запуск локально

Требования: JDK 21+ (сборка проверена на JDK 21), Docker (для PostgreSQL), Git.

1. Клонировать репозиторий:

   ```powershell
   git clone https://github.com/kekich119/bank-card
   cd bank-card
   ```

2. Поднять PostgreSQL:

   ```powershell
   docker compose up -d
   ```

   Создаётся база `bank_db` (пользователь `kekich`, пароль `12345`, порт `5432`) — те же значения, что в `src/main/resources/application.yml`. Если `docker-compose.yml` не запускается, есть `alt-docker-compose.yml` (аналогичное содержимое с именованным volume).

3. Создать `src/main/resources/mail-secret.properties` (файл импортируется в `application.yml` и в репозиторий не входит), например:

   ```properties
   MAIL_PASS=<пароль приложения для SMTP>
   ```

   Отправка писем пока не подключена (код в `CardController` закомментирован), но импорт файла обязателен для старта; переменная `MAIL_PASS` используется в `spring.mail.password`.

4. Запустить приложение:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   (Linux/macOS: `./mvnw spring-boot:run`). Приложение слушает порт `8080`.

5. Swagger UI: <http://localhost:8080/swagger-ui/index.html>, OpenAPI JSON: `http://localhost:8080/api-docs`. Статическая копия документации: <https://kekich119.github.io/bank-card/>.

Сборка jar и запуск:

```powershell
.\mvnw.cmd package
java -jar target\bank_rest-main-0.0.1-SNAPSHOT.jar
```

Настройки в `application.yml`: `bank_rest-main.app.secret` (ключ подписи JWT), `bank_rest-main.app.expirationMs` (`7200000`, время жизни токена и `Max-Age` cookie), `spring.datasource.*`, `server.port` (`8080`), `spring.config.import: mail-secret.properties`. Стандартные переменные окружения Spring Boot (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`) и `MAIL_PASS` позволяют переопределить значения без правки файла.

## API

JWT передаётся в cookie `JWT` (выставляется в `POST /auth/signIn`). Все эндпоинты, кроме `/auth/**` и Swagger UI, требуют аутентификации; `ADMIN`-эндпоинты дополнительно проверяют роль.

| Метод | Путь | Доступ | Тело запроса | Ответ |
| --- | --- | --- | --- | --- |
| POST | `/auth/signUp` | все | `{"name", "email", "password"}` | `201` созданный пользователь (роль `USER`); `400` `"Email already exists"` |
| POST | `/auth/signIn` | все | `{"username", "password"}` | `200` + cookie `JWT`; `401` при неверных данных |
| POST | `/api/card/create` | USER | — (cookie `JWT`) | `201` `"your card has created"`; новая карта: номер `1189 XXXX XXXX NNNN`, статус `ACTIVE`, баланс `0`, срок 2 года |
| GET | `/user/get/cards/hide` | USER | — | `200` список карт с маскированным номером `**** **** **** NNNN`; `404` `"You haven't cards"` |
| GET | `/user/get/cards/full` | USER | — | `200` список карт с полными номерами |
| POST | `/user/send-money` | USER | `{"amount", "cardNumberFrom", "cardNumberTo"}` | `200` `"success"`; `400` `"fail, you don't have enough money for translation"`; `403` `"You not the owner of the card"` |
| GET | `/admin/get/all/users` | ADMIN | — | `200` список пользователей без паролей (`UserViewDto`), `403` для остальных |
| GET | `/admin/get/all/cards` | ADMIN | — | `200` все карты, `403` для остальных |
| POST | `/admin/manage/card/delete` | ADMIN | `{"cardNumber"}` | `200` `"success delete"`; `404` `"Incorrect card number"`; `403` для остальных |

Скриншот Swagger UI из репозитория: [`api.png`](api.png).

## Тесты

```powershell
.\mvnw.cmd test
```

43 теста (JUnit 5, Mockito, MockMvc standalone, AssertJ) — не требуют PostgreSQL, SMTP и Docker:

- `SecurityControllerTest`, `UserControllerSendMoneyTest`, `AdminControllerTest`, `UserControllerTest` — контроллеры: регистрация/вход, cookie `JWT`, переводы, проверка ролей, маскирование номеров;
- `JwtTest` — генерация и разбор токена, истёкший токен, чужая подпись, подмена подписи, чтение cookie;
- `CardServiceTest`, `UserServiceTest` — бизнес-логика с моками репозиториев (генерация номеров, переводы, удаление, роли, `UserDetailsService`);
- `SchedulerCardTest`, `RoleTypeTest`, `DtoValidationTest` — планировщик, роли, валидация DTO.
