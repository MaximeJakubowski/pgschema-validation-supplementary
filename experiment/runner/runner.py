import csv
import json
import logging
import os
import sys
import time
from datetime import datetime

from neo4j import GraphDatabase

# Path to external configuration file
CONFIG_PATH = "/app/import/experiment_settings.json"

# Neo4j connection
URI = "bolt://neo4j:7687"
AUTH = ("neo4j", "password")

VALID_STRATEGIES = {"ILP", "SAT", "AUTOMATON", "BRUTEFORCE"}

# Top-level keys recognised in the JSON config (besides "settings"):
#   experiment_repeat  (required if any setting runs find_typing)
#   sample_size        (required if any setting runs profile_find_typing)
#   timeout_minutes    (optional; positive number) — per-experiment-call
#                      transaction timeout, in minutes. When a single CALL
#                      exceeds it, the server aborts the transaction; the
#                      offending combination is logged as TIMEOUT and the
#                      runner continues with the next combination.
#                      Note that this timeout spans "experiment_repeat" since
#                      this is handled within a CALL.

# ---------------------------------------------------------------------------
# Experiment registry
# ---------------------------------------------------------------------------
# Each experiment maps a short key (used in JSON config under "run") to:
#   - procedure   : Cypher CALL string. The first two bindings ($schema, $tech)
#                   are common to every experiment; the rest binding's names
#                   must match name in extra_params items.
#   - extra_params: describes the rest of the procedure argument.
#                     name        -> Cypher placeholder name AND CSV column name
#                     config_key  -> top-level JSON config key supplying the value
#                     cast        -> applied before sending to Neo4j (e.g. int->str)
#   - columns     : ordered field names written to the CSV (after common cols).
#                   Each must be a key on every row-dict produced by extract_rows.
#   - extract_rows: callable(record) -> list of row-dicts. One Cypher record may
#                   produce multiple CSV rows (e.g. one per entity type for
#                   long-format profile output). Use [record] to pass a flat
#                   record through unchanged — neo4j.Record supports __getitem__
#                   so it works as a row-dict.
#   - serializers : optional per-column transforms (e.g. List<Double> -> JSON).
#
# To add a new experiment: add an entry here and reference its key from "run".
EXPERIMENT_REGISTRY = {
    "find_typing": {
        "procedure": "CALL pgschema.experiments.timedFindTyping($schema, $tech, $repeat)",
        "is_stream": False,
        "extra_params": [
            {
                "name": "repeat",
                "config_key": "experiment_repeat",
                "cast": str,
            }
        ],
        "columns": [
            "strategyName",
            "numberOfElements",
            "numberOfCheckedElements",
            "numberOfTypedResults",
            "timeGraphElementCount",
            "timeCallUDP",
            "timeCountUDPResults",
        ],
        # Record fields are flat at the top level — pass through unchanged.
        "extract_rows": lambda record: [record],
        "serializers": {},
    },
    "profile_find_typing": {
        "procedure": "CALL pgschema.experiments.profileFindTyping($schema, $tech, $sampleSize)",
        "is_stream": False,
        "extra_params": [
            {
                "name": "sampleSize",
                "config_key": "sample_size",
                "cast": int,
            }
        ],
        # Long format: one row per entity type. The procedure returns a single
        # ValidationTimingResult with two nested Map<String,Object> fields,
        # 'nodes' and 'edges', each containing the EntityMetrics fields.
        "columns": [
            "entityType",
            "count",
            "min",
            "max",
            "mean",
            "median",
            "stdDev",
            "q1",
            "q3",
            "p99",
            "samples",
        ],
        "extract_rows": lambda record: [
            {"entityType": "nodes", **record["nodes"]},
            {"entityType": "edges", **record["edges"]},
        ],
        "serializers": {
            # Serialize List<Double> as a JSON string for safe CSV round-trip.
            "samples": lambda v: json.dumps(list(v)) if v is not None else "",
        },
    },
    "timed_per_element_find_typing": {
        "procedure": "CALL pgschema.experiments.timedPerElementFindTyping($schema, $tech, $repeat, $p)",
        "is_stream": True,
        "extra_params": [
            {
                "name": "repeat",
                "config_key": "experiment_repeat",
                "cast": str,
            },
            {
                "name": "p",
                "config_key": "p",
                "cast": float,
            },
        ],
        "columns": [
            "objectId",
            "object",
            "isEdge",
            "time",
            "validationResult",
        ],
        "extract_rows": lambda record: [record],
        "serializers": {
            "validationResult": lambda v: json.dumps(list(v)) if v is not None else "",
        },
    },
}


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------
def load_config(path):
    """Load JSON config; return (top_level_params, settings).
    top_level_params holds every scalar at the JSON root (e.g. experiment_repeat,
    sample_size, timeout_minutes). settings is the per-dataset configuration map."""
    if not os.path.isfile(path):
        logging.info(f"ERROR: Config file not found: {path}")
        sys.exit(1)
    with open(path, "r") as f:
        cfg = json.load(f)

    if "settings" not in cfg or not isinstance(cfg["settings"], dict):
        logging.info(
            "ERROR: Config missing required key 'settings' (must be an object)."
        )
        sys.exit(1)

    settings = cfg["settings"]
    top_level_params = {k: v for k, v in cfg.items() if k != "settings"}
    return top_level_params, settings


