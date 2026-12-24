# Project Rules

spec: docs/spec.md. Design: docs/architecture.md. Follow both.
If they conflict or something is unclear, ask me. Do not guess.

## Stack
JDK 25, Spring Boot, Maven.
Tests: JUnit Jupiter (the version Spring Boot manages, currently 6), WireMock

## Architecture: hexagonal
- domain/                history rules.  No framework imports
- application/           GetAuthorHistoryUseCase and its service
- application/port/out/  AuthorProfilePort, ArticlesPort, UpstreamException, UpstreamTimeoutException.
- adapter/in/web         controller, error handling.
- adapter/out/jsonmock/  HTTP Client, DTOs, mapping, configuration properties.

Dependencies point inward. DTOs never leave the adapter.

## Workflow: Strict TDD
1. Write one failing test. Run it. Show me it fails.
2. Stop and wait for my review.
3. Write the minimum code to pass. Run all tests.
4. Refactor only when green
Order: domain, use case, outbound adapter, controller, end-to-end

## Rules
- Never call the real API in tests. Use WireMock.
- No new dependencies without asking me.
- Small Steps I review every diff and I do the commits only generate a one liner commit message following the angular convention.
- No secrets, no .env files, no build output in git
- Base URL, timeouts, page cap and overall deadline come from configuration (`jsonmock.*` in application.yaml).