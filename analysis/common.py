"""Shared constants, plotting style and result loading for the analysis scripts."""

import csv
import sys
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd

TECHNIQUES = ["AUTOMATON", "BRUTEFORCE", "ILP", "SAT"]
PLOTTED = ["AUTOMATON", "BRUTEFORCE", "ILP"]
LABELS = {"AUTOMATON": "Automaton", "BRUTEFORCE": "BruteForce", "ILP": "ILP", "SAT": "SAT"}
COLORS = {"AUTOMATON": "#2a78d6", "BRUTEFORCE": "#eb6834", "ILP": "#1baf7a", "SAT": "#52514e"}
MARKERS = {"AUTOMATON": "o", "BRUTEFORCE": "s", "ILP": "D", "SAT": "^"}

# Datasets (setting names in experiment/settings/e1_e2.json), ordered by size, with their names in the paper.
DATASETS = ["starwars", "pole", "snb", "mb6", "hetio", "fib25", "icij", "genewiki", "cord19", "twitch"]
NAMES = {
    "starwars": "StarWars", "pole": "POLE", "snb": "SNB-BI", "mb6": "MB6", "hetio": "HET.IO",
    "fib25": "FIB25", "icij": "ICIJ", "genewiki": "Genewiki", "cord19": "Cord19", "twitch": "Twitch",
}

INK = "#0b0b0b"
INK_MUTED = "#52514e"
GRID = "#e4e3df"
COLUMN_WIDTH = 3.33  # inches, ACM sigconf column


def style():
    plt.rcParams.update({
        "font.family": "serif",
        "font.size": 7,
        "axes.labelsize": 7,
        "axes.titlesize": 7.5,
        "xtick.labelsize": 6.5,
        "ytick.labelsize": 6.5,
        "legend.fontsize": 6.5,
        "axes.edgecolor": INK_MUTED,
        "axes.labelcolor": INK,
        "xtick.color": INK_MUTED,
        "ytick.color": INK,
        "axes.linewidth": 0.6,
        "xtick.major.width": 0.6,
        "ytick.major.width": 0,
        "pdf.fonttype": 42,
        "ps.fonttype": 42,
    })


def result_files(folders, pattern):
    """The result CSVs matching `pattern` in each folder, folder by folder in the order given."""
    files = []
    for folder in folders:
        found = sorted(Path(folder).glob(pattern))
        if not found:
            sys.exit(f"no {pattern} in {folder}")
        files += found
    return files


def load_profile(path):
    """Statistics of a result_profile_find_typing CSV, without the (large) `samples` column."""
    csv.field_size_limit(sys.maxsize)
    df = pd.read_csv(path, usecols=lambda c: c != "samples", engine="python")
    return df[["settingName", "technique", "entityType", "count", "min", "max", "mean", "median", "q1", "q3",
               "p99"]]


def combine_runs(frames):
    """Concatenate the tables of several result files, in the order given. JVM warm-up settings
    (`warmup*`) are dropped; if several files contain the same (settingName, technique), the last wins."""
    df = pd.concat([f.assign(_run=i) for i, f in enumerate(frames)], ignore_index=True)
    df = df[~df.settingName.str.startswith("warmup")]
    last = df.groupby(["settingName", "technique"])["_run"].transform("max")
    return df[df._run == last].drop(columns="_run").reset_index(drop=True)


def light(color, amount=0.35):
    """Opaque tint of `color` (mixed with white), so edges drawn on top stay crisp."""
    rgb = matplotlib.colors.to_rgb(color)
    return tuple(amount * c + (1 - amount) for c in rgb)