def get_db_name(foldername, datafilename):
    """db name is the lower alphanumeric chars of folder+filename."""
    return "".join(filter(str.isalnum, f"{foldername}{datafilename}")).lower()


def verify_assets(experiment_settings, top_level_params):
    """Pre-flight check: confirm folders, schemas, GraphML files, config keys are sane."""
    missing_assets = []

    # Validate optional timeout_minutes if present.
    if "timeout_minutes" in top_level_params:
        val = top_level_params["timeout_minutes"]
        # bool is a subclass of int in Python — exclude it explicitly.
        if isinstance(val, bool) or not isinstance(val, (int, float)) or val <= 0:
            missing_assets.append(
                f"[config] 'timeout_minutes' must be a positive number, got: {val!r}"
            )

    # Only require config keys for experiments that are actually referenced.
    used_experiments = set()
    for config in experiment_settings.values():
        for exp_key in config.get("run", []):
            if exp_key in EXPERIMENT_REGISTRY:
                used_experiments.add(exp_key)

    for exp_key in used_experiments:
        for ep in EXPERIMENT_REGISTRY[exp_key]["extra_params"]:
            if ep["config_key"] not in top_level_params:
                missing_assets.append(
                    f"[config] Experiment '{exp_key}' requires top-level config key '{ep['config_key']}'"
                )

    for setting_name, config in experiment_settings.items():
        required_keys = ("folder", "schema", "technique", "data", "run")
        missing_keys = [k for k in required_keys if k not in config]
        for k in missing_keys:
            missing_assets.append(f"[{setting_name}] Missing config key: '{k}'")
        if missing_keys:
            continue

        base_folder_path = os.path.join("/app/import/", config["folder"])

        for strategy in config["technique"]:
            if strategy not in VALID_STRATEGIES:
                missing_assets.append(f"[{setting_name}] Invalid Strategy: {strategy}")

        for exp_key in config["run"]:
            if exp_key not in EXPERIMENT_REGISTRY:
                known = ", ".join(sorted(EXPERIMENT_REGISTRY.keys()))
                missing_assets.append(
                    f"[{setting_name}] Unknown experiment key '{exp_key}' (known: {known})"
                )

        if not os.path.isdir(base_folder_path):
            missing_assets.append(
                f"[{setting_name}] Missing Directory: {base_folder_path}"
            )
            continue

        schema_path = os.path.join(base_folder_path, config["schema"])
        if not os.path.isfile(schema_path):
            missing_assets.append(f"[{setting_name}] Missing Schema: {schema_path}")

        for datafilename in config["data"]:
            graphml_path = os.path.join(base_folder_path, f"{datafilename}.graphml")
            if not os.path.isfile(graphml_path):
                missing_assets.append(f"[{setting_name}] Missing Data: {graphml_path}")

    return missing_assets


def load_data(driver, experiment_settings):
    """Create databases (if needed) and import GraphML data into empty databases.
    No timeout is applied here — the timeout setting only governs experiment
    CALL queries, not data ingestion."""
    with driver.session(database="system") as system_session:
        for setting_name, config in experiment_settings.items():
            for datafilename in config["data"]:
                db_name = get_db_name(config["folder"], datafilename)
                # db_name is sanitized to alphanumeric in get_db_name, safe to interpolate.
                system_session.run(f"CREATE DATABASE {db_name} IF NOT EXISTS WAIT")

                with driver.session(database=db_name) as db_session:
                    count = db_session.run("MATCH (n) RETURN count(n) AS c").single()[
                        "c"
                    ]
                    if count == 0:
                        logging.info(f"LOG: Loading data for {datafilename}...")
                        graphml_file = (
                            f"file:///{config['folder']}/{datafilename}.graphml"
                        )
                        db_session.run(
                            "CALL apoc.import.graphml($file, {readLabels: true})",
                            file=graphml_file,
                        )


