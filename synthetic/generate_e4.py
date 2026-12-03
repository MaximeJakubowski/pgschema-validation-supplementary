"""Generate the synthetic inputs of experiment E4 (hard types).

Writes every schema and graph referenced by an E4 settings file into experiment/import/e4/:

    python synthetic/generate_e4.py [experiment/settings/e4.json]

Two families of node types over labels l_1, ..., l_n:
- exp_n:   l_n & ((l_{n-1} | l_n) & ... & (l_1 | l_2)); n-1 binary choices, 2^(n-1) ways to pick.
           The type has no &|& pattern. A node with all labels l_1, ..., l_n conforms.
- cycle_n: floor(n/2) copies of the choice (l_1 & l_2) | (l_2 & l_3) | ... | (l_n & l_1) between
           adjacent labels on a cycle; an &|& type. A node with all labels conforms iff n is even.

Each graph <family>_n<NNN>_m<m>.graphml has m identical nodes carrying the labels l_1, ..., l_n.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_SETTINGS = ROOT / "experiment" / "settings" / "e4.json"
DATA_NAME = re.compile(r"^(exp|cycle)_n(\d+)_m(\d+)$")


def exp_schema(n):
    if n < 2:
        raise ValueError("exp_n needs n >= 2")
    expr = "(l_1 | l_2)"
    for i in range(2, n):
        expr = f"((l_{i} | l_{i + 1}) & {expr})"
    return f"""CREATE NODE TYPE
( ExpType : l_{n} & {expr} );
CREATE GRAPH TYPE EXP LOOSE {{
    ExpType
}};
    """


def cycle_schema(n):
    if n < 3:
        raise ValueError("cycle_n needs n >= 3")
    labels = [f"l_{i}" for i in range(1, n + 1)]
    pairs = [f"({labels[i]} & {labels[(i + 1) % n]})" for i in range(n)]
    choice = pairs[-1]
    for p in reversed(pairs[:-1]):
        choice = f"({p} | {choice})"
    expr = choice
    for _ in range(n // 2 - 1):
        expr = f"({choice} & {expr})"
    return f"""CREATE NODE TYPE
( CycleType : {expr} );
CREATE GRAPH TYPE CYCLE LOOSE {{
    CycleType
}};
    """


def graph(n, m):
    """GraphML with m identical nodes labelled l_1, ..., l_n."""
    labels = ":" + ":".join(f"l_{i}" for i in range(1, n + 1))
    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<graphml xmlns="http://graphml.graphdrawing.org/xmlns"',
        '         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"',
        '         xsi:schemaLocation="http://graphml.graphdrawing.org/xmlns http://graphml.graphdrawing.org/xmlns/1.0/graphml.xsd">',
        '  <key id="labels" for="node" attr.name="labels" attr.type="string"/>',
        '  <graph id="G" edgedefault="directed">',
    ]
    for i in range(m):
        lines += [f'     <node id="n{i}">', f'         <data key="labels">{labels}</data>', "     </node>"]
    lines += ["  </graph>", "</graphml>"]
    return "\n".join(lines)


SCHEMA = {"exp": exp_schema, "cycle": cycle_schema}


def main(settings_path):
    settings = json.loads(Path(settings_path).read_text())["settings"]
    written = set()
    for setting in settings.values():
        out = ROOT / "experiment" / "import" / setting["folder"]
        out.mkdir(parents=True, exist_ok=True)
        for data in setting["data"]:
            family, n, m = DATA_NAME.match(data).groups()
            n, m = int(n), int(m)
            if setting["schema"] != f"{family}_n{n:03d}.pgs":
                raise ValueError(f"schema {setting['schema']} does not match data {data}")
            (out / setting["schema"]).write_text(SCHEMA[family](n))
            (out / f"{data}.graphml").write_text(graph(n, m))
            written.add(data)
    print(f"wrote {len(written)} schema/graph pairs to {out.relative_to(ROOT)}/")


if __name__ == "__main__":
    if len(sys.argv) > 2:
        sys.exit(f"Usage: {sys.argv[0]} [settings.json]")
    main(sys.argv[1] if len(sys.argv) == 2 else DEFAULT_SETTINGS)
