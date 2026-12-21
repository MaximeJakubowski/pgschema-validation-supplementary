"""Experiment E4 (synthetic hard types): the paper's E4 figure and every number quoted in the text.

    python analysis/e4.py --results results/e4 --out output

The results folder holds the result_timed_per_element_find_typing_*.csv files of the run of
experiment/settings/e4.json (inputs from synthetic/generate_e4.py). Rows of the JVM warm-up settings
(warmup*) are ignored: only setting names that start with the family (exp_n..., cycle_n...) are read.

Each cell (family, n, algorithm) types 10 identical nodes; `time` in the CSV is the mean over the
repetitions of one node (ns), and per cell we take the median over the 10 nodes. For cycle_n, only odd
n are measured (the node does not conform). SAT is run only for small n and is not plotted.

Outputs (in --out):
- e4_cells.csv           one row per (family, n, algorithm): median/min/max time per node (ms)
- e4_claims.csv          one row per number in the text
- fig_e4_hard_types.pdf
"""

import argparse
from pathlib import Path

import matplotlib.pyplot as plt
import numpy as np
import pandas as pd
from matplotlib.lines import Line2D
from matplotlib.ticker import FixedLocator, NullLocator

from common import COLORS, COLUMN_WIDTH, GRID, INK, LABELS, MARKERS, result_files, style

BASE = ["AUTOMATON", "BRUTEFORCE", "ILP"]  # run on the full grid and plotted
CYCLE_MAX_N = 13  # largest odd cycle n plotted
MAX_N = 16
NAME = r"^(exp|cycle)_n(\d+)(?:_[A-Z_]+)?$"
TYPE = {"exp": "ExpType", "cycle": "CycleType"}

claims = []


def claim(text, value):
    claims.append({"section": "E4", "claim": text, "value": value})


def load(results):
    """Per-cell statistics (ms) from one results folder."""
    frames = [pd.read_csv(f, usecols=["settingName", "technique", "time", "validationResult"])
              for f in result_files([results], "result_timed_per_element_find_typing_*.csv")]
    df = pd.concat(frames, ignore_index=True)
    parts = df.settingName.str.extract(NAME)
    df["family"], df["n"] = parts[0], pd.to_numeric(parts[1])
    df = df[df.family.notna()].astype({"n": int})
    conforms = (df.family == "exp") | (df.n % 2 == 0)
    expected = np.where(conforms, df.family.map(lambda f: f'["{TYPE[f]}"]'), "[]")
    claim("rows with a wrong typing result", int((df.validationResult != expected).sum()))
    claim("cells (setting x technique), exp", df[df.family == "exp"].groupby(["settingName", "technique"]).ngroups)
    claim("cells (setting x technique), cycle", df[df.family == "cycle"].groupby(["settingName", "technique"]).ngroups)
    df = df[df.n <= MAX_N]
    cells = (df.groupby(["family", "n", "technique"]).time
             .agg(nodes="count", median="median", min="min", max="max").reset_index())
    for c in ["median", "min", "max"]:
        cells[c] = cells[c] / 1e6  # ms
    return cells


def series(cells, family, tech, parity=None):
    """Per-n median (ms), optionally only odd (parity=1) or even (parity=0) n."""
    sub = cells[(cells.family == family) & (cells.technique == tech)]
    if parity is not None:
        sub = sub[sub.n % 2 == parity]
    return sub.set_index("n")["median"].sort_index()


def growth(s, lo, hi):
    """Geometric-mean factor per +2 of n between lo and hi."""
    return (s[hi] / s[lo]) ** (2 / (hi - lo))


def since(other, ilp):
    """Smallest n such that ILP is faster than `other` at every n' >= n (both indexed by n)."""
    ns = [n for n in other.index if n in ilp.index]
    for n in ns:
        if all(other[k] > ilp[k] for k in ns if k >= n):
            return int(n)


def numbers(cells):
    # --- exp
    exp = {t: series(cells, "exp", t) for t in BASE}
    ilp = exp["ILP"]
    claim("exp: ILP per node, min over all n (ms)", round(ilp.min(), 3))
    claim("exp: ILP per node, max over all n (ms)", round(ilp.max(), 3))
    for t in ["AUTOMATON", "BRUTEFORCE"]:
        s = exp[t]
        claim(f"exp: {t} at n=16 (ms)", round(s[16], 2))
        claim(f"exp: {t} growth per +2 of n, n=8..16", round(growth(s, 8, 16), 2))
        claim(f"exp: {t} / ILP at n=16", round(s[16] / ilp[16]))
        claim(f"exp: n from which on ILP always beats {t}", since(s, ilp))
        claim(f"exp: {t} at n<=8, max (ms)", round(s[s.index <= 8].max(), 3))
    claim("exp: ILP at n<=8, min (ms)", round(ilp[ilp.index <= 8].min(), 3))

    # --- cycle, odd n: the node does not conform
    odd = {t: series(cells, "cycle", t, 1) for t in BASE}
    for t in BASE:
        s = odd[t]
        lo, hi = int(s.index.min()), int(s.index.max())
        claim(f"cycle odd: {t} n range", f"{lo}..{hi}")
        claim(f"cycle odd: {t} at n={lo} (ms)", round(s[lo], 3))
        claim(f"cycle odd: {t} at n=13 (ms)", round(s[13], 1))
        claim(f"cycle odd: {t} growth per extra copy (+2 of n), n=5..13", round(growth(s, 5, 13), 1))
        claim(f"cycle odd: {t} monotone", bool(s.is_monotonic_increasing))
    claim("cycle odd: ILP at n=15 (s)", round(odd["ILP"][15] / 1e3, 1))
    claim("cycle odd: order at n=13 (fastest first)", sorted(BASE, key=lambda t: odd[t][13]))
    claim("cycle odd: fastest per n (n=5..13)", {n: min(BASE, key=lambda t: odd[t][n]) for n in range(5, 14, 2)})
    claim("cycle: branches at n=13 (13^6)", 13 ** 6)
    claim("cycle: branches at n=14 (14^7)", 14 ** 7)

    # --- SAT (small n only)
    sat_exp, sat_cyc = series(cells, "exp", "SAT"), series(cells, "cycle", "SAT", 1)
    claim("SAT exp per n (ms)", {int(n): round(v, 3) for n, v in sat_exp.items()})
    claim("SAT cycle odd per n (ms)", {int(n): round(v, 3) for n, v in sat_cyc.items()})
    others = {t: series(cells, "exp", t) for t in BASE}
    claim("SAT / slowest other on exp, per n", {int(n): round(v / max(others[t][n] for t in BASE), 1)
                                              for n, v in sat_exp.items()})
    claim("SAT / slowest other on cycle odd, per n", {int(n): round(v / max(odd[t][n] for t in BASE), 1)
                                                    for n, v in sat_cyc.items()})

    # per-node spread within a cell (identical nodes): max/min ratio over cells taking > 1 ms
    big = cells[cells["median"] > 1]
    claim("within-cell max/min over the 10 nodes, 95th pct over cells > 1 ms",
          round(float(np.percentile(big["max"] / big["min"], 95)), 2))


