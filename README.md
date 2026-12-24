# favour-nwachukwu-assessments

## Overview

This repository holds my take-home assessment work. It contains one project:

| Folder | What it is |
| --- | --- |
| [backend-take-home](backend-take-home/) | An HTTP service that returns an author's history |

The service exposes `GET /api/authors/{authorName}/history`. It reads the
author's profile and articles from the jsonmock `article_users` and `articles`
APIs and returns a JSON array of strings: the author's `about` text first,
then one title per article across all pages. When an article has no title, its
`story_title` is used. When it has neither, the article is skipped.

| Status | Meaning |
| --- | --- |
| 200 | History found, or the author is unknown (`[]`) |
| 400 | Blank author name |
| 502 | The upstream API failed or returned an invalid response |
| 504 | The upstream API timed out |

It is built with Java 25, Spring Boot and Maven, in a hexagonal layout
(domain, application, inbound web adapter, outbound jsonmock adapter).

Further reading:
- [backend-take-home/docs/spec.md](backend-take-home/docs/spec.md): the given
  requirements, what I observed from the live API, and how I resolved each
  ambiguity.
- [backend-take-home/docs/architecture.md](backend-take-home/docs/architecture.md):
  component diagram, port signatures, request flow, error mapping and test
  strategy.

## Recording

Walkthrough recording: **RECORDING_LINK_PLACEHOLDER**

<!-- Replace RECORDING_LINK_PLACEHOLDER above with the Google Drive link,
     for example: [Watch the walkthrough](https://drive.google.com/file/d/FILE_ID/view)
     Set the Drive file's sharing to "Anyone with the link" so reviewers can open it. -->

## Local setup

### Prerequisites

- JDK 25 on your `PATH` (`java -version` should report 25).
- Git.
- Internet access for the first build, and for running the service against
  the real jsonmock API.

Maven does not need to be installed; the project includes the Maven wrapper.
The tests need no Docker and no other running process.

### Install

```sh
git clone https://github.com/marioJoker/favour-nwachukwu-assessments.git
cd favour-nwachukwu-assessments/backend-take-home
./mvnw -DskipTests package
```

The last command downloads the dependencies and compiles the project. On
Windows, use `mvnw.cmd` in place of `./mvnw`.

### Run

```sh
./mvnw spring-boot:run
```

The service starts on port 8080 and calls
`https://jsonmock.hackerrank.com/api`. In a second terminal:

```sh
# known author: the about text followed by article titles
curl -s 'http://localhost:8080/api/authors/epaga/history'

# unknown author: []
curl -s 'http://localhost:8080/api/authors/nosuchuser/history'

# blank name: 400 with a problem detail body
curl -s -i 'http://localhost:8080/api/authors/%20/history'
```

To use another port:

```sh
./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

The upstream base URL, the timeouts, the page cap and the overall deadline are
set under `jsonmock` in
[application.yaml](backend-take-home/src/main/resources/application.yaml).

### Test

```sh
./mvnw test
```

The tests never call the real API. WireMock starts inside the test process as
the upstream, on a free port, and stops when the tests finish. The suite covers
each layer on its own (domain, use case, jsonmock adapter, controller) and the
whole service end to end.

## Known limitations

These are trade-offs I made on purpose, and gaps I would close before running
this in production.

1. **More structure than one function strictly needs.** Hexagonal
   architecture is heavy for a single use case. I chose it because it keeps
   the history rules free of HTTP concerns and made test-first development
   cheap.
2. **Deterministic ordering and simplicity over throughput.** The profile
   call and every article page are fetched one after another, never in
   parallel. An author with many pages takes proportionally longer.
3. **Explicit failure over partial data.** If any upstream call fails or
   times out, the whole request fails with 502 or 504. The service never
   returns the pages it did manage to fetch.
4. **Minimal observability.** Upstream failures are logged with their cause,
   and that is all. There are no metrics, no tracing and no correlation id.
5. **No containerization and no CI/CD.** There is no Dockerfile and no
   pipeline. The build and the tests run locally through the Maven wrapper.
6. **No authentication or rate limiting.** My endpoint is open to any caller
   and applies no rate limit. The service sends no credentials to the upstream
   API and does not throttle its own calls to it.
7. **The whole response is held in memory.** My endpoint has no pagination
   and no streaming; the full history is built and returned in one array.
   That is fine at this scale, where the page cap (100 pages of 10 articles
   by default) bounds the size.
8. **No retries and no circuit breaker.** A single upstream failure fails the
   request immediately, and a failing upstream is called again on every new
   request.

## AI tools used

I used Claude Code (Anthropic's command-line coding assistant) throughout this
assessment. This section describes how.

**How I directed it.** The rules I gave it are in
[backend-take-home/CLAUDE.md](backend-take-home/CLAUDE.md): follow the spec and
the architecture document, ask when something is unclear, add no dependency
without my approval, and work in strict test-driven steps (a failing test
first, shown to me, then the minimum code to pass).

**What it did.**
- Reviewed my reading of the spec and listed ambiguities and edge cases I had
  not decided. It also queried the live jsonmock API, which corrected one of my
  notes about the response for an unknown user.
- Drafted `docs/architecture.md` from my spec notes.
- Wrote the tests and the production code, one layer at a time, in the order
  domain, use case, outbound adapter, controller, end to end.
- After each step, broke the code on purpose in several ways and reran the
  tests, to confirm that each test fails when the behaviour it guards is wrong.
- Reviewed the finished codebase against the spec and reported gaps, which led
  to more tests, configuration validation, logging of upstream failures and an
  overall deadline.

**What I did.**
- Wrote the spec notes and made the decisions on every ambiguity, including
  the endpoint shape, the status codes and the treatment of blank values.
- Chose the dependencies and approved each change to them.
- Reviewed each step before the next one started, and overruled the assistant
  where I disagreed, for example on keeping pagination inside the outbound
  adapter.
- Identified the known limitations listed above and decided which trade-offs
  to accept. The assistant checked each one against the code before it went
  into this README.
- Made every commit myself and ran the service against the real API.
