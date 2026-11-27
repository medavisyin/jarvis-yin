# Memory: Mobile News App

**Generated**: 2026-11-12
**Last updated**: 2026-11-12
**Project**: c:\jarvis
**Focus**: New Android app under mobile/ that merges Daily Fetch and World Monitor without RAG, maps, translation, or audio

---

## Goal & Scope (required)

Build a phone-only news reader. It pulls RSS itself, stores one JSON file per day, and shows original-language headlines. The deliverable of this session is a plan plus a feasibility answer, not the app yet.

The app replaces the phone-side use of Jarvis News → Daily Fetch and World Monitor. The PC pipeline stays as it is. This app does not call it.

---

## Key Decisions (required)

1. **Phone fetches by itself**: The PC does not need to be on. Rejected: phone only views PC results; phone triggers the PC pipeline.
2. **Original text only**: Titles and summaries stay in the feed language. Rejected: on-device or API Chinese translation; spoken briefings.
3. **RSS only, three catalogs**: World, finance, and AI. Sources that are HTML scrapes or private APIs are out of v1. AI is five public feeds (TechCrunch, The Verge, MIT Technology Review, arXiv cs.AI, VentureBeat), not the eleven HTML scrapers.
4. **New Android project**: `mobile/news-android`, package `com.jarvis.news`, Kotlin + Compose, same SDK line as `mobile/ir-android`. Rejected: Flutter/React Native; PWA.
5. **One JSON file per day**: App-private `news/YYYY-MM-DD.json`. Rejected: Room; WebView; a fixed morning alarm.
6. **Keep 31 days**: On open and after a fetch, delete a date file whose date is before today minus 31 days. The screen windows stay 1 / 2 / 5 / 7 existing date files.
7. **Open-app fetch**: If today's file is missing, fetch. A refresh control always fetches again and overwrites today. Not a guaranteed 08:00 alarm.
8. **One screen**: Variant chips (World, Tech, Finance, Commodity, Constructive, Energy), day window, topic chips, list, system browser for the link. Failed feeds are one status line.
9. **Dedupe**: Same URL or same normalized title becomes one row. Sources are joined.
10. **Icon and name**: Adaptive icon, ink blue `#1B3A4B`, white newspaper mark drawn in the project. Launcher name `简报`. Not the World Monitor globe, not a third-party logo.
11. **No proxy**: Foreign feeds that the phone cannot reach are skipped and listed. The PC SOCKS proxy is not ported.
12. **Keyword match**: Use the Jarvis keyword lists. ASCII keywords match whole words so `aid` does not match inside `said`. Chinese keywords stay substrings.

---

## Confirmed Assumptions (required)

- The user wants a written plan in this session before any app code.
- `mobile/ir-android` is the template for Gradle, Kotlin, and Compose versions.
- World Monitor map, hub insight, finance radar numbers, and cross-stream correlation cards are out.
- RAG, wiki, Jira, commit reports, and Confluence indexing are out.
- Cleartext HTTP is required for 人民日报 and 新华社 RSS.
- A failed individual feed does not discard today's successful items.

---

## Constraints & Non-Goals (include when relevant)

- No Jarvis server, no Ollama, no on-device LLM.
- No 3D globe, no 2D map.
- No Chinese translation, no MP3.
- No HTML scrapers (AP, PBOC, CSRC, 财联社, and the AI page scrapers).
- Do not vendor World Monitor (AGPL) source.
- Data older than 31 days is deleted.
- Do not implement until the user picks execution after the plan.

---

## Key Discoveries (required)

- Daily Fetch and World Monitor both run inside the RAG agent today (`scripts/rag/routes/daily_fetch.py`, `scripts/rag/routes/world_monitor.py`). The news JSON is already produced by RSS fetchers under `scripts/fetchers/news/` and catalogs `scripts/pipeline/world_sources.json` and `scripts/pipeline/finance_sources.json`.
- World catalog is mostly RSS. AP is scrape. Finance has about 31 sources, about 22 RSS, the rest scrape or API. AI fetchers under `scripts/fetchers/ai/` parse HTML, not RSS.
- World Monitor variants and keyword layers live in `scripts/pipeline/world_monitor.py` (`VARIANTS`, `LAYER_CATALOG`, `_STREAM_KW`, `_HAPPY_KW`, `_ENERGY_KW`, `_FINANCE_BUCKETS`). Hub coordinates and Ollama insight are the parts this app drops.
- `mobile/` currently contains only `ir-android` (Compose, minSdk 26, compileSdk 36, AGP 8.13, Kotlin 2.1.10) and `ir-guide`. The news app does not need the arm64-only native library, so it should not copy `abiFilters`.
- Desktop substring keyword checks false-positive on short English tokens (`aid` inside `said`). The phone matcher uses whole words for ASCII.

---

## Open Risks (include when relevant)

- Many foreign RSS hosts fail on a phone network in China. The app still works with the feeds that succeed.
- About forty feed URLs fetched in parallel can be slow. Concurrency is capped.
- The five AI RSS URLs are publisher feeds, not copied from the Python scrapers. A dead URL is dropped at implementation time, not replaced with a scraper.
- `oil` and `gas` as whole words still match a lot of energy copy. That matches the desktop lists.

---

## Current State (required)

- **Working**: Requirements confirmed. Design approved. Plan saved.
- **Pending**: User chooses review, execute, or defer. No app code yet.
- **Blocked**: None.

---

## Next Steps (required)

1. [x] Confirm scope and design
2. [x] Save the implementation plan at `docs/plans/2026-11-12-mobile-news.md`
3. [ ] User chooses review, execute, or defer
4. [ ] Only then create `mobile/news-android`

---

## References (required)

- `docs/plans/2026-11-12-mobile-news.md` -- implementation plan
- `docs/implementation/personal/world-monitor-impl.md` -- desktop monitor, including the map this app drops
- `docs/implementation/personal/daily-fetch-impl.md` -- desktop pipeline, including RAG steps this app drops
- `docs/implementation/briefing-pipeline/world-news-impl.md` -- world RSS catalog
- `scripts/pipeline/world_monitor.py` -- variants, layers, keywords
- `scripts/pipeline/world_sources.json` -- world feed list
- `scripts/pipeline/finance_sources.json` -- finance feed list
- `mobile/ir-android` -- Gradle and Compose versions to copy
