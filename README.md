# Book Worm - E-Bookstore Backend

Spring Boot backend for the Book Worm e-bookstore (AI Specialist capstone). It implements the
customer journey from the wireframes: browse and search books, view product details and reviews,
cart with coupon, delivery address, payment (credit card, debit card, UPI, wallet), purchase
confirmation, order history with *Buy In Again*, 48-hour cancellation, wishlist and followed writers.

| | |
|---|---|
| Java | 8 |
| Framework | Spring Boot 2.7.18 (Web, Data JPA, Security, Validation) |
| Database | PostgreSQL |
| Auth | JWT bearer tokens, BCrypt password hashes |
| API contract | [`docs/bookworm-openapi.yaml`](docs/bookworm-openapi.yaml) (OpenAPI 3.0.3, 38 operations) |

## Run locally

1. Install PostgreSQL and create the database:
   ```
   CREATE DATABASE bookworm;
   ```
2. Configure the connection. Defaults are in
   [`application.properties`](src/main/resources/application.properties); override with environment
   variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, or put overrides in a git-ignored
   `src/main/resources/application-local.properties`, for example:
   ```
   spring.datasource.password=<your password>
   ```
3. Build and start:
   ```
   mvn clean install
   mvn spring-boot:run
   ```
   The API is served at `http://localhost:8080/api/v1`. Tables are created automatically and the
   catalogue from the wireframes (books, categories, the `SAVE100` coupon) is seeded on first start.

## API documentation

All paths are relative to `/api/v1`. Endpoints marked *public* need no token; all others need
`Authorization: Bearer <token>` from `POST /auth/login`.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register` (public), `POST /auth/login` (public), `GET /users/me`, `GET /users/me/gift-points` |
| Catalogue | `GET /categories`, `GET /books` (`q`, `categoryId`, `language`, `format`, `minPrice`, `maxPrice`, `sort`, `page`, `size`), `GET /books/bestsellers`, `GET /books/new-launches`, `GET /books/{id}`, `GET /books/{id}/related` (all public), `GET /books/recommended` |
| Reviews | `GET /books/{id}/reviews` (public), `POST /books/{id}/reviews` |
| Writers | `GET /authors/{id}` (public), `PUT` / `DELETE /authors/{id}/follow`, `GET /users/me/writers` |
| Wishlist | `GET /wishlist`, `PUT` / `DELETE /wishlist/{bookId}` |
| Cart | `GET` / `DELETE /cart`, `POST /cart/items`, `PUT` / `DELETE /cart/items/{bookId}`, `PUT` / `DELETE /cart/coupon` |
| Addresses | `GET` / `POST /addresses`, `PUT` / `DELETE /addresses/{id}` |
| Orders | `GET` / `POST /orders`, `GET /orders/{id}`, `POST /orders/{id}/cancel`, `POST /orders/{id}/buy-again` |
| Payments | `POST` / `GET /orders/{id}/payments` |

### Business rules

- **One pricing rule** for cart, order and payment:
  `total = subtotal + tax + deliveryCharges - couponDiscount - giftPointsDiscount`
  (tax 12 %, delivery free, 1 gift point = Rs. 1; configurable in `application.properties`).
- **Order lifecycle:** `PENDING_PAYMENT` -> `CONFIRMED` (payment succeeds) or `CANCELLED`.
  Cancelling is allowed within 48 hours of placement (`cancellableUntil`), otherwise `409`.
  Redeemed gift points are refunded on cancellation.
- **Payments** are simulated. Card number and CVV are validated in memory only and never stored or
  returned; only the last 4 digits (`cardLast4`) are kept. A failed card payment returns `402`.
- **Errors** use one JSON shape: `{timestamp, status, error, message}`.

### Example

```
curl -X POST localhost:8080/api/v1/auth/register -H "Content-Type: application/json" \
  -d '{"firstName":"Asha","lastName":"Rao","email":"asha@example.com","password":"password123"}'
curl -X POST localhost:8080/api/v1/auth/login -H "Content-Type: application/json" \
  -d '{"email":"asha@example.com","password":"password123"}'
curl localhost:8080/api/v1/books?q=minimalism
```

## Tests

- **Integration tests** (H2 in PostgreSQL mode, no database needed): `mvn test`
- **API tests against the running app and PostgreSQL** - calls all 38 operations, validates every
  request/response against the OpenAPI spec and checks the saved data:
  ```
  pip install openapi-core requests pyyaml
  set PGPASSWORD=<postgres password>
  python api-tests/api_test.py
  ```

## Project layout

```
src/main/java/com/bookworm
  controller/   REST controllers
  service/      business logic (pricing, cart, orders, payments, catalogue, ...)
  repository/   Spring Data JPA repositories
  entity/       JPA entities and enums
  dto/          request/response models (mirror the OpenAPI schemas)
  security/     JWT service, filter and security configuration
  exception/    ApiException and the global error handler
  config/       first-start data seeder
docs/           OpenAPI specification
api-tests/      end-to-end API test script
```
