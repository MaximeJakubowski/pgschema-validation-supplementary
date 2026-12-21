"""Experiments E1 (cost of typing one object) and E2 (whole-graph validation time). Produces
Tables 1 and 2, Figures for E1 and E2, and every number used in the text.

    python analysis/e1_e2.py --results experiment/results/e1_e2 --out output

The results folder holds the result_find_typing_*.csv (E2) and result_profile_find_typing_*.csv (E1)
files of the run of experiment/settings/e1_e2.json. Rows of the JVM warm-up settings (warmup*) are
ignored. Reading the E1 profile (about 1.7 GB) takes a few minutes.

Outputs (in --out):
- table1_datasets.csv      Table 1: node/edge counts (from the data) and type counts (from the schemas)
- table2_total_time.csv    Table 2: T_total (s) per dataset and algorithm
- e1_stats_us.csv          E1: per-element statistics in microseconds
- e1_edge_node_ratio.csv   E1: median edge cost / median node cost
- e1_relative.csv          E1: ratios of medians between algorithms
- e1_rankings.csv          E1: order of the algorithms by median, q3 and p99
- e2_breakdown.csv         E2: T_total split into typing (summed E1) and the remainder
- e2_relative.csv          E2: ratios of T_total between algorithms
- claims.csv               one row per number in the text: section, claim, value
- fig_e1_typing_cost.pdf   E1: per-element typing cost (median, q1-q3, up to p99), nodes | edges
- fig_e2_per_element.pdf   E2: average time per object, split into typing (dark) and the rest (light)

All times in the result CSVs are nanoseconds; T_total = timeCallUDP + timeCountUDPResults, both
means over the timed repetitions.
"""

import argparse
import re
from pathlib import Path

import matplotlib.pyplot as plt
import pandas as pd
from matplotlib.lines import Line2D
from matplotlib.patches import Patch

from common import (COLORS, COLUMN_WIDTH, DATASETS, GRID, INK, INK_MUTED, LABELS, MARKERS, NAMES, PLOTTED,
                    TECHNIQUES, combine_runs, light, load_profile, result_files, style)

# Schema file of each dataset, for the type counts of Table 1.
SCHEMAS = {d: f"{d}/{d}.pgs" for d in DATASETS}
SCHEMAS["genewiki"] = "gwiki/gwiki.pgs"

claims = []


def claim(section, text, value):
    claims.append({"section": section, "claim": text, "value": value})


def fmt(x, digits=1):
    return f"{x:.{digits}f}"


def count_types(path):
    """Node and edge types declared in a .pgs file, in either syntax (CREATE ... TYPE or graph type)."""
    text = re.sub(r"--[^\n]*", "", Path(path).read_text())
    edges = len(re.findall(r"\]\s*->", text))
    created = len(re.findall(r"CREATE\s+(?:ABSTRACT\s+)?NODE\s+TYPE", text))
    if created:
        return created, edges
    # Graph type syntax: `(Name: ...)` or `(Name OPEN {...})` / `(Name {...})`; endpoints are `(: ...)`.
    nodes = len(re.findall(r"\(\s*(?:ABSTRACT\s+)?[A-Za-z_]\w*\s*(?::|OPEN\b|\{)", text))
    return nodes, edges


def table1(profile, schemas_dir, out):
    rows = []
    for ds in DATASETS:
        sub = profile[(profile.settingName == ds) & (profile.technique == "AUTOMATON")]
        n = int(sub[sub.entityType == "nodes"]["count"].iloc[0])
        e = int(sub[sub.entityType == "edges"]["count"].iloc[0])
        tn, te = count_types(schemas_dir / SCHEMAS[ds])
        rows.append({"dataset": NAMES[ds], "N": n, "E": e, "t_n": tn, "t_e": te})
    t = pd.DataFrame(rows)
    t.to_csv(out / "table1_datasets.csv", index=False)
    return t


def table2(summary, out):
    s = summary.copy()
    s["T_total"] = s.timeCallUDP + s.timeCountUDPResults
    t = s.pivot(index="settingName", columns="technique", values="T_total").reindex(DATASETS)
    t = t.reindex(columns=TECHNIQUES)
    n = s.groupby("settingName").numberOfElements.first().reindex(DATASETS)
    res = (t / 1e9).round(3)
    res.insert(0, "N+E", n)
    res.index = [NAMES[d] for d in res.index]
    res.to_csv(out / "table2_total_time.csv")
    return t


