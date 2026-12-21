# Tickets

The folder a ticket lives in tells you its state and kind. Moving a ticket between folders is the only bookkeeping needed, apart from the table row and the `status:` line in the ticket file.

| Folder | Meaning |
|--------|---------|
| `implemented/` | Done and merged. Kept for history. |
| `unimplemented/concrete/` | Scoped code or tooling changes with acceptance criteria. Can be planned and built as they stand. |
| `unimplemented/future/` | Expansion ideas, research, and product bets. Need a decision or validation before any code. Not part of the core scrape, clean, enrich pipeline. |

When a ticket is finished: set `status: done`, move it to `implemented/`, and update its row below.

Status values: `open`, `in_progress`, `done`.

## Implemented

| ID | Title | Area | Priority |
|----|-------|------|----------|
| [001](implemented/001-deal-scorer.md) | DealScorer class | scoring | high |
| [002](implemented/002-api-response-caching.md) | TravelTime/WalkScore response caching | api | medium |
| [009](implemented/009-externalize-maps.md) | Externalize landlord/address maps | clean | medium |

## Unimplemented: concrete

| ID | Title | Area | Priority | Plan |
|----|-------|------|----------|------|
| [003](unimplemented/concrete/003-logging-framework.md) | Logging framework (SLF4J) | infra | medium | none |
| [004](unimplemented/concrete/004-sqlite-persistence.md) | SQLite/H2 persistence | storage | medium | none |
| [005](unimplemented/concrete/005-change-detection.md) | Change detection between scrapes | storage | medium | none |
| [007](unimplemented/concrete/007-raw-cleaned-diff-tool.md) | Raw-vs-cleaned diff tool | tooling | low | none |
| [008](unimplemented/concrete/008-optional-feature-normalization.md) | Optional feature normalization | clean | low | none |
| [010](unimplemented/concrete/010-public-transit-commute.md) | Public transit commute times | api | low | none |
| [019](unimplemented/concrete/019-integration-testing.md) | Integration testing | testing | medium | none |
| [020](unimplemented/concrete/020-docker-containerization.md) | Docker containerization | infra | low | none |
| [021](unimplemented/concrete/021-progress-indicator.md) | CLI progress bar and time estimates | cli | low | none |
| [022](unimplemented/concrete/022-landlord-address-audit-refinement.md) | Landlord/address audit refinement and remaining bed/bath conflicts | clean | low | written, not built |

## Unimplemented: future

| ID | Title | Area | Priority |
|----|-------|------|----------|
| [006](unimplemented/future/006-historical-rent-data.md) | Historical rent price data source | data | low |
| [011](unimplemented/future/011-rental-marketplace-epic.md) | Epic: independent-landlord rental marketplace | marketplace | low |
| [012](unimplemented/future/012-marketplace-validation.md) | Market validation and differentiation | marketplace | low |
| [013](unimplemented/future/013-multi-city-platform-architecture.md) | Multi-city platform architecture | marketplace | low |
| [014](unimplemented/future/014-landlord-portal-mvp.md) | Landlord portal MVP | marketplace | low |
| [015](unimplemented/future/015-renter-portal-mvp.md) | Renter portal MVP | marketplace | low |
| [016](unimplemented/future/016-trust-safety-legal.md) | Trust, safety, and legal compliance | marketplace | low |
| [017](unimplemented/future/017-monetization-and-pilot.md) | Monetization and La Crosse pilot | marketplace | low |
| [018](unimplemented/future/018-nyc-affordable-quality-aggregator.md) | NYC affordable-but-quality apartment finder | nyc | low |

## Suggested order to plan and build the rest

Plan each ticket right before building it, so the plan reflects the code as it is then.

| Step | Ticket | Why here |
|------|--------|----------|
| 1 | 022 | A plan already exists. It fixes audit noise and settles the seven bed/bath conflicts that affect the data you share. |
| 2 | 019 | End-to-end tests first, so the changes below can't silently break the output. 020 depends on it. |
| 3 | 003 | Logging touches almost every class. Doing it before more features avoids converting new code later. Design it together with 021. |
| 4 | 021 | Small and self-contained. It builds on the logging decision from 003. |
| 5 | 004 | Persistence. 005 can't start without it. |
| 6 | 005 | Change detection, built on 004. |
| 7 | 007 | A debugging tool. It is easier to design once logging and persistence exist. |
| 8 | 008 | Optional cleaner polish. Only matters if the feature fields look messy in real output. |
| 9 | 010 | New commute column. Depends on nothing, so it can move earlier if you want it. |
| 10 | 020 | Only worth it once scheduled or hosted runs are real. Needs 019. |
| 11 | 006 | Research first: find a usable rent data source before planning an integration. |
| 12 | 012 | Validate the marketplace idea before any build work. |
| 13 | 016 | Trust, safety, and legal limits shape what the portals can do. |
| 14 | 013 | Multi-city shape, informed by 012 and 016. |
| 15 | 014, 015 | The landlord and renter portals. They can be planned together. |
| 16 | 017 | Monetization and the La Crosse pilot, once there is something to pilot. |
| 17 | 011 | The epic closes when 012 to 017 are done or cancelled. |
| 18 | 018 | A separate product (NYC). Only revisit after the La Crosse tool is settled. |
