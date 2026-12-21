# Measurement details

This file explains what exactly the experiments time, and where our presented results come from. Each experiment is one procedure in
`plugin_source/src/main/java/pgschema/validation/ExperimentUDPs.java`, and the runner
`experiment/runner/runner.py` calls these procedures.

## All experiments

- The runner calls one procedure per setting, experiment and algorithm, in the order of the settings file. All calls go to one Neo4j instance, which is not restarted between them. Each call runs on a single thread.
- Each call has a time limit: 12 hours for E1 and E2, 60 minutes for E3. In our runs, every call finished within its limit.
- Every algorithm computes all types of every object.
- Each settings file starts with untimed JVM warm-up settings (`warmup*`), which the analysis ignores. In addition, each procedure types some objects untimed before it starts timing.
- Times are in nanoseconds (`System.nanoTime()`).

## E1: cost of typing (`profileFindTyping`)

Reading the schema and preparing the algorithm (for Automaton, compiling the automata) are not timed. After an untimed warm-up on the first 10,000 nodes and 10,000 edges, every object is loaded from Neo4j (untimed), and computing all its types is timed once. The procedure returns statistics over all nodes and over all edges: median, quartiles, 99th percentile and others.

## E2: validation at scale (`timedFindTyping`)

One untimed validation pass, which also checks that every object gets a type, is followed by five timed passes. Each pass has two timed parts:

- preparation (`timeCallUDP`): reading the schema and preparing the algorithm;
- validation (`timeCountUDPResults`): retrieving and typing every object.

T_total is the sum of the two means.

E1 and E2 are separate calls. For each dataset, the runner runs E2 with each algorithm, then E1 with each. In the E2 figure, the dark part of a bar is the E1 typing time summed over all objects. The light part is the rest of T_total: retrieval, iteration, etc.

## E3: adversarial types (`timedPerElementFindTyping`)

Each instance is a graph with 10 identical nodes. After an untimed warm-up that types all 10 nodes, each node is typed 3 times, and the procedure reports the mean of the three times. Per instance, the analysis reports the median over the 10 nodes and checks every typing result.

| Family | Automaton, Lazy, ILP | SAT |
|---|---|---|
| exp_n | n = 2, 4, ..., 16 | n = 2, 4, ..., 12 |
| cycle_n | n = 5, 7, ..., 13 (ILP also n = 15) | n = 5, 7 |

SAT is run only for small n: a single typing already takes about 30 s on exp_10 and 15 s on cycle_7.

## Paper runs

The results in `paper_results.zip` were produced with the settings files in `experiment/settings/`. 
`SHA256SUMS` lists a checksum for every file.

- **`e1_e2/`.** All datasets except StarWars come from a run on 12 to 14 November 2026. StarWars was the first dataset of that run, measured right after Neo4j started, so we measured it again after the warm-up rounds, on 26 November 2026.
- **`e4/`.** One run, on 26 November 2026.

Our runs used a plugin jar with SHA-256 `38c11acc3020ab1032e622b9f5c808391df66e39f773da26f225cdfc9ff24ea1`.
The jar in `experiment/plugins/` (SHA-256 `f696b60e74c07002f0e794260b2c6b49d02f9726c0ad41f33d509a854b4c684b`) is built from the same validation code. The only difference is that it no longer bundles APOC classes, which conflicted with the APOC version that Neo4j installs.