def setup_claims(summary, profile):
    sec = "Setup/Datasets"
    conforming = (summary.numberOfTypedResults == summary.numberOfElements).all()
    claim(sec, "every algorithm types every node and edge (find_typing rows)", f"{conforming} ({len(summary)} rows)")
    agree = summary.groupby("settingName").numberOfTypedResults.nunique().eq(1).all()
    claim(sec, "algorithms agree on the number of typed objects", agree)
    ran = sorted(profile[profile.technique == "SAT"].settingName.unique())
    claim(sec, "Time limit: datasets on which SAT ran (profile)", ", ".join(NAMES[d] for d in ran))
    in_e2 = sorted(summary[summary.technique == "SAT"].settingName.unique())
    claim(sec, "Time limit: datasets on which SAT completed E2", ", ".join(NAMES[d] for d in in_e2))


def e1(profile, out):
    sec = "E1"
    p = profile.copy()
    stats = p[["settingName", "technique", "entityType", "count"]].copy()
    for c in ["q1", "median", "q3", "p99", "mean"]:
        stats[c] = p[c] / 1e3
    stats.round(3).to_csv(out / "e1_stats_us.csv", index=False)

    claim(sec, "Typing is cheap: outliers up to about 0.1 s (max over all elements, excl. SAT, s)",
          fmt(p[p.technique != "SAT"]["max"].max() / 1e9, 3))

    no_sat = stats[stats.technique != "SAT"]
    for ent in ["nodes", "edges"]:
        sub = no_sat[no_sat.entityType == ent]
        lo, hi = sub.loc[sub["median"].idxmin()], sub.loc[sub["median"].idxmax()]
        claim(sec, f"median {ent[:-1]} cost excl. SAT, min (us)",
              f"{fmt(lo['median'])} ({lo.technique} on {NAMES[lo.settingName]})")
        claim(sec, f"median {ent[:-1]} cost excl. SAT, max (us)",
              f"{fmt(hi['median'])} ({hi.technique} on {NAMES[hi.settingName]})")

    ratio = no_sat["p99"] / no_sat["median"]
    claim(sec, "combinations with p99 within 2x of the median, excl. SAT", f"{(ratio <= 2).sum()} of {len(no_sat)}")
    claim(sec, "largest p99/median, excl. SAT", fmt(ratio.max(), 2))

    # Edge vs node cost.
    med = stats.pivot_table(index=["settingName", "technique"], columns="entityType", values="median")
    med["edge_node_ratio"] = med.edges / med.nodes
    med.round(3).to_csv(out / "e1_edge_node_ratio.csv")
    r = med.reset_index()
    r = r[r.technique != "SAT"]
    hard = ["genewiki", "icij"]
    rest = r[~r.settingName.isin(hard)].edge_node_ratio
    claim(sec, "edge/node median ratio, 8 datasets excl. Genewiki/ICIJ, excl. SAT",
          f"{fmt(rest.min())} to {fmt(rest.max())}")
    hr = r[r.settingName.isin(hard)].edge_node_ratio
    claim(sec, "edge/node median ratio, Genewiki and ICIJ, excl. SAT", f"{fmt(hr.min())} to {fmt(hr.max())}")
    tw = med.loc[("twitch", "SAT")]
    claim(sec, "SAT on Twitch: edge/node median ratio", fmt(tw.edge_node_ratio))

    # Rankings.
    rows = []
    for stat in ["median", "q3", "p99"]:
        for (ds, ent), g in stats.groupby(["settingName", "entityType"]):
            order = list(g.sort_values(stat).technique)
            expected = [t for t in TECHNIQUES if t in order]
            rows.append({"stat": stat, "dataset": NAMES[ds], "entityType": ent,
                         "order": " < ".join(order), "matches_expected": order == expected})
    rank = pd.DataFrame(rows)
    rank.to_csv(out / "e1_rankings.csv", index=False)
    exc = rank[(rank.stat == "median") & ~rank.matches_expected]
    claim(sec, "exceptions to Automaton < Lazy < ILP < SAT by median",
          "; ".join(f"{r.dataset} {r.entityType}: {r.order}" for r in exc.itertuples()) or "none")
    icij = med.loc["icij"]
    claim(sec, "ICIJ nodes median, Lazy vs Automaton (us)",
          f"{fmt(icij.loc['BRUTEFORCE', 'nodes'])} vs {fmt(icij.loc['AUTOMATON', 'nodes'])}")

    # Ratios of medians between algorithms.
    piv = stats.pivot_table(index=["settingName", "entityType"], columns="technique", values="median")
    rel = pd.DataFrame({
        "BF/AUT": piv.BRUTEFORCE / piv.AUTOMATON,
        "ILP/BF": piv.ILP / piv.BRUTEFORCE,
        "SAT/ILP": piv.SAT / piv.ILP,
    })
    rel.round(3).to_csv(out / "e1_relative.csv")
    faster = rel["BF/AUT"][rel["BF/AUT"] > 1]
    claim(sec, "Automaton faster than Lazy by median: up to (x)", fmt(faster.max()))
    claim(sec, "Automaton vs Lazy by median, smallest speedup where faster (x)", fmt(faster.min(), 2))
    claim(sec, "ILP slower than Lazy by median (x)", f"{fmt(rel['ILP/BF'].min())} to {fmt(rel['ILP/BF'].max())}")
    sat = rel["SAT/ILP"].dropna()
    claim(sec, "SAT slower than ILP by median (x)", f"{fmt(sat.min())} to {fmt(sat.max())} (max at {sat.idxmax()})")
    claim(sec, "Twitch edges median, SAT vs ILP (us)",
          f"{fmt(piv.loc[('twitch', 'edges'), 'SAT'], 0)} vs {fmt(piv.loc[('twitch', 'edges'), 'ILP'], 0)}")

    # The hardest objects.
    spread = no_sat.assign(iqr_ratio=no_sat.q3 / no_sat.q1)
    widest = spread.loc[spread.groupby(["settingName", "entityType"]).iqr_ratio.idxmax()]
    claim(sec, "widest spread (q3/q1) per dataset/kind, excl. SAT, is Automaton for",
          ", ".join(f"{NAMES[r.settingName]} {r.entityType}" for r in widest.itertuples() if r.technique == "AUTOMATON"))
    both = widest[widest.technique == "AUTOMATON"].groupby("settingName").size()
    claim(sec, "... for both nodes and edges", ", ".join(NAMES[d] for d in both[both == 2].index))
    p99 = stats.pivot_table(index=["settingName", "entityType"], columns="technique", values="p99")
    bf_better = p99[p99.BRUTEFORCE < p99.AUTOMATON].index
    claim(sec, "Lazy has a lower p99 than Automaton on",
          ", ".join(f"{NAMES[d]} {e}" for d, e in bf_better))
    gw = stats[(stats.settingName == "genewiki") & (stats.entityType == "edges")].set_index("technique")
    claim(sec, "Genewiki edges q3, Lazy vs Automaton (us)",
          f"{fmt(gw.loc['BRUTEFORCE', 'q3'], 0)} vs {fmt(gw.loc['AUTOMATON', 'q3'], 0)}")
    claim(sec, "Genewiki edges median, Automaton vs Lazy (us)",
          f"{fmt(gw.loc['AUTOMATON', 'median'], 0)} vs {fmt(gw.loc['BRUTEFORCE', 'median'], 0)}")


