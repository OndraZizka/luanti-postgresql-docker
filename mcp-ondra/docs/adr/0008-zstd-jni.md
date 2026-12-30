# ADR 0008: Decompress zstd with zstd-jni

- Status: accepted
- Date: 2026-12-30

## Context

At protocol 54 the server compresses `NODEDEF`, `ITEMDEF`, media and every `BLOCKDATA` with **zstd**
([02](../02-protocol.md#3-definitions)); `NODEMETA_CHANGED` stays zlib. The JDK has zlib (`Inflater`) but no zstd.

Two properties of Luanti's frames matter:

- they are written with the streaming API, so the frame header carries **no content size**; a decoder that needs
  the size up front fails;
- `BLOCKDATA` places a byte *after* the frame (`u8 2`), so the decoder must report how many input bytes the frame
  consumed.

Candidates: `com.github.luben:zstd-jni` (JNI, bundles natives); pure-Java `io.airlift:aircompressor` (zstd is
decompress-only, maturity varies); the JDK's Foreign Function API binding the system `libzstd` (no dependency, but
the library must be installed; the Python client's approach through `ctypes`).

## Decision

Use **zstd-jni 1.5.7-29**, through `ZstdDecompressCtx.decompressDirectByteBufferStream`, which handles unknown-size
frames and exposes consumed and produced counts. It is wrapped by one object, `Compression`/`Zstd`, so nothing else
knows the library; zlib uses `java.util.zip.Inflater`. A hard output ceiling (32 MiB) guards against decompression
bombs.

The JNI loader warns on current JDKs unless native access is enabled; the launcher script and the Surefire
configuration pass `--enable-native-access=ALL-UNNAMED`.

## Consequences

- Works out of the box on the common platforms (Linux x86-64 and aarch64, macOS, Windows): the natives are inside
  the jar.
- A native dependency in a JVM project: the usual caveats (platform coverage, the JNI flag, a crash would take the
  process). The test suite includes unknown-size frames, a trailing byte after the frame, truncated frames and a
  bomb ([07](../07-testing.md)).
- The abstraction makes a replacement a one-file change: an FFM binding to the system `libzstd`, or a pure-Java
  decoder, if the JNI route ever becomes a problem on a target platform.

## Alternatives considered

- **System `libzstd` through FFM**: no jar weight, but an install-time requirement and our own binding code.
- **aircompressor (pure Java)**: attractive in principle; the streaming and frame-boundary behaviour we need would
  have to be proven first, whereas zstd-jni is the reference binding.
- **Ask the server to use zlib** (negotiate protocol below 48): possible, but gives up the supported dialect for
  no benefit ([ADR 0003](0003-pin-luanti-5-18-1.md)).
