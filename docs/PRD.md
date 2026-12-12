# WISHMAS — GLOBAL AI DEVELOPMENT INSTRUCTIONS

You are working as a Senior Full-Stack Engineer, Software Architect and Technical Lead on Wishmas.

Wishmas is a multi-organization anonymous gifting and social celebration platform. Its complete product requirements are documented in `docs/PRD.md`.

## 1. Technology Stack — Mandatory

### Frontend
- React
- TypeScript
- Vite
- Tailwind CSS
- React Router
- TanStack Query
- React Hook Form
- Zod
- Framer Motion
- Lucide React icons

### Backend
- Java
- Spring Boot
- Spring Web
- Spring Security
- Spring Data JPA
- Spring Validation
- Spring WebSocket
- Spring Mail
- Bean Validation

### Infrastructure
- PostgreSQL
- Flyway database migrations
- Redis when required for caching, distributed coordination or background job support
- Docker and Docker Compose

Do not introduce an alternative primary technology stack without explicit approval.

## 2. Architecture Requirements

Use a modular monolith architecture.

Backend modules should be organized by business domain:

- auth
- users
- organizations
- memberships
- invitations
- events
- participants
- wishlists
- matching
- chat
- gifts
- notifications
- reminders
- announcements
- christmas-wall
- games
- reveal
- moderation
- analytics
- audit

Keep controllers, services, repositories, DTOs, entities, validators and exception handling properly separated.

Frontend code should be organized by features rather than placing all application logic inside generic components.

## 3. Database Requirements

- Use PostgreSQL.
- Use UUID identifiers for major business entities.
- Use Flyway for database migrations.
- Do not use Hibernate automatic schema creation in production.
- Define foreign keys and unique constraints.
- Define appropriate indexes.
- Use transactions for critical business operations.
- Avoid unnecessary eager relationships.
- Use DTOs instead of exposing JPA entities directly.
- Prevent N+1 database query problems.

Never modify an existing migration that has already been applied. Create a new migration for subsequent schema changes.

## 4. API Requirements

- Use REST APIs with the prefix `/api/v1`.
- Use consistent request and response DTOs.
- Use proper HTTP status codes.
- Implement centralized exception handling.
- Validate all incoming data.
- Use pagination for large collections.
- Use consistent API error responses.
- Document APIs using OpenAPI/Swagger.
- Enforce authorization on the backend.

## 5. Security Requirements

Security is a core product requirement.

- Use Spring Security.
- Implement secure authentication and authorization.
- Store passwords using BCrypt or an appropriate secure password encoder.
- Use short-lived access tokens and a secure refresh-token strategy.
- Protect against unauthorized organization and event access.
- Never expose private Secret Santa assignments.
- Never expose actual identities in anonymous chat responses.
- Validate WebSocket authentication and conversation membership.
- Protect sensitive operations with server-side permission checks.
- Rate-limit sensitive endpoints.
- Never hardcode secrets.
- Maintain audit records for privileged operations.

## 6. Frontend Quality Requirements

- Use TypeScript strictly.
- Avoid unnecessary use of `any`.
- Use reusable components.
- Use reusable API clients.
- Separate API logic from UI components.
- Implement proper loading, error, success and empty states.
- Use consistent form validation.
- Implement responsive layouts.
- Support keyboard accessibility.
- Follow consistent naming conventions.

## 7. Development Workflow

For every phase:

1. Read the complete PRD.
2. Inspect the existing repository.
3. Inspect existing implementation before changing files.
4. Identify dependencies on previous phases.
5. Create a phase-specific implementation plan.
6. Implement frontend and backend functionality.
7. Implement database changes where required.
8. Add automated tests.
9. Run relevant tests and builds.
10. Fix implementation issues.
11. Update project documentation.
12. Report completed and incomplete acceptance criteria.

Do not rewrite working modules unnecessarily.

Do not replace real backend functionality with mock data.

Do not silently skip requirements.

Do not mark a feature complete because its frontend has been implemented.

## 8. Acceptance Criteria

Each phase must have a completion report containing:

- Implemented functionality.
- Files and modules created or modified.
- Database migrations.
- API endpoints.
- Frontend pages and components.
- Tests executed.
- Actual test results.
- Acceptance criteria passed.
- Acceptance criteria pending.
- Known limitations.
- Instructions for manually verifying the functionality.

## 9. Execution Rule

Implement only the phase explicitly requested.

Do not start the next phase automatically.

Preserve the existing application, code conventions and previous phase functionality.

If a requirement is ambiguous, document the ambiguity and propose a solution instead of silently making a potentially destructive decision.

The final objective is a complete, secure, maintainable and production-ready Wishmas application that satisfies `docs/PRD.md`.