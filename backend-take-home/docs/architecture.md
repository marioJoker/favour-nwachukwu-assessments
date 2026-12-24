# Architecture

Hexagonal. Dependencies point inward. Behaviour rules are in `docs/spec.md`;
this file says where each rule lives.

## Components

```mermaid
flowchart LR
    client([HTTP client])
    jsonmock([jsonmock API])

    subgraph in["adapter/in/web"]
        ctrl[AuthorHistoryController]
        advice[ApiExceptionHandler]
    end

    subgraph app["application"]
        uc{{GetAuthorHistoryUseCase}}
        svc[GetAuthorHistoryService]
        pp{{port/out: AuthorProfilePort}}
        ap{{port/out: ArticlesPort}}
    end

    subgraph dom["domain (no framework imports)"]
        hist[AuthorHistory]
        types[AuthorProfile, Article]
    end

    subgraph out["adapter/out/jsonmock"]
        pa[JsonmockAuthorProfileAdapter]
        aa[JsonmockArticlesAdapter]
        req[JsonmockRequests]
        cfg[JsonmockConfiguration + JsonmockProperties]
        dto[ArticleUsersResponse, ArticlesResponse]
    end

    client --> ctrl --> uc
    svc -. implements .-> uc
    svc --> hist
    svc --> pp
    svc --> ap
    pa -. implements .-> pp
    aa -. implements .-> ap
    pa --> req
    aa --> req
    req --> dto
    cfg -. builds RestClient for .-> req
    req --> jsonmock
```

Inside `adapter/out/jsonmock`:
- `JsonmockProperties` binds `jsonmock.*` (`base-url`, `connect-timeout`,
  `read-timeout`, `max-pages`, `overall-timeout`). Its constructor rejects a
  blank URL, a missing or non-positive duration, and `max-pages` below 1, so a
  bad value stops the application at startup.
- `JsonmockConfiguration` builds the one `RestClient` from those properties.
- `JsonmockRequests` performs the GET, checks the envelope (non-empty body, no
  `error` field, `data` present) and translates every client failure.
- The two response records are package-private and implement
  `JsonmockEnvelope`.

## Signatures

```java
// application (inbound)
interface GetAuthorHistoryUseCase { List<String> getAuthorHistory(String author); }

// application/port/out
interface AuthorProfilePort { Optional<AuthorProfile> findByUsername(String username); }
interface ArticlesPort      { List<Article> findByAuthor(String author); }
class UpstreamException        extends RuntimeException {}  // (message) or (message, cause)
class UpstreamTimeoutException extends UpstreamException {}

// domain
record AuthorProfile(String about) {}               // about may be null
record Article(String title, String storyTitle) {}  // either may be null
final class AuthorHistory {
    static List<String> of(Optional<AuthorProfile> profile, List<Article> articles);
}
class BlankAuthorException extends RuntimeException {}
```

Responsibilities:
- **Domain** owns the content rules: `about` first, blank means null, empty
  or whitespace-only, `title` then `story_title` fallback, skip when both are
  blank, keep duplicates, store verbatim.
- **Service** trims the name, throws `BlankAuthorException` if blank, calls
  both ports, and returns `AuthorHistory.of(...)`.
- **`ArticlesPort.findByAuthor` returns all pages, in order.** Paging
  (`page`, `total_pages`, the page cap) is an upstream transport detail, so
  it stays in the adapter next to `JsonmockProperties`.
- **Adapters** own URL encoding, DTO parsing, skipping null records, taking
  the first user record, and translating every failure into one of the two
  port exceptions, always with a message and, where one exists, the cause.
  DTOs never cross the port.
- **Overall deadline.** The articles adapter notes the time before page 1.
  Before requesting each later page it stops with `UpstreamTimeoutException`
  if more than `overall-timeout` has elapsed. It reads time from an
  `InstantSource`, which tests replace with a fake.
- **Wiring.** `@Service` on the service, `@Component` on the adapters,
  `@RestController` and `@RestControllerAdvice` in the web adapter. The domain
  has no framework imports.

## Request flow: author with 3 pages of articles

