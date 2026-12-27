# RentHub Backend

REST API for RentHub, a rental platform for students in Nepal. Students find rooms, flats and hostels near their college, book them, sign the lease and pay rent online. Landlords manage listings and tenants, and administrators verify users and moderate content.

The web app is in a separate repository: [Renthub-frontend](https://github.com/Pranay0702/Renthub-frontend).

## Features

- **Accounts:** student, landlord and admin roles, JWT login, password reset by email, rate-limited login
- **Listings:** photos, 360° tours, video, separate rooms, amenities, house rules and renting terms
- **Search:** city, type, price, bedrooms, furnishing, amenities, distance to a college, or an area of the map
- **Bookings:** request, approve, reject, cancel and vacate notice, with locking so one room cannot be booked twice
- **Rent:** monthly payments by eSewa or confirmed cash, with reminders before the due date
- **Leases:** generated agreement, signatures from both sides, PDF download
- **Verification:** identity documents in private storage, reviewed by an admin
- **More:** messaging, notifications, reviews, reports, favourites, roommate matching, recommendations and analytics

## Built with

Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, PostgreSQL, Flyway, OpenPDF, springdoc OpenAPI, JUnit 5 and Mockito.

## Getting started

You need Java 21 or newer and PostgreSQL. Maven is included through the wrapper.

1. Create an empty database:
   ```sql
   CREATE DATABASE renthub;
   ```
2. Create your settings file and fill it in:
   ```bash
   cp .env.example .env
   ```
3. Start the API:
   ```bash
   ./mvnw spring-boot:run
   ```

The API runs at `http://localhost:8080`. Flyway creates and updates the tables on start-up.

Interactive API documentation: `http://localhost:8080/swagger-ui.html`

## Settings

These are read from `.env`, which is never committed. [.env.example](.env.example) has the full template.

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | Signs login tokens. Required, at least 32 characters |
| `FRONTEND_URL` | Used in password reset links and eSewa return addresses |
| `ALLOWED_ORIGINS` | Web addresses allowed to call the API |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Creates this admin at start-up if the email is not registered |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail address and app password. If empty, reset links are written to the log |
| `SEED_DEMO_DATA` | `true` loads demo users and listings |
| `ESEWA_*` | eSewa merchant details. The defaults use the eSewa sandbox, which takes test money only |

## Tests

```bash
./mvnw test
```

## Project structure

Code is grouped by feature under `src/main/java/com/rentHub`. Each feature has its own controllers, services, repositories, entities and DTOs.

| Package | Responsibility |
|---|---|
| `auth` | Accounts, login, profiles, verification |
| `property`, `college` | Listings, rooms, search, college distances |
| `booking`, `lease`, `payment` | Tenancy from request to monthly rent |
| `messaging`, `notification` | Communication |
| `review`, `report`, `favorite` | Feedback and saved homes |
| `roommate`, `recommendation`, `analytics` | Matching, suggestions and statistics |
| `admin` | Moderation |
| `shared` | Configuration, errors, file storage, email |

Database migrations are in `src/main/resources/db/migration`.

## Uploaded files

Listing photos are saved in `uploads/`. Identity documents and leases go to `private-uploads/` and can only be opened through the API by people allowed to see them. Neither folder is committed.
