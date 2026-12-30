# ADR 0002: Clean-room protocol implementation

- Status: accepted
- Date: 2026-12-30

## Context

Three bodies of code describe the protocol:

| Source | Licence | Notes |
|--------|---------|-------|
| Luanti (`reference-codebases/luanti`, tag 5.18.1) | LGPL-2.1-or-later | The ground truth; our target version |
| `luanti-rs` (`kawogi/luanti-rs`) | MIT | A Rust client library; targets protocol 47, so it is a cross-check, not a source of truth |
| `luanti-autoplayer/mcp-server/luantibot` (Python) | none stated; upstream `elliott-wen/luanti-bot` has no LICENSE file, and the directory is a git submodule of it | Works against a real server, but has the errata of [02 §10](../02-protocol.md#10-corrections-to-the-python-client) |

Code without a licence is "all rights reserved" by default. Translating it to Kotlin would be a derivative work,
and it would also import its mistakes.

## Decision

1. The protocol is implemented **from Luanti's source** (and from observed traffic). Every fact in
   [02](../02-protocol.md) cites the engine file and function it came from.
2. `luanti-rs` (MIT) may be read and its structure admired; where its layout is used, it is cross-checked against the
   5.18.1 source first because of the version gap. Copying its code is allowed by its licence but not needed.
3. **Nothing is copied or translated from the Python code.** It remains useful as a *black box*: its tool names,
   arguments and result keys define the compatibility tier ([05](../05-mcp-surface.md)), and running it against a
   server shows what works in practice. Its source may be read to understand a problem, never to write the fix.
4. Game data (Mineclonia, GPL) is never copied either; see [ADR 0009](0009-game-knowledge-packs.md).
5. The reference clones live under `reference-codebases/`, are ignored by git, and are listed with commits in its
   README and `fetch.sh`, so the provenance of every claim is reproducible.

## Consequences

- Slower than a port, but the result is ours to license and free of inherited bugs.
- Each decoder carries a citation, and a test pinned to the cited bytes ([07](../07-testing.md)), which is also what
  catches drift when Luanti changes.
- Review rule: a pull request that touches `ondra-protocol` states its source references; a reviewer who finds
  Python-looking structure or comments asks for a rewrite.
- The project's own licence can be chosen later without a provenance problem; until then no licence file is claimed.

## Alternatives considered

- **Port the Python code**: fastest start, inherits the errata and the licence question.
- **Ask the Python author for a licence**: worth doing for goodwill; does not remove the errata, and our design
  differs structurally anyway.
- **Wrap `luanti-rs` through FFI**: a second native toolchain for a library that targets an older protocol.
