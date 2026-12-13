# ApprovalFlow

**From request to resolution.**

A role-based request and approval management system built with **Java 21, Spring Boot, and PostgreSQL**.

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Database-4169E1?style=flat-square&logo=postgresql&logoColor=white)

---

## About

Organisations often manage internal requests such as leave applications, equipment purchases, travel expenses, and vendor onboarding through scattered emails and spreadsheets. This makes approval tracking, communication, and accountability difficult.

**ApprovalFlow** brings these processes into one centralised platform.

Employees can submit requests and track their progress, while authorised reviewers handle requests through structured, multi-stage approval workflows. Each decision is recorded, providing visibility and accountability throughout the process.

## How It Works

1. **Submit Request:** Employees create requests by selecting a request category and providing the required details.
2. **Review:** The request is assigned to the appropriate reviewer based on the configured workflow.
3. **Take Action:** Reviewers can approve, reject, or request changes.
4. **Next Approval Stage:** Approved requests move to the next designated reviewer, if required.
5. **Track Progress:** Employees can monitor request status and review the decision history.

## Architecture

ApprovalFlow follows a layered architecture using Spring Boot and PostgreSQL.

```mermaid
flowchart TD
    A[Web Frontend] --> B[REST API Layer]
    B --> C[Service Layer]
    C --> D[Repository Layer]
    D --> E[(PostgreSQL Database)]

    F[Authentication and Authorization] --> B
    G[Workflow and Approval Management] --> C
    H[Request and User Management] --> C
```

## Key Features

- **Role-Based Access:** Separate permissions for Employees, Managers, Finance, and Administrators.
- **Centralised Request Management:** Manage different types of organisational requests in one place.
- **Configurable Approval Workflows:** Support different approval stages depending on request categories.
- **Approval Decisions:** Approve, reject, or request changes to submitted requests.
- **Request Tracking:** Monitor request progress across approval stages.
- **Notifications:** Keep users informed about request updates and pending actions.
- **Approval History:** Maintain a record of decisions and workflow activities.
- **Administrative Management:** Manage users, roles, and approval workflows.

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2.0 |
| Backend | Spring Web MVC, Spring Data JPA |
| Database | PostgreSQL |
| Validation | Jakarta Bean Validation |
| Build Tool | Maven |
| Testing | JUnit 5, Mockito |

## Getting Started

### Prerequisites

- Java 21
- PostgreSQL
- Git

### 1. Clone the repository

```bash
git clone https://github.com/aishpawar06/ApprovalFlow.git
cd ApprovalFlow
```

### 2. Create the database

Execute the following SQL in PostgreSQL:

```sql
CREATE DATABASE approvalflow_db;
```

### 3. Configure database credentials

The application reads the database password from the `DB_PASSWORD` environment variable.

**Windows PowerShell:**

```powershell
$env:DB_PASSWORD="<your-postgres-password>"
```

**Windows Command Prompt:**

```cmd
set DB_PASSWORD=<your-postgres-password>
```

**macOS / Linux:**

```bash
export DB_PASSWORD="<your-postgres-password>"
```

### 4. Run the application

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**

```bash
./mvnw spring-boot:run
```

The Spring Boot application starts at `http://localhost:8080`.

## Testing

Run the user service unit tests:

**Windows:**

```powershell
.\mvnw.cmd test "-Dtest=UserServiceTest"
```

**macOS / Linux:**

```bash
./mvnw test -Dtest=UserServiceTest
```

The current test suite covers user retrieval by ID and email, including not-found scenarios. Tests use JUnit 5 and Mockito, without requiring a database.