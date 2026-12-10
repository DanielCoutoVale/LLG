# Instructions for programming agents

Read specifications/architecture.md and the relevant module specification before editing. Implement one ticket at a time; check dependencies and write acceptance tests first. Never invent linguistic categories or theoretical mechanisms to fill gaps; document unresolved questions and request review. No fixed processing pipeline, shared reasoning infrastructure, authoritative social graph or access to simulated reality outside the sensorial interface. Do not retain raw sensory recordings. Do not implement historical diffs or optimise scalability prematurely. Run tests and report actual results; do not mark a ticket done without passing acceptance and regression tests. Preserve unrelated files. Follow LICENSE. See tickets/INDEX.md.

## Java module naming (BUG01, #66)

All implementation tickets must use the following JPMS module and Java package roots. Keep numbered directory names, Gradle project paths and architecture IDs unchanged. Do not introduce numeric Java names or suppress compiler warnings. Complete #66 before further module implementation.

| Architecture ID | Java module/package root |
|---|---|
| M01 | `llg.world` |
| M02 | `llg.sensorial` |
| M03 | `llg.discourse` |
| M04 | `llg.interpersonal.base` |
| M05 | `llg.textual.base` |
| M06 | `llg.experiential.base` |
| M07 | `llg.logical.base` |
| M08 | `llg.culture` |
| M09 | `llg.language` |
| M10 | `llg.knowledge` |
| M11 | `llg.activation` |
| M12 | `llg.combination` |
| M13 | `llg.interpersonal.reasoning` |
| M14 | `llg.textual.reasoning` |
| M15 | `llg.experiential.reasoning` |
| M16 | `llg.logical.reasoning` |
| M17 | `llg.compatibilisation` |
| M18 | `llg.actualisation` |
| M19 | `llg.contextual.evidence` |
| M20 | `llg.decision` |
| M21 | `llg.praxis` |
| M22 | `llg.historical.transformation` |