def e2(summary, profile, out):
    sec = "E2"
    s = summary.copy()
    s["T_total"] = s.timeCallUDP + s.timeCountUDPResults
    prof = profile.copy()
    prof["sum"] = prof["count"] * prof["mean"]
    e1_sum = prof.groupby(["settingName", "technique"])["sum"].sum().rename("E1_sum").reset_index()
    b = e1_sum.merge(s, on=["settingName", "technique"], how="left")
    b["n"] = b.groupby("settingName").numberOfElements.transform("max")
    b["T_total_s"] = b.T_total / 1e9
    b["E1_sum_s"] = b.E1_sum / 1e9
    # Split of T_total (preparation included), as in the bars of the E2 figure: typing (the E1 sum) and
    # the remainder (retrieval, iteration and preparation).
    b["typing_share"] = b.E1_sum / b.T_total
    b["remainder_us_per_obj"] = (b.T_total - b.E1_sum) / b.n / 1e3
    b["total_us_per_obj"] = b.T_total / b.n / 1e3
    b["prep_ms"] = b.timeCallUDP / 1e6
    b["scan_ns_per_obj"] = b.timeGraphElementCount / b.n
    b["scan_share"] = b.timeGraphElementCount / b.T_total
    cols = ["settingName", "technique", "n", "T_total_s", "E1_sum_s", "typing_share", "remainder_us_per_obj",
            "total_us_per_obj", "prep_ms", "scan_ns_per_obj", "scan_share"]
    b[cols].round(4).to_csv(out / "e2_breakdown.csv", index=False)

    done = b.dropna(subset=["T_total"])
    no_sat = done[done.technique != "SAT"]
    worst = no_sat.loc[no_sat.T_total.idxmax()]
    claim(sec, "Absolute cost: all datasets within (min), excl. SAT",
          f"{fmt(worst.T_total_s / 60, 2)} ({worst.technique} on {NAMES[worst.settingName]})")
    aut = done[done.technique == "AUTOMATON"].set_index("settingName")
    claim(sec, "Absolute cost: Automaton within (min)", fmt(aut.T_total_s.max() / 60, 2))
    tw = aut.loc["twitch"]
    claim(sec, "Twitch: objects, Automaton T_total (s), objects per second",
          f"{int(tw.n)}, {fmt(tw.T_total_s)}, {tw.n / tw.T_total_s:.0f}")

    t = s.pivot(index="settingName", columns="technique", values="T_total")
    rel = pd.DataFrame({"BF/AUT": t.BRUTEFORCE / t.AUTOMATON, "ILP/AUT": t.ILP / t.AUTOMATON,
                        "SAT/ILP": t.SAT / t.ILP}).reindex(DATASETS)
    rel.round(3).to_csv(out / "e2_relative.csv")
    fastest = t.idxmin(axis=1)
    claim(sec, "Automaton is the fastest on every dataset", (fastest == "AUTOMATON").all())
    for col, text in [("BF/AUT", "Automaton faster than Lazy (x)"),
                      ("ILP/AUT", "Automaton faster than ILP (x)"),
                      ("SAT/ILP", "SAT slower than ILP where it completes (x)")]:
        v = rel[col].dropna()
        claim(sec, text, f"{fmt(v.min())} to {fmt(v.max())}")
    sat_tw = b[(b.settingName == "twitch") & (b.technique == "SAT")].iloc[0]
    claim(sec, "Twitch SAT: T_total of one pass (min)", fmt(sat_tw.T_total_s / 60))

    claim(sec, "Where the time goes: preparation, max excl. Genewiki (ms)",
          fmt(done[done.settingName != "genewiki"].prep_ms.max(), 2))
    claim(sec, "Where the time goes: preparation on Genewiki (ms)",
          f"{fmt(done[done.settingName == 'genewiki'].prep_ms.min())} to "
          f"{fmt(done[done.settingName == 'genewiki'].prep_ms.max())}")
    # The split is shown for the plotted algorithms only (SAT is omitted from the E2 figure).
    claim(sec, "typing share of T_total, excl. SAT (%)",
          f"{fmt(100 * no_sat.typing_share.min())} to {fmt(100 * no_sat.typing_share.max())}")
    claim(sec, "remainder per object, excl. SAT (us)",
          f"{fmt(no_sat.remainder_us_per_obj.min(), 2)} to {fmt(no_sat.remainder_us_per_obj.max(), 2)}")
    rem_share = 1 - no_sat.set_index(["settingName", "technique"]).typing_share
    aut_rem = rem_share.xs("AUTOMATON", level=1)
    claim(sec, "remainder share for Automaton: StarWars, Twitch (%)",
          f"{fmt(100 * aut_rem['starwars'])}, {fmt(100 * aut_rem['twitch'])}")
    claim(sec, "remainder share for Automaton, max excl. StarWars (%)",
          fmt(100 * aut_rem.drop("starwars").max()))
    claim(sec, "scanning identifiers, max per object excl. StarWars (ns)",
          fmt(done[done.settingName != "starwars"].scan_ns_per_obj.max()))
    big = aut.sort_values("n").tail(2)
    claim(sec, "scan share of Automaton T_total on the two largest datasets (%)",
          ", ".join(f"{NAMES[d]} {fmt(100 * r.scan_share, 2)}" for d, r in big.iterrows()))
    top = rem_share.groupby(level=0).idxmax().map(lambda x: x[1])
    claim(sec, "datasets where Automaton has the highest remainder share, excl. SAT",
          f"{(top == 'AUTOMATON').sum()} of {len(top)} (not: "
          f"{', '.join(NAMES[d] for d in top[top != 'AUTOMATON'].index)})")
    claim(sec, "E1 sum below T_total for every dataset and algorithm", (done.E1_sum < done.T_total).all())

    for ds in ["pole", "cord19", "genewiki", "icij"]:
        claim(sec, f"Scaling: Automaton total time per object on {NAMES[ds]} (us)",
              fmt(aut.loc[ds].total_us_per_obj))
    g, c, tw = aut.loc["genewiki"], aut.loc["cord19"], aut.loc["twitch"]
    claim(sec, "Scaling: Genewiki slower than Cord19 and Twitch (Automaton)",
          g.T_total > c.T_total and g.T_total > tw.T_total)


