# Validation of Graph Databases against PG-Schema: experiments

Supplementary material for the paper *Validation of graph databases against PG-Schema* by
Jacek Ciszewski, Jakub Kłos, Maxime Jakubowski, Dominik Tomaszuk and Filip Murlak.

| What | Where |
|---|---|
| Datasets (GraphML) | Zenodo `10.5281/zenodo.24772223`: `paper_datasets.tar.gz` |
| Results of our runs (CSV) | Zenodo `10.5281/zenodo.24772223`: `paper_results.zip` |
| Schemas | `experiment/import/<dataset>/*.pgs` |
| Experiment setup (Docker, runner, settings) | `experiment/` |
| Generator of the synthetic E3 inputs | `synthetic/` |
| Analysis (tables, figures, numbers of the paper) | `analysis/` |
| Validation plugin: source code | `plugin_source/` |
| Validation plugin: prebuilt jar | `experiment/plugins/` |

## Names in the paper and in this repository

| Paper | Repository |
|---|---|
| Automaton, Lazy, ILP, SAT | `AUTOMATON`, `BRUTEFORCE`, `ILP`, `SAT` |
| E1: cost of typing | procedure `profileFindTyping` (runner key `profile_find_typing`) |
| E2: validation at scale | procedure `timedFindTyping` (runner key `find_typing`) |
| E3: adversarial types | procedure `timedPerElementFindTyping` (runner key `timed_per_element_find_typing`); files are named `e4` |

## Requirements

- Docker with Docker Compose
- Python 3.9 or later: `pip install -r requirements.txt`
- About 160 GB of RAM: Neo4j is configured with a 31 GB heap and a 128 GB page cache. For a quick
  test on a smaller machine, lower these values in `experiment/docker-compose.yml`.

## Setup

1. The validation plugin is `experiment/plugins/pgschema-validation-1.0.0-SNAPSHOT.jar`. Its source
   code is in [`plugin_source/`](plugin_source/README.md); to build the jar yourself (JDK 17; newer
   JDKs do not work with the Lombok version used):

   ```bash
   cd plugin_source && ./mvnw package -DskipTests
   cp target/pgschema-validation-1.0.0-SNAPSHOT.jar ../experiment/plugins/
   ```

2. Download `paper_datasets.tar.gz` and unpack it with `tar xzf paper_datasets.tar.gz -C experiment/import/`.
   This puts each dataset next to its schema:

   | Dataset | File |
   |---|---|
   | StarWars | `experiment/import/starwars/starwarsa.graphml` |
   | POLE | `experiment/import/pole/polea.graphml` |
   | SNB-BI | `experiment/import/snb/snba.graphml` |
   | MB6 | `experiment/import/mb6/mb6a.graphml` |
   | HET.IO | `experiment/import/hetio/hetioa.graphml` |
   | FIB25 | `experiment/import/fib25/fib25a.graphml` |
   | ICIJ | `experiment/import/icij/icija.graphml` |
   | Genewiki | `experiment/import/gwiki/gwikia.graphml` |
   | Cord19 | `experiment/import/cord19/cord19a.graphml` |
   | Twitch | `experiment/import/twitch/twitcha.graphml` |

3. Generate the synthetic inputs of E3: `python3 synthetic/generate_e4.py`

## Run

```bash
cd experiment
./run.sh settings/e1_e2.json   # E1 and E2 (about 2 days)
./run.sh settings/e4.json      # E3 (about 1.5 hours)
```

Results are written to `experiment/results/e1_e2/` and `experiment/results/e4/`.

## Analyze

```bash
python3 analysis/e1_e2.py --results experiment/results/e1_e2 --out output
python3 analysis/e4.py    --results experiment/results/e4    --out output
```

This computes the paper's tables, figures and numbers to `output/`. To use our results instead of your own, unzip `paper_results.zip` and pass `--results paper_results/e1_e2` and `--results paper_results/e4`.

## Measurement details

[MEASUREMENT.md](MEASUREMENT.md) describes what each experiment times (warm-ups, repetitions, time
limits, the E3 instances) and where the results in `paper_results.zip` come from.