def is_timeout_exception(exc):
    """Best-effort detection of Neo4j transaction-timeout errors.
    Checks both the status code (when the driver attaches one) and the message."""
    code = getattr(exc, "code", "") or ""
    msg = str(exc).lower()
    return (
        "TimedOut" in code
        or "Timeout" in code
        or "timed out" in msg
        or "transactiontimeout" in msg
    )


def run_and_write_stream(
    db_session,
    exp_key,
    schema_file,
    tech,
    top_level_params,
    setting_name,
    datafilename,
    start_time,
):
    """Executes a streaming query and writes directly to a separate CSV."""
    spec = EXPERIMENT_REGISTRY[exp_key]
    extra_kwargs = {}
    raw_values = []
    param_cols = []
    for ep in spec["extra_params"]:
        raw_val = top_level_params[ep["config_key"]]
        extra_kwargs[ep["name"]] = ep["cast"](raw_val)
        raw_values.append(raw_val)
        param_cols.append(ep["name"])

    timeout_minutes = top_level_params.get("timeout_minutes")
    tx_config = {}
    if timeout_minutes is not None:
        tx_config["timeout"] = float(timeout_minutes) * 60.0  # neo4j wants seconds

    timestamp_str = start_time.strftime("%Y%m%d_%H%M%S")
    os.makedirs("/app/results", exist_ok=True)
    output_file = f"/app/results/result_{exp_key}_{setting_name}_{datafilename}_{tech}_{timestamp_str}.csv"

    with db_session.begin_transaction(**tx_config) as tx:
        result = tx.run(
            spec["procedure"],
            schema=schema_file,
            tech=tech,
            **extra_kwargs,
        )

        with open(output_file, "w", newline="") as f:
            writer = csv.writer(f)
            header = (
                ["startTime"]
                + param_cols
                + [
                    "settingName",
                    "database",
                    "technique",
                ]
                + spec["columns"]
            )
            writer.writerow(header)

            row_count = 0
            for record in result:
                row_dicts = spec["extract_rows"](record)
                for row_dict in row_dicts:
                    metric_values = _serialize_row(
                        row_dict, spec["columns"], spec["serializers"]
                    )
                    full_row = [
                        start_time.strftime("%Y-%m-%d %H:%M:%S"),
                        *raw_values,
                        setting_name,
                        datafilename,
                        tech,
                    ] + metric_values
                    writer.writerow(full_row)
                    row_count += 1
        tx.commit()

    return row_count, output_file


def run_single_experiment(db_session, exp_key, schema_file, tech, top_level_params):
    """Call the Cypher procedure for one experiment inside an explicit transaction.
    When top_level_params['timeout_minutes'] is set, that value (converted to
    seconds) is enforced server-side; on breach the driver raises an exception
    which the caller distinguishes via is_timeout_exception().
    Returns (raw_param_value, list_of_row_dicts)."""
    spec = EXPERIMENT_REGISTRY[exp_key]
    extra_kwargs = {}
    raw_values = []
    param_cols = []
    for ep in spec["extra_params"]:
        raw_val = top_level_params[ep["config_key"]]
        extra_kwargs[ep["name"]] = ep["cast"](raw_val)
        raw_values.append(raw_val)
        param_cols.append(ep["name"])

    timeout_minutes = top_level_params.get("timeout_minutes")
    tx_config = {}
    if timeout_minutes is not None:
        tx_config["timeout"] = float(timeout_minutes) * 60.0  # neo4j wants seconds

    with db_session.begin_transaction(**tx_config) as tx:
        record = tx.run(
            spec["procedure"],
            schema=schema_file,
            tech=tech,
            **extra_kwargs,
        ).single()
        tx.commit()

    if record is None:
        return raw_values, []

    return raw_values, spec["extract_rows"](record)


def _serialize_row(row_dict, columns, serializers):
    """Project row_dict onto columns in order, applying serializers where defined."""
    out = []
    for col in columns:
        val = row_dict[col]
        if col in serializers:
            val = serializers[col](val)
        out.append(val)
    return out