def legend_handles(techniques=PLOTTED):
    return [Line2D([], [], color=COLORS[t], marker=MARKERS[t], linestyle="none", markersize=4,
                   label=LABELS[t]) for t in techniques]


def fig_e1(profile, out):
    """Per-element typing cost: median (marker), q1-q3 (thick bar), up to p99 (thin line)."""
    fig, axes = plt.subplots(1, 2, figsize=(COLUMN_WIDTH, 3.2), sharey=True)
    offsets = {t: (1 - i) * 0.25 for i, t in enumerate(PLOTTED)}
    for ax, entity in zip(axes, ["nodes", "edges"]):
        sub = profile[profile.entityType == entity]
        for y, ds in enumerate(DATASETS):
            if y % 2 == 0:
                ax.axhspan(y - 0.5, y + 0.5, color="#f3f2ef", zorder=0, linewidth=0)
            for t in PLOTTED:
                row = sub[(sub.settingName == ds) & (sub.technique == t)]
                yy = y + offsets[t]
                if row.empty:
                    ax.text(900, yy, "t/o", fontsize=4.5, color=INK_MUTED, va="center", ha="right")
                    continue
                r = row.iloc[0]
                us = lambda v: v / 1e3
                ax.plot([us(r.q3), us(r.p99)], [yy, yy], color=COLORS[t], linewidth=0.6, zorder=2)
                ax.plot([us(r.q1), us(r.q3)], [yy, yy], color=COLORS[t], linewidth=2.2,
                        solid_capstyle="round", zorder=3)
                ax.plot(us(r["median"]), yy, marker=MARKERS[t], color=COLORS[t], markersize=3.2,
                        markeredgecolor="white", markeredgewidth=0.4, zorder=4)
        ax.set_xscale("log")
        ax.set_xlim(1, 1000)
        ax.set_title(entity.capitalize(), color=INK)
        ax.grid(axis="x", which="major", color=GRID, linewidth=0.5, zorder=1)
        ax.set_axisbelow(True)
        for side in ["top", "right", "left"]:
            ax.spines[side].set_visible(False)
        ax.set_xlabel("time per element (µs, log)")
    axes[0].set_yticks(range(len(DATASETS)))
    axes[0].set_yticklabels([NAMES[d] for d in DATASETS])
    axes[0].set_ylim(-0.5, len(DATASETS) - 0.5)
    fig.legend(handles=legend_handles(), loc="upper center", ncol=3, frameon=False,
               bbox_to_anchor=(0.55, 1.0), handletextpad=0.2, columnspacing=0.9)
    fig.tight_layout(rect=(0, 0, 1, 0.95), w_pad=0.6)
    fig.savefig(out / "fig_e1_typing_cost.pdf")
    plt.close(fig)


