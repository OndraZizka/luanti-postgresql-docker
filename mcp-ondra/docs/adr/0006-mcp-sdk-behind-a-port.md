# ADR 0006: Official Kotlin MCP SDK, behind a port, with a clean stdout

- Status: accepted
- Date: 2026-12-30

## Context

The Python server speaks MCP by hand: newline-delimited JSON-RPC, only `tools`, results as JSON text. That is
enough for the autoplayer today, but MCP has since gained structured tool output and annotations, progress
notifications, resources with subscriptions, logging and an experimental tasks feature, all of which this project
wants ([05](../05-mcp-surface.md)). Hand-rolling them means tracking the specification.

The official Kotlin SDK is pre-1.0. Its stdio server writes JSON-RPC to **stdout**, and the logging library it brings
(`kotlin-logging`) prints a banner to stdout at class-load time, which corrupts the stream.

## Decision

- Use `io.modelcontextprotocol:kotlin-sdk-server-jvm` **0.17.1** (Ktor 3.6.1), pinned in the parent POM.
- Confine it to `ondra-mcp`, behind `AvatarMcpServer`. Nothing else imports the SDK; tools are described by our own
  small model and mapped to SDK types in one place.
- `main` obtains the real stdout for the transport **first**, then calls `System.setOut(System.err)`, so any later
  stray `println` or library banner goes to stderr; logging is configured to stderr only
  ([01](../01-architecture.md#configuration-and-logging)).
- Tool definitions carry `outputSchema`, `ToolAnnotations` and structured content; the text rendering of the same
  object is also returned for clients that ignore structured content.
- A contract test pins tool names, required arguments and result keys of the compatibility tier
  ([07](../07-testing.md)).

## Consequences

- SDK churn costs a change in one module, and a second front-end (HTTP, the stream) does not inherit it.
- We get the SDK's protocol-version negotiation, progress, resource and logging notifications for free, and
  streamable HTTP when it is wanted (M8).
- The M0 smoke test (`initialize`, `tools/list`, `tools/call`, error paths, stdin close) was run by hand against the
  packaged launcher and showed that stdout holds only valid JSON; it becomes an automated test of the launcher in
  M1 ([08](../08-roadmap.md)).
- **A finding from that test:** the SDK reports a closed transport through `session.onClose`, which can only be
  registered after the session exists. When stdin ends at once (no input, or a client that sends its requests and
  closes), the callback is sometimes lost and a naive `await` hangs the process forever. `serveStdio` therefore
  watches the input stream for its end itself, gives requests already read 1.5 s to finish, and closes the session
  (`StdioRunnerTest`; 15 launcher runs afterwards all exited 0, the unlucky ones after the 1.5 s grace). The same
  caution applies to any other SDK transport we add.
- Jackson is not needed; the SDK uses `kotlinx.serialization`, as the rest of the project does.

## Alternatives considered

- **Hand-rolled JSON-RPC** (as in Python): zero dependencies and trivial for tools only; falls behind the
  specification, and every new feature is ours to implement.
- **Java MCP SDK or Spring AI MCP**: more machinery (Spring) or a second idiom (Java reactive types) for no gain here.
- **Run Python's MCP layer on top of a Kotlin core over a socket**: two runtimes for one process.