def execute_experiments(driver, experiment_settings, top_level_params):
    """Run every (setting × dataset × experiment × technique) combination.
    Returns {experiment_key: [rows...]} so each experiment type is written to
    its own CSV (the result schemas differ)."""
    timeout_minutes = top_level_params.get("timeout_minutes")
    results_by_experiment = {
        key: [] for key, spec in EXPERIMENT_REGISTRY.items() if not spec["is_stream"]
    }
    # One timestamp for the whole run; rows are appended after every call, so an
    # interrupted run keeps everything measured so far.
    run_timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")

    for setting_name, config in experiment_settings.items():
        for datafilename in config["data"]:
            db_name = get_db_name(config["folder"], datafilename)
            schema_file = f"file:///{config['folder']}/{config['schema']}"

            for exp_key in config["run"]:
                spec = EXPERIMENT_REGISTRY[exp_key]
                is_stream = spec["is_stream"]

                for tech in config["technique"]:
                    start_time = datetime.now()
                    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
                    logging.info(
                        f"LOG: {timestamp} Running {setting_name}/{exp_key} on {db_name} with {tech}..."
                    )
                    with driver.session(database=db_name) as db_session:
                        try:
                            if is_stream:
                                rows_written, out_file = run_and_write_stream(
                                    db_session,
                                    exp_key,
                                    schema_file,
                                    tech,
                                    top_level_params,
                                    setting_name,
                                    datafilename,
                                    start_time,
                                )
                                logging.info(
                                    f"LOG: Streamed {rows_written} rows to {out_file}"
                                )
                            else:
                                raw_params, row_dicts = run_single_experiment(
                                    db_session,
                                    exp_key,
                                    schema_file,
                                    tech,
                                    top_level_params,
                                )
                                if not row_dicts:
                                    logging.info(
                                        f"WARN: No record returned for {datafilename}/{exp_key}/{tech}"
                                    )
                                    continue
                                new_rows = []
                                for row_dict in row_dicts:
                                    metric_values = _serialize_row(
                                        row_dict, spec["columns"], spec["serializers"]
                                    )
                                    full_row = [
                                        start_time.strftime("%Y-%m-%d %H:%M:%S"),
                                        *raw_params,
                                        setting_name,
                                        datafilename,
                                        tech,
                                    ] + metric_values
                                    new_rows.append(full_row)
                                results_by_experiment[exp_key].extend(new_rows)
                                append_results(exp_key, new_rows, run_timestamp)
                        except Exception as e:
                            if is_timeout_exception(e):
                                limit = (
                                    f" (limit: {timeout_minutes}min)"
                                    if timeout_minutes is not None
                                    else ""
                                )
                                logging.info(
                                    f"TIMEOUT on {datafilename}/{exp_key}/{tech}{limit}: {e}"
                                )
                            else:
                                logging.info(
                                    f"ERROR on {datafilename}/{exp_key}/{tech}: {e}"
                                )

    return results_by_experiment


def result_header(exp_key):
    spec = EXPERIMENT_REGISTRY[exp_key]
    param_cols = [ep["name"] for ep in spec["extra_params"]]
    return ["startTime"] + param_cols + ["settingName", "database", "technique"] + spec["columns"]


def append_results(exp_key, rows, run_timestamp):
    """Append rows to this run's CSV for exp_key (header written on first use)."""
    if not rows:
        return
    os.makedirs("/app/results", exist_ok=True)
    output_file = f"/app/results/result_{exp_key}_{run_timestamp}.csv"
    is_new = not os.path.exists(output_file)
    with open(output_file, "a", newline="") as f:
        writer = csv.writer(f)
        if is_new:
            writer.writerow(result_header(exp_key))
        writer.writerows(rows)
    logging.info(f"LOG: Appended {len(rows)} rows to {output_file}")


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------
def run_experiment():
    time.sleep(5)  # wait for neo4j to start...

    top_level_params, experiment_settings = load_config(CONFIG_PATH)

    driver = GraphDatabase.driver(URI, auth=AUTH)
    try:
        # STEP 0: Verify config and required filesystem assets
        missing_assets = verify_assets(experiment_settings, top_level_params)
        if missing_assets:
            logging.info("ERROR: The following required files/values are missing:")
            logging.info(f"LOG: current path: {os.path.abspath(os.getcwd())}")
            for error in missing_assets:
                logging.info(f"  - {error}")
            logging.info("ERROR: Aborting to prevent runtime errors.")
            sys.exit(1)
        logging.info("LOG: Verification complete. All assets present.\n")

        # STEP 1: LOAD DATA
        load_data(driver, experiment_settings)

        # STEP 2: EXECUTE EXPERIMENTS
        results_by_experiment = execute_experiments(
            driver, experiment_settings, top_level_params
        )

        # Results are appended to the CSVs after every call (append_results).
        total = sum(len(r) for r in results_by_experiment.values())
        logging.info(f"LOG: Done; {total} result rows written during the run.")
    finally:
        driver.close()


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO)
    run_experiment()
