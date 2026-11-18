# Saga Strategic CRM

A full-stack, enterprise-grade Customer Relationship Management (CRM) system featuring granular RBAC, accounts & contacts management, pipeline tracking, follow-ups, and interactive OpenAPI documentation.

## Project Structure

- [`backend/`](backend/): Spring Boot 4 REST API (Java 25 LTS, PostgreSQL, Spring Security, Swagger UI).
  - [Backend New Device Setup Guide](backend/SETUP.md)
  - [Backend Architecture & Features Documentation](backend/doc.md)
- [`frontend/`](frontend/): React 19 + TypeScript Single Page Application (Vite, Tailwind CSS, TanStack Query).
- [`docs/`](docs/): Additional project specifications and documentation.

## Quick Start for New Devices

### 1. Backend (Spring Boot + PostgreSQL)
Follow the step-by-step setup in **[`backend/SETUP.md`](backend/SETUP.md)**:

```bash
cd backend
cp .env.example .env
./mvnw spring-boot:run
```
- API Server: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

### 2. Frontend (React + Vite)
```bash
cd frontend
npm install
npm run dev
```
- Client App: `http://localhost:5173`