def style_axis(ax, title, series_list, step):
    """Linear n, log time (an exponential is a straight line); data in ms, y labels in ns.
    The y-range is the data range plus a margin of a factor 2; a tick every `step` decades."""
    lo = min(s.min() for s in series_list) / 2
    hi = max(s.max() for s in series_list) * 2
    k_lo, k_hi = int(np.ceil(np.log10(lo))) + 6, int(np.floor(np.log10(hi))) + 6  # decades in ns
    ns_ticks = [k for k in range(k_lo, k_hi + 1) if (k - k_hi) % step == 0]
    ax.set_yscale("log")
    ax.set_ylim(lo, hi)
    ax.yaxis.set_major_locator(FixedLocator([10.0 ** (k - 6) for k in ns_ticks]))
    ax.yaxis.set_minor_locator(NullLocator())
    ax.set_yticklabels([f"$10^{{{k}}}$" for k in ns_ticks])
    ax.set_title(title, color=INK, linespacing=1.3)
    ax.set_xlabel(r"$n$")
    ax.grid(axis="y", which="major", color=GRID, linewidth=0.5, zorder=1)
    ax.set_axisbelow(True)
    for side in ["top", "right"]:
        ax.spines[side].set_visible(False)


def x_ticks(ax, ticks, lim):
    """Label exactly the measured n."""
    ax.xaxis.set_major_locator(FixedLocator(ticks))
    ax.xaxis.set_minor_locator(NullLocator())
    ax.set_xticklabels([str(v) for v in ticks])
    ax.set_xlim(*lim)


def line(ax, s, t):
    ax.plot(s.index, s.values, color=COLORS[t], linewidth=0.9, zorder=3)
    ax.plot(s.index, s.values, linestyle="none", marker=MARKERS[t], color=COLORS[t], markersize=2.6,
            markeredgecolor="white", markeredgewidth=0.3, zorder=4)


def fig(cells, out):
    """Two panels at column width: exp (left) and cycle for odd n, where the node does not conform (right)."""
    fig, (ax_exp, ax_cyc) = plt.subplots(1, 2, figsize=(COLUMN_WIDTH, 2.25))

    exp = [series(cells, "exp", t) for t in BASE]
    for t, s in zip(BASE, exp):
        line(ax_exp, s, t)
    style_axis(ax_exp, "exp (&|)\nnode conforms", exp, 1)
    x_ticks(ax_exp, sorted(set(cells[cells.family == "exp"].n)), (1, 17))

    # every technique was measured up to n=13 (only ILP at n=15): plot the common range
    cyc = [series(cells, "cycle", t, 1).loc[:CYCLE_MAX_N] for t in BASE]
    for t, s in zip(BASE, cyc):
        line(ax_cyc, s, t)
    style_axis(ax_cyc, "cycle (&|&), odd $n$\nnode does not conform", cyc, 2)
    odd = sorted(set(cells[(cells.family == "cycle") & (cells.n % 2 == 1) & (cells.n <= CYCLE_MAX_N)].n))
    x_ticks(ax_cyc, odd, (4, CYCLE_MAX_N + 1))

    ax_exp.set_ylabel("time per node (ns, log)")
    handles = [Line2D([], [], color=COLORS[t], marker=MARKERS[t], markersize=3, linewidth=0.9,
                      markeredgecolor="white", markeredgewidth=0.3, label=LABELS[t]) for t in BASE]
    fig.legend(handles=handles, loc="upper center", ncol=4, frameon=False, bbox_to_anchor=(0.55, 1.0),
               handletextpad=0.3, columnspacing=0.8, handlelength=1.4)
    fig.subplots_adjust(left=0.15, right=0.98, bottom=0.17, top=0.75, wspace=0.35)
    fig.savefig(out / "fig_e4_hard_types.pdf")
    plt.close(fig)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--results", required=True, help="results folder of the E4 run")
    ap.add_argument("--out", default="output")
    args = ap.parse_args()

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    cells = load(args.results)
    cells.to_csv(out / "e4_cells.csv", index=False)
    numbers(cells)
    style()
    fig(cells, out)

    c = pd.DataFrame(claims)
    c.to_csv(out / "e4_claims.csv", index=False)
    with pd.option_context("display.max_colwidth", None, "display.width", 200):
        print(c.to_string(index=False))
    print(f"\nWritten to {out}/")


if __name__ == "__main__":
    main()
