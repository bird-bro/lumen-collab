# Token Cost Audit — 2026-12-17

Scope: always-loaded surfaces for this repo. Estimates use ASCII ≈ 4 chars/token and CJK ≈ 1–1.35 tokens/char. Runtime tool-schema totals are estimates because they are injected by Codex Desktop.

## Current Codex Desktop session

| Surface | Status | Resident estimate | Verdict |
|:--|:--|--:|:--|
| `AGENTS.md` | 7,075 B | ~1.75K tok | keep; 98/120 lines, workflow-critical |
| Codex skill listing | 13 active skills | ~0.28K tok | keep; this host lists names/files only, not descriptions |
| Codex memories | `~/.codex/memories/MEMORY.md` is 31,222 B | 0 observed in this session | do not assume resident; if CLI sessions load it, audit separately |
| `codex-app-tools` MCP | ~32 tool schemas | ~6.3K tok | largest user-controlled lever; disabling removes desktop thread/worktree/PR automation |
| `unified-computer-use` MCP | browser/desktop REPL docs + schema | ~1.4K tok | disable for ordinary backend/API work; enable temporarily for browser/desktop tasks |
| Spreadsheet/presentation artifact tools | 3 schemas | ~0.3K tok | optional; disable if Office artifact work is rare |
| `node_repl` MCP | 3 schemas | ~0.3K tok | optional outside browser/computer-use work |
| Built-in shell/resource/search/agents/goals tools | platform floor | ~2.5–3K tok | not user-trimmable |

Working resident estimate: ~12–14K tokens before conversation content. The major avoidable block is app-integration tooling, not project instructions.

## Claude Code surfaces

| Surface | Source | Resident/on-match estimate | Verdict |
|:--|:--|--:|:--|
| `CLAUDE.md` | repo root | ~1.75K tok | keep; identical mirror of `AGENTS.md`, 98/120 lines |
| Project skills | 8 vendored `SKILL.md` descriptions | ~0.36K tok + names | keep; plugin disabled and project copies preserve needed triggers |
| Karpathy skill | user plugin description | ~0.06K tok | keep; applies outside repo |
| Agents | 3 project + 1 user | ~0.13K tok | keep |
| `naming.md` | backend/docker glob | ~1.33K tok on match | correctly excludes frontend; optional later dedupe against `lumen-sev/CLAUDE.md` |
| Memory index | project `MEMORY.md` | ~2.20K tok | largest remaining Claude-specific lever; trim hooks to short pointers if Claude loads it every session |
| Built-in skills / opsx runtime | platform | ~1.8K tok floor | not trimmable |
| Hooks | one short line each | minimal | keep |
| `openspec/commands` bodies | 103,194 B total | 0 resident; loaded on command | leave bodies alone |

Backend-session estimate with memory index: ~7.3–7.7K tokens. Frontend-session estimate: ~6.3–6.7K tokens. Without memory preload, subtract ~2.2K.

## Candidate actions, in value order

1. **Lean Codex profile**: disable `codex-app-tools` and `unified-computer-use` for ordinary coding sessions; save ~7.7K tokens. Enable temporarily when desktop integration, browser QA, or desktop control is required. This is the only five-figure-scale resident saving found.
2. **Memory index trim**: reduce project `MEMORY.md` from ~2.2K to ~1.0–1.2K by keeping file pointer + minimal hook and moving explanatory clauses to recall-time files. Only do this after confirming Claude treats the index as resident.
3. **Rules dedupe**: compare backend `naming.md` and `lumen-sev/CLAUDE.md` on the next backend-only pass; save roughly 0.4–0.8K without losing package/layout invariants.
4. **Optional Office profile**: disable documents/pdf/spreadsheets/presentations/template-creator when not producing artifacts; resident saving is small (~0.2–0.5K), so this is not urgent.
5. **Do not optimize skill bodies** such as TDD, brainstorming, or verification unless they are shown to fire in nearly every session; they are on-trigger cost.

No project behavior files were changed in this audit; this report is the only new artifact.

## Decision (2026-12-17)

- Rejected: disable `codex-app-tools`. Desktop integration impact is too high.
- Deferred: trim Claude memory index; the user will route Claude-specific memory work to Claude Code.
- No further high-value resident-cost action is recommended for the current setup.

## Conservative cleanup applied (2026-12-17)

- Disabled optional document/PDF/spreadsheet/presentation/template-creator plugins.
- Disabled standalone `node_repl` MCP server.
- Kept Codex Desktop integration, browser/computer-use, and visualize enabled.
- Config backup: `~/.codex/config.toml.bak-20261217-155732`.
- Expected resident saving: ~500–800 tokens from the next session.

## Office profile added (2026-12-17)

- Plugins remain installed, not deleted.
- Default Codex sessions keep them disabled.
- `~/.codex/office.config.toml` enables documents, PDF, spreadsheets, presentations, template-creator, and `node_repl`.
- Launch from a project with `codex -p office` (or `codex -p office exec ...`).
- Verified that the office profile exposes the five document/office skills in `codex debug prompt-input`.
