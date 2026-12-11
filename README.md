# N'arts — Backend API

REST API of **N'arts**, an online shop for coloring books, paid **cash on delivery** in Tunisia.
The web client lives in [NartsFrontend](https://github.com/nahawandmanai/NartsFrontend).

[![CI](https://github.com/nahawandmanai/NartsBackend/actions/workflows/ci.yml/badge.svg)](https://github.com/nahawandmanai/NartsBackend/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white)

## Features

- **Catalogue**: public list of books; admins create, edit and delete books.
- **Accounts**: registration and login with **JWT** (HS256), passwords hashed with BCrypt, roles `CUSTOMER` and `ADMIN`.
- **Orders, cash on delivery**:
  - prices always come from the database, never from the client;
  - stock is checked and decremented in one transaction, with **pessimistic row locks**, so two customers can't buy the last copy;
  - the same book sent twice in a cart is merged, with a maximum of 20 copies per book;
  - delivery fee, **free above a threshold** (both configurable);
  - order life cycle enforced by a state machine: `PENDING → CONFIRMED → SHIPPED → DELIVERED`, cancellable until delivered, and **cancelling puts the books back in stock**;
  - customer name, phone, address, title and price are copied into the order, so later edits don't change past orders.
- **Notifications**: after the order is committed, the shop gets an e-mail (sent asynchronously; logged instead when mail isn't configured).
- **Errors** returned as RFC 9457 *problem details*, with messages the frontend can show.
- **Swagger UI** with an *Authorize* button for JWTs.

## Tech stack

Java 25 · Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security OAuth2 Resource Server, Mail) · PostgreSQL · springdoc-openapi · JUnit 5, Mockito, AssertJ, H2 (tests)

## Project structure

```
src/main/java/com/narts/backend
├── auth/     login, registration, JWT creation
├── book/     Book entity, catalogue API, sample data
├── order/    orders, items, pricing, status life cycle, e-mail notification
├── user/     User entity, roles, first admin account
└── config/   security rules, CORS, OpenAPI, async
```

## API overview

| Method | Endpoint | Access |
|---|---|---|
| `POST` | `/api/auth/register` | public |
| `POST` | `/api/auth/login` | public |
| `GET` | `/api/auth/me` | logged in |
| `GET` | `/api/books`, `/api/books/{id}` | public |
| `POST` `PUT` `DELETE` | `/api/books/**` | admin |
| `GET` | `/api/orders/pricing` | public |
| `POST` | `/api/orders` | logged in |
| `GET` | `/api/orders/mine` | logged in |
| `GET` | `/api/orders` | admin |
| `PATCH` | `/api/orders/{id}/status` | admin |

Full, interactive documentation: **http://localhost:8080/swagger-ui.html** once the app is running.

## Running locally

Requirements: **JDK 25** and **PostgreSQL** (a database named `narts`).

```bash
# 1. Create the database (once)
createdb -U postgres narts

# 2. Choose the first admin's password (8+ characters)
export ADMIN_PASSWORD='choose-a-strong-password'

# 3. Start the API on http://localhost:8080
./mvnw spring-boot:run
```

Tables are created automatically, and four sample books are added on first start.

## Configuration

All settings have development defaults in `application.properties` and can be overridden with environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/narts` | database URL |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | database credentials |
| `JWT_SECRET` | dev-only value | JWT signing key, 32+ characters. **Always set it in production.** |
| `JWT_EXPIRATION` | `24h` | token lifetime |
| `ADMIN_EMAIL` | `admin@narts.com` | e-mail of the first admin |
| `ADMIN_PASSWORD` | *(none)* | first admin's password; without it no admin is created |
| `CORS_ORIGINS` | `http://localhost:4200` | allowed frontend origins, comma-separated |
| `DELIVERY_FEE` | `8.00` | delivery fee (TND) |
| `FREE_DELIVERY_THRESHOLD` | `99.00` | subtotal from which delivery is free |
| `ORDER_NOTIFY_EMAIL` | shop address | where new-order e-mails go |
| `SPRING_MAIL_*` | *(none)* | SMTP settings; without them, new orders are only logged |

The admin account is created only when the users table is empty, so `ADMIN_PASSWORD` is only needed on the first start.

## Tests

```bash
./mvnw test
```

- `OrderServiceTest`: unit tests (Mockito) of the order rules: totals and free delivery, stock checks, merged quantities, allowed and forbidden status changes, restocking on cancellation.
- `UserSeederTest`: the admin account is created only from configuration, never with a built-in password.
- `NartsBackendApplicationTests`: starts the whole application on an in-memory H2 database, so **no PostgreSQL is needed to run the tests**.