def e2_table(summary, profile):
    s = summary.copy()
    prof = profile.copy()
    prof["sum"] = prof["count"] * prof["mean"]
    match = prof.groupby(["settingName", "technique"])["sum"].sum().rename("matchSum").reset_index()
    s = s.merge(match, on=["settingName", "technique"], how="left")
    s["n"] = s.numberOfElements
    s["total"] = s.timeCallUDP + s.timeCountUDPResults
    s["us_typing"] = s.matchSum / s.n / 1e3
    s["us_rest"] = (s.total - s.matchSum) / s.n / 1e3
    return s


def fig_e2_per_element(s, out):
    """Whole-graph time per element, split into typing (E1) and the rest (retrieval, overhead)."""
    fig, ax = plt.subplots(figsize=(COLUMN_WIDTH, 3.6))
    h = 0.25
    offsets = {t: (1 - i) * h for i, t in enumerate(PLOTTED)}
    for y, ds in enumerate(DATASETS):
        if y % 2 == 0:
            ax.axhspan(y - 0.5, y + 0.5, color="#f3f2ef", zorder=0, linewidth=0)
        for t in PLOTTED:
            row = s[(s.settingName == ds) & (s.technique == t)]
            yy = y + offsets[t]
            if row.empty:
                ax.text(3, yy, "t/o", fontsize=4.5, color=INK_MUTED, va="center", ha="left")
                continue
            r = row.iloc[0]
            total = r.us_typing + r.us_rest
            if r.us_rest < 0:
                # E1 sum exceeds T_total: no meaningful split; draw the total, marked "*"
                ax.barh(yy, total, height=h * 0.85, color=COLORS[t], zorder=2, edgecolor=INK,
                        linewidth=0.35, hatch="////")
                ax.text(total + 3, yy, f"{total:.0f}*", fontsize=4.5, color=INK_MUTED, va="center")
                continue
            # dark edge around both segments, so the typing/rest boundary is visible
            ax.barh(yy, r.us_typing, height=h * 0.85, color=COLORS[t], zorder=2,
                    edgecolor=INK, linewidth=0.35)
            ax.barh(yy, r.us_rest, left=r.us_typing, height=h * 0.85, facecolor=light(COLORS[t]),
                    zorder=2, edgecolor=INK, linewidth=0.35)
            if total > 150:
                ax.text(total + 3, yy, f"{total:.0f}", fontsize=4.5, color=INK_MUTED, va="center")
    ax.set_yticks(range(len(DATASETS)))
    ax.set_yticklabels([NAMES[d] for d in DATASETS])
    ax.set_ylim(-0.5, len(DATASETS) - 0.5)
    ax.set_xlim(0, 140)
    ax.set_xlabel("average validation time per object (µs)")
    ax.grid(axis="x", color=GRID, linewidth=0.5, zorder=1)
    ax.set_axisbelow(True)
    for side in ["top", "right", "left"]:
        ax.spines[side].set_visible(False)
    # Legend: algorithms only; the dark (typing) / light (rest) parts are explained in the caption.
    handles = [Patch(facecolor=COLORS[t], edgecolor=INK, linewidth=0.35, label=LABELS[t]) for t in PLOTTED]
    fig.legend(handles=handles, loc="upper center", frameon=False, ncol=3, handlelength=1.2,
               bbox_to_anchor=(0.55, 1.0), columnspacing=0.9)
    fig.tight_layout(rect=(0, 0, 1, 0.95))
    fig.savefig(out / "fig_e2_per_element.pdf")
    plt.close(fig)


def main():
    root = Path(__file__).resolve().parents[1]
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--results", required=True, help="results folder of the E1/E2 run")
    ap.add_argument("--schemas", default=root / "experiment" / "import",
                    help="folder with <dataset>/<schema>.pgs (for Table 1)")
    ap.add_argument("--out", default="output")
    args = ap.parse_args()

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    profile = combine_runs([load_profile(f) for f in result_files([args.results], "result_profile_find_typing_*.csv")])
    summary = combine_runs([pd.read_csv(f) for f in result_files([args.results], "result_find_typing_*.csv")])

    table1(profile, Path(args.schemas), out)
    table2(summary, out)
    setup_claims(summary, profile)
    e1(profile, out)
    e2(summary, profile, out)
    c = pd.DataFrame(claims)
    c.to_csv(out / "claims.csv", index=False)

    style()
    fig_e1(profile, out)
    fig_e2_per_element(e2_table(summary, profile), out)

    with pd.option_context("display.max_colwidth", None, "display.width", 250):
        print(c.to_string(index=False))
    print(f"\nWritten to {out}/")


if __name__ == "__main__":
    main()
