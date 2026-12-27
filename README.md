# RentHub Backend

REST API for RentHub, a rental platform for students in Nepal. Students find rooms, flats and hostels near their college, book them, sign the lease and pay rent online. Landlords manage listings and tenants, and administrators verify users and moderate content.

| Looking for | Go to |
|---|---|
| Web app and screenshots | [Renthub-frontend](https://github.com/Pranay0702/Renthub-frontend) |
| Requirements | [docs/SRS.md](docs/SRS.md) |
| Diagrams | [Architecture](#architecture), [database](#database), [how it works](#how-it-works) |
| Charts | [Project in numbers](#project-in-numbers), [timeline](#timeline) |
| Setup | [Getting started](#getting-started) |

## Features

- **Accounts:** student, landlord and admin roles, JWT login, password reset by email
- **Listings:** photos, 360° tours, video, separate rooms, amenities, house rules and renting terms
- **Search:** city, type, price, bedrooms, furnishing, amenities, distance to a college, or an area of the map
- **Saved searches:** a notification and an email when a new home matches
- **Visits:** a student asks for a time, the landlord accepts or suggests another, and both are reminded
- **Bookings:** request, approve, reject, cancel and vacate notice, with locking so one room cannot be booked twice
- **Rent:** monthly payments by eSewa, Khalti or confirmed cash, with reminders before the due date
- **Leases:** generated agreement, signatures from both sides, PDF download
- **Verification:** identity documents in private storage, reviewed by an admin
- **More:** messaging, notifications, reviews, reports, favourites, roommate matching, recommendations and analytics

## Architecture

```mermaid
flowchart TB
    B["Web browser<br/>React 19 app"]
    subgraph API["RentHub API, Spring Boot 3.5"]
        F["Security<br/>JWT, roles, rate limits"]
        C["Controllers<br/>REST endpoints"]
        V["Services<br/>business rules"]
        P["Repositories<br/>Spring Data JPA"]
        J["Scheduled jobs<br/>rent and visit reminders, new home alerts,<br/>unfinished payments, ending tenancies"]
        F --> C --> V --> P
        J --> V
    end
    D[("PostgreSQL<br/>Flyway migrations")]
    U["uploads<br/>listing photos and tours"]
    X["private-uploads<br/>identity documents and leases"]
    E["eSewa and Khalti<br/>payment check"]
    M["Mail server<br/>password reset, alerts, visits"]
    B -->|"JSON over HTTP"| F
    P --> D
    V --> U
    V --> X
    V --> E
    V --> M
```

### Data flow

```mermaid
flowchart LR
    S([Student])
    L([Landlord])
    A([Administrator])
    P1(("1<br/>Accounts"))
    P2(("2<br/>Listings<br/>and search"))
    P3(("3<br/>Bookings<br/>and leases"))
    P4(("4<br/>Rent"))
    P5(("5<br/>Moderation"))
    D1[("Users")]
    D2[("Properties")]
    D3[("Bookings")]
    D4[("Payments")]
    S -->|"details"| P1
    L -->|"details, document"| P1
    P1 <--> D1
    L -->|"listing, media"| P2
    P2 -->|"results"| S
    P2 <--> D2
    S -->|"request"| P3
    L -->|"decision"| P3
    P3 <--> D3
    S -->|"payment"| P4
    L -->|"cash confirmation"| P4
    D3 --> P4
    P4 <--> D4
    A -->|"decision"| P5
    P5 --> D1
    P5 --> D2
```

## Database

There are 28 tables, shown here in four groups. Only the main columns are listed.

### People

```mermaid
erDiagram
    users ||--o| student_profiles : has
    users ||--o| landlord_profiles : has
    users ||--o{ verification_requests : submits
    users ||--o| roommate_profiles : has
    users {
        uuid id PK
        varchar full_name
        varchar email
        text password_hash
        user_role role
        boolean is_verified
        boolean is_active
    }
    verification_requests {
        uuid id PK
        uuid user_id FK
        varchar document_type
        verification_status status
        uuid reviewed_by FK
    }
    roommate_profiles {
        uuid id PK
        uuid user_id FK
        numeric budget_min
        numeric budget_max
        varchar preferred_city
    }
```

### Listings

```mermaid
erDiagram
    users ||--o{ properties : lists
    properties ||--o{ property_images : has
    properties ||--o{ property_videos : has
    properties ||--o{ property_360_tours : has
    properties ||--o{ property_rooms : has
    properties ||--o{ availability_slots : has
    properties ||--o{ property_amenity_mapping : has
    amenities ||--o{ property_amenity_mapping : "used in"
    properties {
        uuid id PK
        uuid landlord_id FK
        varchar title
        property_type property_type
        numeric rent_amount
        varchar city
        numeric latitude
        numeric longitude
        integer bedrooms
        availability_status availability_status
    }
    property_rooms {
        uuid id PK
        uuid property_id FK
        varchar room_label
        numeric rent_amount
        availability_status availability_status
    }
```

### Bookings, leases and rent

```mermaid
erDiagram
    users ||--o{ bookings : requests
    properties ||--o{ bookings : receives
    property_rooms |o--o{ bookings : "booked in"
    bookings ||--o{ payments : "paid by"
    bookings ||--o| lease_agreements : has
    bookings ||--o| tenancy_notices : has
    bookings {
        uuid id PK
        uuid property_id FK
        uuid room_id FK
        uuid student_id FK
        booking_status booking_status
        date move_in_date
        integer duration_months
        date lease_end_date
        numeric booking_amount
    }
    payments {
        uuid id PK
        uuid booking_id FK
        uuid payer_id FK
        integer month_number
        numeric amount
        varchar payment_method
        payment_status payment_status
        varchar transaction_reference
        varchar gateway_reference
    }
    lease_agreements {
        uuid id PK
        uuid booking_id FK
        text terms
        timestamp student_signed_at
        timestamp landlord_signed_at
    }
    tenancy_notices {
        uuid id PK
        uuid booking_id FK
        integer notice_days
        date vacate_date
        varchar status
    }
```

### Communication and activity

```mermaid
erDiagram
    users ||--o{ conversations : joins
    properties |o--o{ conversations : about
    conversations ||--o{ messages : contains
    users ||--o{ notifications : receives
    users ||--o{ favorites : saves
    properties ||--o{ favorites : "saved in"
    users ||--o{ reviews : writes
    properties ||--o{ reviews : receives
    users ||--o{ reports : files
    properties ||--o{ reports : receives
    users |o--o{ property_views : makes
    properties ||--o{ property_views : receives
    users ||--o{ search_history : makes
    users ||--o{ saved_searches : keeps
    users ||--o{ property_visits : "asks for"
    properties ||--o{ property_visits : receives
    conversations {
        uuid id PK
        uuid student_id FK
        uuid landlord_id FK
        uuid property_id FK
    }
    messages {
        uuid id PK
        uuid conversation_id FK
        uuid sender_id FK
        text message
        boolean is_read
    }
    reviews {
        uuid id PK
        uuid property_id FK
        uuid reviewer_id FK
        integer rating
        text comment
    }
    saved_searches {
        uuid id PK
        uuid user_id FK
        varchar name
        jsonb filters
        boolean email_alerts
        timestamp checked_until
    }
    property_visits {
        uuid id PK
        uuid property_id FK
        uuid student_id FK
        timestamptz visit_at
        varchar status
    }
```

The last table, `colleges`, stores the college locations used for distance search and has no foreign keys.

## How it works

### Login

```mermaid
sequenceDiagram
    actor U as User
    participant W as Web app
    participant A as API
    participant D as Database
    U->>W: Email and password
    W->>A: POST /api/auth/login
    A->>D: Find user
    D-->>A: User and password hash
    A->>A: Check password with BCrypt
    alt Correct
        A-->>W: JWT, valid for 24 hours
        W->>A: Next requests carry the JWT
    else Wrong or suspended
        A-->>W: Error message
    end
```

### Search

```mermaid
sequenceDiagram
    actor S as Student
    participant W as Web app
    participant A as API
    participant D as Database
    S->>W: Change a filter or move the map
    W->>A: GET /api/properties with filters and map area
    A->>D: Query active listings
    D-->>A: One page of listings
    A-->>W: Listings with photos and rent
    W-->>S: Cards and price pins
```

### Saved search alerts

```mermaid
sequenceDiagram
    actor S as Student
    participant A as API
    participant D as Database
    participant M as Mail server
    S->>A: POST /api/saved-searches with name and filters
    A->>D: Save
    loop Every 10 minutes
        A->>D: Find homes listed since the last check that match
        opt New homes found
            A-->>S: Notification
            A->>M: Email, unless switched off
        end
    end
```

### Visiting a home

```mermaid
stateDiagram-v2
    [*] --> Requested: student asks for a time
    Requested --> Accepted: landlord accepts
    Requested --> Declined: landlord declines
    Requested --> Proposed: landlord suggests another time
    Accepted --> Proposed: landlord suggests another time
    Proposed --> Accepted: student accepts
    Requested --> Cancelled: either side cancels
    Proposed --> Cancelled: either side cancels
    Accepted --> Cancelled: either side cancels
    Requested --> Expired: time passes
    Proposed --> Expired: time passes
    Accepted --> Completed: time passes
```

Phone numbers are part of a visit only once it is accepted.

### Booking

```mermaid
sequenceDiagram
    actor S as Student
    participant A as API
    participant D as Database
    actor L as Landlord
    S->>A: POST /api/bookings
    A->>D: Check availability and save as pending
    A-->>L: Notification
    L->>A: PATCH /api/bookings/{id}/status
    A->>D: Lock the property and check again
    alt Approved
        A->>D: Confirm booking and mark room as taken
    else Rejected
        A->>D: Reject booking
    end
    A-->>S: Notification
```

The states a booking goes through:

```mermaid
stateDiagram-v2
    [*] --> Pending: student sends request
    Pending --> Confirmed: landlord approves
    Pending --> Rejected: landlord rejects
    Pending --> Cancelled: student cancels
    Confirmed --> Cancelled: student cancels
    Confirmed --> Completed: vacate date or lease end
    Rejected --> [*]
    Cancelled --> [*]
    Completed --> [*]
```

### Monthly rent online

```mermaid
sequenceDiagram
    actor S as Student
    participant W as Web app
    participant A as API
    participant E as eSewa
    S->>W: Pay this month
    W->>A: POST /api/payments/initiate
    A-->>W: Signed payment form
    W->>E: Send the form
    S->>E: Approve the payment
    E-->>W: Return with signed result
    W->>A: POST /api/payments/esewa/verify
    A->>A: Check the signature
    A->>E: Ask for the payment status
    E-->>A: Complete
    A->>A: Mark the month as paid
    A-->>W: Payment successful
```

Khalti works the same way. The API registers the payment first and gets the address of Khalti's payment page, and there is no signed form.

The API never trusts the browser alone. A month is marked as paid only after eSewa or Khalti confirms it. If a student closes the browser after paying, a job asks again every 10 minutes and settles the payment.

Each provider is one class that implements `PaymentGateway`. Adding another provider means adding a class and its name in `PaymentMethod`.

### Messages

```mermaid
sequenceDiagram
    actor S as Student
    participant A as API
    participant D as Database
    actor L as Landlord
    S->>A: POST /api/messages
    A->>D: Find or create the conversation, save the message
    A->>D: Create a notification
    L->>A: Open the conversation
    A->>D: Load messages
    A-->>L: Messages
    L->>A: Mark as read
```

### Identity verification

```mermaid
flowchart LR
    A[User uploads a document] --> B[Saved in private storage]
    B --> C{Administrator review}
    C -->|Approve| D[User is verified]
    C -->|Reject| E[User sees the reason]
    E --> A
```

## Performance and security

### Load test

Measured with 5,000 listings, 2,000 users and 100 simultaneous connections on an Apple M1 laptop that also ran the database and the load generator.

| Request | Before (per second) | After (per second) |
|---|---|---|
| Search | 102 | 706 |
| Keyword search | 114 | 502 |
| Map area | 30 | 478 |
| Distance to a college | 0, timed out | 601 |

Mixed browsing traffic after the changes:

| Simultaneous connections | Requests per second | Failed requests |
|---|---|---|
| 100 | 1,439 | 0 |
| 500 | 1,214 | 0 |
| 1,000 | 901 | 0 |

At 1,000 connections the slowest 1% of requests took 3.7 seconds or more. A small hosting plan will handle less than this.

The gains come from loading related data in batches, database indexes, a 60-second cache for shared lists, calculating college distance in SQL, compressed responses and virtual threads.

### Protection

- Passwords are hashed with BCrypt, and changing one signs out every other session
- Each address has a limit on logins and on requests per minute
- Every upload is checked by content. Photos are saved again as new JPEG files, which removes hidden data such as GPS position
- Identity documents and leases are only sent to people allowed to see them
- Visitors can search and use the map. A home's full page, its reviews and the landlord's phone number need an account
- Users can only read and change their own bookings, payments, leases and messages

## Project in numbers

### API endpoints by module

```mermaid
%%{init: {"themeVariables": {"xyChart": {"plotColorPalette": "#0f766e"}}}}%%
xychart-beta horizontal
    title "113 API endpoints"
    x-axis [Property, Auth, Admin, Booking, Payment, Messaging, Notification, Favourite, Lease, Roommate, Saved search, Visit, Analytics, College, Recommendation, Review, Report]
    y-axis "Endpoints" 0 --> 20
    bar [20, 17, 14, 10, 8, 6, 6, 5, 4, 4, 4, 4, 4, 2, 2, 2, 1]
```

### Unit tests by area

```mermaid
%%{init: {"theme": "base", "themeVariables": {"pie1": "#5eead4", "pie2": "#fdba74", "pie3": "#93c5fd", "pie4": "#c4b5fd", "pie5": "#fda4af", "pie6": "#d1d5db", "pie7": "#bef264", "pie8": "#fde68a"}}}%%
pie showData
    title 85 unit tests
    "eSewa and Khalti" : 22
    "Visits" : 15
    "Payments" : 13
    "Bookings" : 13
    "Accounts" : 10
    "Saved searches" : 6
    "File storage" : 5
    "Application start" : 1
```

## Timeline

```mermaid
gantt
    title RentHub development
    dateFormat YYYY-MM-DD
    axisFormat %b %Y
    section Planning
    Initiation and planning          :2025-11-09, 2025-12-03
    Requirements and system design   :2025-11-30, 2025-12-30
    section Development
    Sprint 1, backend and accounts   :2026-01-01, 2026-01-26
    Sprint 2, listings               :2026-01-26, 2026-02-16
    Sprint 3, bookings and dashboards :2026-02-16, 2026-03-08
    Sprint 4, messaging and interface :2026-03-08, 2026-03-27
    section Testing
    Testing                          :2026-03-22, 2026-04-06
```

## Built with

Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, PostgreSQL, Flyway, Caffeine, Thumbnailator, OpenPDF, springdoc OpenAPI, JUnit 5 and Mockito.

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
| `FRONTEND_URL` | Used in links in emails and payment return addresses |
| `ALLOWED_ORIGINS` | Web addresses allowed to call the API |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Creates this admin at start-up if the email is not registered |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail address and app password. If empty, reset links are written to the log and alerts appear only in the app |
| `SEED_DEMO_DATA` | `true` loads demo users and listings |
| `DB_POOL_SIZE` | Database connections kept open. Default: 20 |
| `API_RATE_LIMIT`, `API_WRITE_LIMIT` | Requests one address may send per minute: all requests (600) and changes (120) |
| `SWAGGER_ENABLED` | `false` hides the API documentation page |
| `SPRING_PROFILES_ACTIVE` | `prod` on a public server, see [going live](#going-live) |
| `ESEWA_*` | eSewa merchant details. The defaults use the eSewa sandbox, which takes test money only |
| `KHALTI_SECRET_KEY`, `KHALTI_BASE_URL` | Khalti is offered when the key is set. The default address is the Khalti sandbox |
| `ALERT_INTERVAL`, `ALERT_WAIT` | How often saved searches are checked (`PT10M`), and how long a new home waits first (`PT5M`) |

## Going live

Set `SPRING_PROFILES_ACTIVE=prod` on the server. This hides the API documentation and keeps password reset links out of the log. The API then refuses to start if it finds:

- the example `JWT_SECRET`, or an empty database password
- a `FRONTEND_URL` that is not `https`
- `localhost` or `*` in `ALLOWED_ORIGINS`
- demo data switched on

It also logs a warning while eSewa or Khalti is in test mode or no mail account is set.

For real payments you need a merchant account with each provider:

| Provider | Set in `.env` |
|---|---|
| eSewa | `ESEWA_PRODUCT_CODE`, `ESEWA_SECRET_KEY` and the two live addresses from [.env.example](.env.example) |
| Khalti | `KHALTI_SECRET_KEY` from [admin.khalti.com](https://admin.khalti.com) and `KHALTI_BASE_URL=https://khalti.com/api/v2` |

Make one small real payment with each before you open the site to others.

The server must be behind a proxy that provides `https`, such as the one included with most hosting services. Keep `uploads/` and `private-uploads/` on a disk that survives restarts.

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
| `savedsearch` | Saved filters and new home alerts |
| `visit` | Seeing a home before renting it |
| `booking`, `lease`, `payment` | Tenancy from request to monthly rent |
| `messaging`, `notification` | Communication |
| `review`, `report`, `favorite` | Feedback and saved homes |
| `roommate`, `recommendation`, `analytics` | Matching, suggestions and statistics |
| `admin` | Moderation |
| `shared` | Configuration, errors, file storage, email |

Conventions used throughout:

- Controllers only read the request and return the answer. Rules belong in services
- Entities never leave the API. Every response is a DTO
- Errors are thrown as exceptions and turned into one answer format in `shared`
- A database change is a new migration. Existing migrations are never edited

Database migrations are in `src/main/resources/db/migration`.

## Uploaded files

Listing photos are saved in `uploads/`. Identity documents and leases go to `private-uploads/` and can only be opened through the API by people allowed to see them. Neither folder is committed.
