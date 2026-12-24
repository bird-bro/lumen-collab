# Token Cost Audit Playbook

Method for auditing anything injected into the system prompt, using the 2026-12-17 skill-listing optimization as the worked example. Reusable for other always-loaded surfaces (agents, MCP tools, memory index, CLAUDE.md, hook output).

## Cost model

Two distinct costs, never conflate them:

1. **Resident (always-on)** — paid every session before any work happens. For skills this is the listing: each skill's name + one-line description.
2. **On-trigger** — body loaded only when invoked (SKILL.md + referenced files). Progressive disclosure by design; long bodies are acceptable unless the skill fires in every session.

Only the resident cost scales with what is installed. Optimizing on-trigger cost of a rarely-invoked skill buys almost nothing.

## Measure first, never optimize from memory

```bash
# locate every SKILL.md across user / project / plugin scopes
find ~/.claude/skills <project>/.claude/skills ~/.claude/plugins/cache -type f -name SKILL.md

# per-skill body size + frontmatter description
while read -r f; do wc -c "$f"; grep -m1 '^description:' "$f"; done
```

Token math: ASCII ≈ 4 chars/token; CJK ≈ 1–1.5 tok/char. Sum description bytes for the resident estimate; verify against the actual listing in a live system prompt when available.

Classify every entry before touching anything:
- **Built-in** (shipped with Claude Code, e.g. dataviz, code-review, claude-api): not trimmable — this is the floor.
- **User/project skills and plugins**: trimmable.

## Decision rules

- The description is the only always-on part → trim to one line, English-first (auto-loaded files are English-only per project convention), but keep the literal trigger phrases users actually type — they drive matching in Chinese sessions.
- Do not break trigger fidelity to save 10 tok. Only cut redundancy: bilingual duplication, mode lists, anything already covered by the body.
- Body loads on trigger → leave alone.
- Vendored duplicates: project copies shadow a disabled plugin and cost nothing extra (listing shows each name once). The alternative — deleting vendored copies and enabling the plugin — pulls the plugin's *other* skills into the listing and increases resident cost. Verify which state you are in before "cleaning up" duplication.
- Uninstall plugins whose skills duplicate rules already encoded in CLAUDE.md, unless they also serve sessions outside this repo (user-scope plugins apply everywhere).

## Case study: loopforge-cc (2026-12-17)

| Step | Detail |
|:--|:--|
| Baseline | ~35 skills ≈ 2.5K tok resident; ~1.7K of it built-in floor |
| Target | loopforge-cc description: 415B bilingual (Chinese + English saying the same thing) ≈ 250 tok |
| Change | One Edit: 415B → 226B — English core sentence + 4 Chinese trigger phrases; body untouched |
| Result | ~250 → ~65 tok; session total ≈ 2.3K. Live from the next listing refresh |

**Round 2 (same day) — same method extended to rules, agents, memory:**

| Step | Detail |
|:--|:--|
| Rules glob | `.claude/rules/naming.md` globbed every code path (backend + frontend + docker); narrowed to `lumen-sev/** + docker/**` — pure-frontend sessions stop paying ~1.3K tok |
| User agents | removed `code-reviewer` + `ui-sketcher` (duplicated the built-in /code-review and the frontend-design skill); `bug-analyzer` kept |
| Memory audit | memory *files* are recall-time, not resident — only the MEMORY.md index (~2K tok) is resident. Executed 2026-12-17: two US ruling files 45KB→14KB, patient-domain trimmed to remote seams, 3 same-topic pairs merged (index −3 lines); originals archived to `memory/archive/` |

Round 1 alone looked like ~8% savings; extending the same measurement to the other surfaces found another ~1.5K in frontend sessions. Audit first so you do not spend effort on the floor.

**Round 3 (same day) — playbook delegated to background agents on two more projects:**

| Project | Legacy skills | Rules | Memory | Resident result |
|:--|:--|:--|:--|:--|
| OPS (63-file memory, largest) | 5 `openspec-*` deleted; 1 live ref → `opsx:sync`; backups in `docs/upgrade/` — **root untracked by git, backup dirs are the only safety net** | naming.md kept (genuinely cross-stack) | 63→52 files, −27% (8 merges, 3 dead deleted, stale states fixed), index 14.2→12KB | ~1.5–2K tok/session |
| boinix-pro | 5 `openspec-*` deleted; 1 live ref → `/opsx:sync` | glob matched nothing since creation (silently dead rule) → fixed to `**` | 16→15 files, −1.6KB (already lean); 1 dangling index line removed | ~−120 tok/session |

Patterns worth reusing: every audited project carried the same 5 legacy `openspec-*` skills with exactly one live reference (the archive command's sync call); superpowers was disabled everywhere, so vendored copies are the sole source and must stay. Rule globs have two failure modes: too broad (lumenCollab — frontend sessions paying Java rules) and matching nothing (boinix-pro — rule silently dead). Check globs against real paths in both directions.

## Audit snapshot (2026-12-17, dev-US session)

| Item | Source | Resident | Verdict |
|:--|:--|--:|:--|
| loopforge-cc | `~/.claude/skills` → `~/my-skills` | ~65 tok | trimmed (was ~250) |
| 7 superpowers vendored skills | project `.claude/skills` | ~330 tok | keep; plugin disabled, byte-identical to v5.1.0 |
| opsx ×6 | openspec CLI runtime injection | ~110 tok | keep — workflow backbone |
| xlsx | user skill (trimmed official copy) | ~65 tok | keep |
| karpathy-guidelines | user plugin | ~60 tok | keep — applies outside this repo |
| claude-hud ×2 | user plugin | ~45 tok | keep — statusline HUD |
| naming.md rule | project `.claude/rules` (glob-scoped) | ~1.3K → backend/docker sessions only | trimmed round 2 |
| user agents ×3 | `~/.claude/agents` | ~150 tok | 2 removed round 2 (redundant), bug-analyzer kept |
| ~17 built-in skills | Claude Code | ~1.7K tok | floor, not trimmable |

## Extending to other surfaces

| Surface | Resident cost | Action |
|:--|:--|:--|
| Agents | agent-type descriptions in the Agent tool listing | same trim method |
| MCP servers | every tool schema of every enabled server | disable unused servers; biggest lever in most setups |
| Memory index (`MEMORY.md`) | one line per memory | keep lines to a pointer + hook, no content |
| Memory files | recall-time only, not resident | compress shipped-state details the code already records; archive originals first — the memory dir has no git safety net |
| Rules (`.claude/rules/*.md`) | whole file once a touched path matches its glob | scope globs per stack so unrelated sessions never load it |
| CLAUDE.md | entire file | nav-hub style, hard cap ~120 lines |
| Hook output (SessionStart etc.) | injected at every start | keep prints to one short line |
| Statusline / HUD | none (rendered outside model context) | free; prefer it over asking the model for state |
| Codex skills (`$CODEX_HOME/skills`) | name + description listing | same trim method; `.system/*` are built-ins, leave them |
| Codex plugins (`config.toml` `[plugins.*]`) | schemas of every enabled plugin enter context | disable unused bundled ones (browser/computer-use/office docs/…) — the biggest Codex lever; user decision, they may be load-bearing for that workflow |
