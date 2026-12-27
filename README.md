# Online Train Reservation System

A Spring Boot web application where registered users can register, log in, look up trains, book tickets for 1 to 4 passengers, view their bookings, and cancel reservations by 10-digit PNR.

## Tech Stack

- **Java 21**
- **Spring Boot 4.1.0** (WebMVC, Data JPA, Security, Bean Validation, Thymeleaf, Flyway)
- **Database**: MySQL 8 (production/local) and H2 in-memory MySQL mode (tests)
- **Frontend**: Thymeleaf + Bootstrap 5
- **Build & Test**: Maven, JUnit 5, MockMvc, Apache Commons CSV

## Prerequisites

- JDK 21
- Maven 3.9+
- MySQL 8.0+ running locally on port `3306`

## Environment Variables

Database credentials are never stored in code and must be provided via environment variables when running the application:

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `DB_USERNAME` | Yes | — | MySQL username |
| `DB_PASSWORD` | Yes | — | MySQL password |
| `DB_URL` | No | `jdbc:mysql://localhost:3306/train_reservation?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata` | JDBC connection URL |

## Running Tests (H2)

Tests run automatically against an in-memory H2 database in MySQL mode (no MySQL server required):

```bash
mvn test
```

On Windows PowerShell (if your default `java` is not JDK 21):

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn test
```

## Running the Application (MySQL)

1. Start MySQL Server on `localhost:3306`.
2. Set `DB_USERNAME` and `DB_PASSWORD` and run the app:

**PowerShell:**
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your_mysql_password"
mvn spring-boot:run
```

**macOS / Linux:**
```bash
export DB_USERNAME=root
export DB_PASSWORD=your_mysql_password
mvn spring-boot:run
```

On startup:
- Flyway automatically creates the `train_reservation` schema (if missing) and applies `src/main/resources/db/migration/V1__init.sql`.
- `TrainDataLoader` idempotently loads `src/main/resources/trains.csv` and `src/main/resources/stops.csv`.

## Main URLs

- `GET, POST /register` — User registration (public)
- `GET, POST /login` — User login (public)
- `POST /logout` — End session
- `GET /` — Home dashboard
- `GET /api/trains/{trainNumber}` — Train lookup JSON (5-digit train number)
- `GET /reservations/new` — Book ticket form (1 to 4 passengers)
- `POST /reservations` — Create booking (one-time form token protected)
- `GET /reservations/{pnr}` — Booking confirmation / details (owner only)
- `GET /reservations` — My Bookings (newest first)
- `GET /cancel` — PNR search & details for cancellation
- `POST /cancel/{pnr}` — Confirm cancellation (owner only, `BOOKED` and before departure)
