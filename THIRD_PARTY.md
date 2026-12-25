# Bundled source and provenance

The Windows companion includes selected upstream source files at these revisions. The GitHub source links point to the exact versions used. Each component retains its own license. No upstream model weights, remote services, user records or branding assets are included.

## Freefall

[walidboulanouar/freefall at 3e3ff81](https://github.com/walidboulanouar/freefall/tree/3e3ff81aa4eb66c88b6e5cfe7e66a194e7bd8209/src/freefall) · [MIT license](companion/vendor/freefall/LICENSE) · Copyright 2026 Freefall contributors

* Source folder `src/freefall/` maps to `companion/vendor/freefall/`.
* `instant.py`, `act/keys.py`, `platforms.py`, `open_links.py`, `tlds.py` and `capture/gate.py` are unchanged. The source of the embedded domain list is recorded in tlds.py.
* AURA extracted only two length limits and the quoting helper from `commands.py` on 2026-12-25.
* The local path calls instant.match and instant.plan. Live vision uses ChangeGate, downscale and encode_jpeg.

## MiniSkydive

[MiG-NJU/MiniSkydive at dcd095a](https://github.com/MiG-NJU/MiniSkydive/tree/dcd095abbcc23d3f35b64e15087e6e940232bda9/src/skydive_agent) · [Apache License 2.0](companion/vendor/miniskydive/LICENSE) · MiniSkydive contributors

* Source folder `src/skydive_agent/` maps to `companion/vendor/miniskydive/`.
* `actions/parser.py` and `types.py` are unchanged. The input-only subset of `actions/windows_executor.py` is marked with modifications. AURA removed unused features including elevation, text injection, shell-related app dispatch, drawing and capture on 2026-12-25. Unsupported keys and incomplete input sends fail.
* AURA accepts a restricted set of commands, parses each with MiniSkydive and requires separate desktop approval for each input. Generated text cannot directly invoke the executor.

## NovaPersonalAgent / NearSide

[deepnovacore/NovaPersonalAgent at 1b2e795](https://github.com/deepnovacore/NovaPersonalAgent/tree/1b2e795e505bd426d8fbc76b3bc13d5f01ceccd7/runtime/src) · [GPL version 3 or later](tools/nova-memory/LICENSE) · Copyright 2026 DeepNovaCore and contributors. [Upstream license notes](https://github.com/deepnovacore/NovaPersonalAgent/blob/1b2e795e505bd426d8fbc76b3bc13d5f01ceccd7/LICENSES/README.md)

The independent note filter in `tools/nova-memory/` is distributed in source form under GPL-3.0-or-later. It reads JSON from stdin and writes indices of matching documents to stdout. Node.js 24 runs these source files directly. It has no npm dependencies, network endpoint or database credentials.

* `sensitivity.mts` is the unchanged source of `runtime/src/memory/sensitivity.ts` with a module extension.
* `ranking.mts` contains the tokenizer and BM25 functions extracted on 2026-12-25 from `runtime/src/memory-substrate/retrieval.ts`. The original SQL and embedding subsystems are excluded.
* `filter.mts` supplies the CLI and combines the two modules. To run independently from the repo root in PowerShell, pipe `'{"documents":["lab test","meeting"],"query":"lab"}' | node tools/nova-memory/filter.mts`. Expected output is `[0]`.

The command-line filter performs pattern checks, which can miss sensitive information. Never save credentials. SQLite storage and the Android phone-only notebook are separate AURA features.
