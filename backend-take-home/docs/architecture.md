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
        cfg[JsonmockProperties + RestClient]
        dto[DTOs + mapper]
    end

    client --> ctrl --> uc
    svc -. implements .-> uc
    svc --> hist
    svc --> pp
    svc --> ap
    pa -. implements .-> pp
    aa -. implements .-> ap
    pa --> cfg --> jsonmock
    aa --> cfg
    pa --> dto
    aa --> dto
```

## Signatures

```java
// application (inbound)
interface GetAuthorHistoryUseCase { List<String> getAuthorHistory(String author); }

// application/port/out
interface AuthorProfilePort { Optional<AuthorProfile> findByUsername(String username); }
interface ArticlesPort      { List<Article> findByAuthor(String author); }
class UpstreamException        extends RuntimeException {}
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
  port exceptions. DTOs never cross the port.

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
| Connect or read timeout | Adapter | `UpstreamTimeoutException` | 504 |
| Unknown user, no articles | none | none | 200 with `[]` |

`ApiExceptionHandler` maps the three exceptions to `ProblemDetail`. The body
never includes the upstream URL or the upstream response body.

## Test strategy

Order follows CLAUDE.md. Every test is observed failing before it is trusted.
No test calls the real API.

| Layer | Tooling | What it proves |
| --- | --- | --- |
| Domain | JUnit 5, no Spring | Each content rule: `about` present, null, empty, whitespace; `title` fallback to `story_title`; both blank skipped; duplicates kept; values verbatim; ordering. |
| Use case | JUnit 5, hand-written fake ports | Trims the name; rejects blank before any port call; articles port is called when the profile is empty; port exceptions propagate unchanged. |
| Outbound adapter | JUnit 5, WireMock, real `RestClient` | Request shape (`page=1` explicit, encoded name); 0, 1 and 3 pages; page order; first user record wins; null record skipped; each 502 row above; 504 via a WireMock fixed delay longer than the read timeout; page cap. |
| Controller | `@WebMvcTest`, use case mocked | Route and JSON array body; 400, 502, 504 as `ProblemDetail`; 404 for the empty segment. |
| End-to-end | `@SpringBootTest` on a random port, WireMock as upstream via the base URL property | One 3-page happy path, one unknown author, one upstream failure, wired through real configuration. |
