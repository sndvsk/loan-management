# Loan Management

A Spring Boot (Java 25) service that stores loans and generates repayment schedules —
**annuity**, **equal-principal**, **bullet** — over a REST API, with **Swagger UI** as the
interactive surface. Built as an internal tool for analysts to simulate loan scenarios, so the
repayment math is the core.

Design rationale: [DESIGN.md](DESIGN.md). (Fuller README/DESIGN write-ups exist locally but are
git-ignored to keep the repo lean — happy to share on request.)

## Run

**Docker — everything, including PostgreSQL** (Swagger UI → http://localhost:8080/swagger-ui.html):

```bash
docker compose up --build
```

**Just the database** — start it, then stop it (keeps data; `docker compose down -v` also wipes the volume):

```bash
docker compose up -d db
```
```bash
docker compose stop db
```
**Local JDK 25** — needs the database running first, then run the app (or build a jar and run it):

```bash
docker compose up -d db
./mvnw spring-boot:run
```

**Stop everything** — removes the app + db containers (add `-v` to also delete the DB volume):

```bash
docker compose down
```

## Tests

`./mvnw test` runs the integration tests against PostgreSQL via **Testcontainers**, so it needs a
running Docker daemon. To run the tests fully inside Docker too — a JDK container with the host's
Docker socket mounted, so Testcontainers can start Postgres as a sibling and reach it via
`host.docker.internal`:

```bash
docker run --rm \
  -v "$PWD":/workspace -w /workspace \
  -v "$HOME/.m2":/root/.m2 \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  eclipse-temurin:25-jdk ./mvnw test
```

(`host.docker.internal` works on Docker Desktop for macOS/Windows; on Linux add
`--add-host=host.docker.internal:host-gateway`.)

## API

| Method         | Path                       | Notes                                          |
|----------------|----------------------------|------------------------------------------------|
| POST           | `/api/loans`               | create                                         |
| GET            | `/api/loans`               | list (paged: `?page=&size=`)                   |
| GET/PUT/DELETE | `/api/loans/{id}`          | fetch / update / delete                        |
| GET            | `/api/loans/{id}/schedule` | schedule; `?format=json` (default) `csv` `pdf` |
| POST           | `/api/loans/simulate`      | schedule for an unsaved loan                   |

Term is given in months or years (`termUnit`); `startDate` is optional (defaults to today).
Enums: `loanType` (CONSUMER/CAR/MORTGAGE/STUDENT/OTHER), `scheduleType`
(ANNUITY/EQUAL_PRINCIPAL/BULLET).

### Try the flow (Swagger UI)

Open http://localhost:8080/swagger-ui.html and:

1. **POST `/api/loans`** → *Try it out* → *Execute*. The request body is a pre-filled valid example
   (enums are dropdowns), so it works as-is; the response returns the new loan's `id`.
2. **GET `/api/loans/{id}`** (or **GET `/api/loans`**) → read the loan back.
3. **GET `/api/loans/{id}/schedule`** → the repayment plan; set `format` to `csv` or `pdf` to download.
4. **POST `/api/loans/simulate`** → same schedule computation, without saving.

## Where things are

- **Repayment math** (Strategy pattern): `src/main/java/loan/schedule/impl/` —
  `AnnuityScheduleGenerator.java:23`, `EqualPrincipalScheduleGenerator.java:23`,
  `BulletScheduleGenerator.java:23` (all `generate()`), behind
  `schedule/RepaymentScheduleGenerator.java` + `schedule/ScheduleGeneratorFactory.java:22`.
- **Money / rounding:** `schedule/Rates.java:16` (`monthly`); last-period residue correction inside
  each `generate()`.
- **Web / export:** `web/LoanController.java`; JSON/CSV/PDF in `web/ScheduleExporter.java:15`.
- **Validation & limits:** `web/dto/LoanRequest.java:15` (bean validation) +
  `service/LoanValidator.java:47` with `application.yml` (`loan.limits.*`).
- **Errors:** `web/ApiExceptionHandler.java`. **Tests:** `src/test/java/loan/`.