```mermaid
sequenceDiagram
    participant C as Client
    participant W as Controller
    participant S as Service
    participant P as ProfileAdapter
    participant A as ArticlesAdapter
    participant J as jsonmock
    C->>W: GET /api/authors/{authorName}/history
    W->>S: getAuthorHistory(authorName)
    Note over S: trim, reject blank
    S->>P: findByUsername(name)
    P->>J: GET /article_users?username=name&page=1
    J-->>P: 200, data[0].about
    P-->>S: Optional(AuthorProfile)
    S->>A: findByAuthor(name)
    A->>J: GET /articles?author=name&page=1
    J-->>A: 200, total_pages=3, 10 records
    A->>J: GET /articles?author=name&page=2
    J-->>A: 200, 10 records
    A->>J: GET /articles?author=name&page=3
    J-->>A: 200, remaining records
    A-->>S: List(Article), pages 1 to 3 in order
    Note over S: AuthorHistory.of(profile, articles)
    S-->>W: List(String)
    W-->>C: 200, JSON array: about, then titles
```

Four upstream calls, all sequential. `total_pages` is read from page 1 only.
A failure on any call aborts the request; no partial result is returned.
There are no retries.

## Error mapping

| Condition | Raised by | Exception | Response |
| --- | --- | --- | --- |
| Blank or whitespace-only author | Service | `BlankAuthorException` | 400 |
| Empty path segment (`/api/authors//history`) | Spring MVC | none | 404 |
| Upstream non-2xx status | Adapter | `UpstreamException` | 502 |
| Malformed JSON, missing `data`, body with `error` | Adapter | `UpstreamException` | 502 |
| Missing or negative `total_pages` | Adapter | `UpstreamException` | 502 |
| Non-string `title` or `story_title` | Adapter | `UpstreamException` | 502 |
| `total_pages` above the page cap | Adapter | `UpstreamException` | 502 |
| Connection failure (refused, reset) | Adapter | `UpstreamException` | 502 |
| Empty response body | Adapter | `UpstreamException` | 502 |
| Connect or read timeout | Adapter | `UpstreamTimeoutException` | 504 |
| Overall deadline passed between pages | Adapter | `UpstreamTimeoutException` | 504 |
| Unknown user, no articles | none | none | 200 with `[]` |

`ApiExceptionHandler` maps the three exceptions to `ProblemDetail`. The body
is fixed text and never includes the upstream URL or the upstream response
body. Both upstream failures are logged at WARN with the exception and its
cause, so the detail stays in the server log. Exception messages hold the URI
template, never the author name.

## Test strategy

Order follows CLAUDE.md. Every test is observed failing before it is trusted:
either red before the code existed, or red under a deliberate mutation of the
line it targets. No test calls the real API. WireMock runs in-process through
its JUnit extension on a dynamic port.

| Layer | Tooling | What it proves |
| --- | --- | --- |
| Domain | JUnit, no Spring | Each content rule: `about` present, null, empty, whitespace; `title` fallback to `story_title`; both blank skipped; duplicates kept; values verbatim; ordering. |
| Use case | JUnit, hand-written fake ports | Trims the name and keeps its case; rejects blank before any port call; articles port is called when the profile is empty; port exceptions propagate unchanged. |
| Outbound adapter | JUnit, WireMock, real `RestClient` | Request shape (`page=1` explicit, encoded name); 0, 1, 2 and 3 pages; page order; first user record wins; null record skipped; each 502 row above; no retry; 504 via a WireMock delay longer than the read timeout; page cap and its boundary; overall deadline with a fake clock. |
| Configuration | JUnit, no Spring | `JsonmockProperties` rejects each invalid value. |
| Controller | `@WebMvcTest`, use case mocked with Mockito | Route and JSON array body; 400, 502, 504 as `ProblemDetail`; 404 for the empty segment; no upstream detail in the body; upstream failures logged. |
| End-to-end | `@SpringBootTest` on a random port, WireMock as upstream via `jsonmock.base-url` | Two-page author covering every title case; unknown author; blank name; name with a space and `&`; upstream 500; upstream slower than the configured read timeout; properties bound from `application.yaml`. |

Not covered: the connect timeout has no deterministic test, because a
connection that hangs cannot be produced reliably on a local machine.
