# spec 

Create an HTTP GET method to fetch information from the `articles` and `article_users` APIs. The data may span multiple pages, accessed by appending `&page=num`, where num is the page number.

Given a string of author, getAuthorHistory must perform the following tasks:

1. Initialize the history array to store a list of string elements.
2. Query https://jsonmock.hackerrank.com/api/article_users?username=<authorName>(replace <authorName>) to retrieve author information in the  data field.
3. Store the value of the about field from the query response.  If the about field is empty or null, do not store a value for this item.
4. Query https://jsonmock.hackerrank.com/api/articles?author=<authorName>(replace <authorName>), to retrieve the list of author's articles in the data field.
5. Add the title from each record returned in the data field to the history array.
     - If the title field is null or empty then use the story_title to add in the history array.
    - If the title and story_title fields are null or empty then ignore the record to add in the history array.
6. Based on the `total_pages` count, fetch all the data (pagination), and repeat steps 4 and 5.
7. Return the history array.

# My notes (not part of the given spec)
- `article_users` returns `data` as an array: one record for a known user.
- An unknown user returns HTTP 200 with an empty `data` array:
    ```
    {"page":1,"per_page":10,"total":0,"total_pages":0,"data":[]}
    ```
- `articles` returns the same empty shape (`total_pages` is 0) for an author with no articles.
- A wrong endpoint path returns HTTP 400 with `{"error": "Unknown resource"}`. This is an upstream error, not an unknown user.
- `page=0` or a non-numeric page returns HTTP 400 with `{"error": "Invalid page number"}`. A page past the end returns 200 with empty `data`.
- Username and author matching is case-insensitive upstream.
- `about` can contain HTML, can be empty or null
- Article records include `title` and `story_title`; either can be null.
- `per_page` is 10.

My Interpretation of the ambiguities
- "HTTP GET method": I expose GET /api/authors/{authorName}/history, returning a JSON array of strings.
- The use case method is named `getAuthorHistory(String author)` and returns `List<String>`. The endpoint is a thin wrapper around it.
- `about` is the first element in the `history`.
- Never partial results: any failure fails the whole request.

Input
- The author name is trimmed, then passed upstream with its case unchanged.
- Blank or whitespace-only author name returns 400.
- `/api/authors//history` (empty path segment) returns the framework's 404. Accepted, not handled.
- The name is sent upstream as a query parameter encoded by the HTTP client's URI builder. No string concatenation into the URL.

Content
- Whitespace-only counts as empty for `about`, `title` and `story_title`.
- Values are stored verbatim: no trimming, no HTML stripping or unescaping.
- Duplicate titles are kept.
- If `article_users` returns more than one record, only the first is used.
- A null record in `data` is skipped. A non-string `title` or `story_title` is an upstream error.
- The articles query always runs, even when the user lookup is empty. No user record means no `about`.
- The result is `[]` when there is no `about` and no usable title. This covers an unknown author, and the status is 200.

Pagination
- Every request sends `page` explicitly, starting at `page=1`.
- `total_pages` is read from page 1 only. Pages 2 to N are then fetched sequentially, in order, to keep the result deterministic.
- `total_pages` of 0 means no further calls.
- A missing or negative `total_pages` is an upstream error.
- A configurable page cap (default 100) applies. Exceeding it returns 502.

Failure handling
- Upstream error returns 502. This means any non-2xx status, malformed JSON, a missing `data` field, or a body with an `error` field.
- Upstream timeout returns 504.
- An overall deadline (default 30s) covers the paged articles fetch. If it has passed before a later page is requested, the response is 504.
- Upstream failures are logged on the server with their cause. The response body never contains upstream detail.
- No retries.
- Error responses (400, 502, 504) use Spring's `ProblemDetail`.

Design decisions
- HTTP client: `RestClient`.
- Dependencies: `spring-boot-starter-webmvc`, `spring-boot-starter-restclient`; test scope `spring-boot-starter-webmvc-test` and `wiremock-standalone`. No Lombok, no Testcontainers.
- Base URL, connect timeout, read timeout, page cap and overall deadline come from a `@ConfigurationProperties` record in `adapter/out/jsonmock/`. Invalid values stop the application at startup.