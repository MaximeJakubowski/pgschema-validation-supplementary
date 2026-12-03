# PG-Schema validation plugin for Neo4j

Source of the Neo4j plugin used in the experiments. It parses a PG-Schema and finds, for every node and edge of the database, the node or edge types it matches. There are four matching strategies: `AUTOMATON`, `BRUTEFORCE`, `SAT` and `ILP`.

## Build

Requires JDK 17. The Maven wrapper downloads Maven.

```bash
./mvnw package
```

This runs the unit tests and writes the plugin to `target/pgschema-validation-1.0.0-SNAPSHOT.jar`. Add `-DskipTests` to skip the tests.

## Install

Copy the jar to the `plugins/` directory of Neo4j (the experiments used Neo4j 2026.04.0 with APOC, see `../experiment/docker-compose.yml`) and set:

```
dbms.security.procedures.unrestricted=apoc.*,pgschema.*
dbms.security.procedures.allowlist=apoc.*,pgschema.*
apoc.import.file.enabled=true
```

Schema files are read from the Neo4j `import/` directory, e.g. `"file:///snb/snb.pgs"`.

## Procedures

`strategy` is one of `AUTOMATON` (default), `BRUTEFORCE`, `SAT`, `ILP`. Times are in nanoseconds.

| Procedure | Returns |
|---|---|
| `pgschema.experiments.findTyping(schemaFile, strategy, reportTyped = true)` | per node/edge: `obj`, `matchedTypes`. With `reportTyped = false`, only untyped elements |
| `pgschema.experiments.findTypingInline(schemaText, strategy, reportTyped = true)` | as `findTyping`, with the schema given as a string |
| `pgschema.experiments.timedFindTyping(schemaFile, strategy, repeat = "5", reportTyped = true)` | one row: element counts, schema parsing + matcher preparation time (`timeCallUDP`) and validation time (`timeCountUDPResults`), averaged over `repeat` runs after one warm-up run |
| `pgschema.experiments.profileFindTyping(schemaFile, strategy, sampleSize = 1000, timeout = -1)` | per-element time statistics for `nodes` and `edges` (count, min, max, mean, median, stdDev, q1, q3, p99, sample of times) |
| `pgschema.experiments.timedPerElementFindTyping(schemaFile, strategy, repeat = "5", p = 1.0, timeout = -1)` | per node/edge, sampled with probability `p`: `objectId`, `object`, `isEdge`, `time` (mean over `repeat`), `validationResult` |

`timeout` is in seconds (`-1`: none).

Example:

```cypher
CALL pgschema.experiments.findTyping("file:///snb/snb.pgs", "AUTOMATON", false)
YIELD obj, matchedTypes
RETURN obj;
```

## Code layout

All under `src/main/java/pgschema/validation/`:

| Path | Contents |
|---|---|
| `ExperimentUDPs.java` | the procedures above |
| `parser/` | schema parser; the grammar is `src/main/antlr4/PGSchema.g4` |
| `schema/` | schema model: node and edge types, type expressions, properties |
| `matching/automaton/` | `AUTOMATON` strategy |
| `matching/bruteforce/` | `BRUTEFORCE` strategy |
| `matching/formula/` | `SAT` strategy (Choco solver) |
| `matching/formula2/` | `ILP` strategy (Choco solver) |
| `matching/common/` | type pruning used by `BRUTEFORCE`, `SAT` and `ILP` |

Unit tests (`src/test/java/`) cover the parser and each strategy.
