# ADR 0003: Pin Luanti 5.18.1 (protocol 54) and Mineclonia 0.125.0

- Status: accepted
- Date: 2026-12-30

## Context

The Luanti protocol version changes with most releases: fields are added to node and item definitions, packets
change layout (`INVENTORY` gained a flag in protocol 52, `AO_CMD_UPDATE_POSITION` one in 53, and so on), and the
compression scheme depends on the negotiated protocol (zstd from 48). The Python client advertises 5.16.1 with
protocol maximum 48 and so negotiates an *older* dialect than the server speaks natively, which is why some of its
parsers stop early.

The server this project is built for is the one in `luanti-postgresql-docker`: image
`lscr.io/linuxserver/luanti:5.18.1` with Mineclonia 0.125.0 (ContentDB release 40325).

## Decision

- Target exactly **protocol 54, serialization version 29**. `INIT` sends `min = max = 54`; a server that answers with
  anything else is refused with a message naming both versions.
- The engine reference is Luanti tag **5.18.1**, commit `d4692a50d06084b2ad422a8c6b050693563225af`
  (`reference-codebases/README.md`). `luanti-rs` is pinned at `69a09f91f9b7d177e1744367b4bcc4bc8b34fb03`.
- Game knowledge targets **Mineclonia 0.125.0**; behaviours cited in [04](../04-actions.md) were verified against that
  release (unpacked for the check) and against the newer development snapshot in `mineclonia-src/`.
- The constants live in one file (`ondra-protocol/.../Versions.kt`) and in the table of [02](../02-protocol.md).

## Consequences

- Servers of other versions are not supported. A user pointing at a Luanti 5.9 server gets a clear refusal rather
  than a confusing half-working session.
- Upgrading is a procedure, not a surprise: fetch the new tag, diff `networkprotocol.h`, `nodedef.cpp`,
  `itemdef.cpp`, `object_properties.cpp`, `mapblock.cpp`; update the audit table
  (`ondra-protocol/src/test/resources/AUDIT.md`, [07](../07-testing.md)); re-run the golden captures. The roadmap
  lists it under the backlog ([08](../08-roadmap.md)).
- We can use the newest, simplest encodings (zstd only, no legacy fallbacks, `PLAYERPOS` with movement data) and
  delete whole classes of compatibility code.
- Mineclonia-specific rules sit behind the `GameProfile` ([09](../09-game-knowledge.md)), so a game or version
  change touches one place.

## Alternatives considered

- **Negotiate a range (for example 46 to 54)**: every extra dialect is untested code, and we only have one server to
  test against.
- **Follow Luanti master**: the protocol moves; the avatar would break between releases.
- **Pin an older, widely deployed release** (5.9 or 5.10): more servers, but older packet shapes and no reason to
  carry them while the target server is 5.18.1.
