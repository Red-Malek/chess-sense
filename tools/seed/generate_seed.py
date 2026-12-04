#!/usr/bin/env python3
"""Generate a Flyway seed migration from tools/seed/positions.csv.

SUPERSEDED by tools/dataset/build_dataset.py, which also validates and stores the accepted
reference lines that every position now needs, and records source and engine verification.
Kept for reference. It no longer has a default migration version: V6 was never committed and
V7 already exists, so Flyway would refuse a new V6 on any database that has V7 applied.

CSV columns (header required):
  fen          full 6-field FEN
  difficulty   EASY | INTERMEDIATE | ADVANCED
  game_phase   OPENING | MIDDLEGAME | ENDGAME
  verdict      WHITE_BETTER | EQUAL | BLACK_BETTER
  categories   one or more of Tactical, Positional, Defensive, Technical, separated by ';'
  explanation  short text shown after the player answers

The checks here are structural only. They do NOT prove a verdict is right: verify every
reference evaluation with an engine and your own judgement before committing.

Usage:
  python3 tools/seed/generate_seed.py --version 12 --name add_more_positions
  python3 tools/seed/generate_seed.py --check         # validate and report only
"""
import argparse
import csv
import re
import sys
from collections import Counter
from pathlib import Path

DIFFICULTY = {"EASY", "INTERMEDIATE", "ADVANCED"}
PHASE = {"OPENING", "MIDDLEGAME", "ENDGAME"}
VERDICT = {"WHITE_BETTER", "EQUAL", "BLACK_BETTER"}
CATEGORIES = {"Tactical", "Positional", "Defensive", "Technical"}
HEADERS = ["fen", "difficulty", "game_phase", "verdict", "categories", "explanation"]


def check_fen(fen):
    """Return an error message, or None when the FEN is structurally valid."""
    parts = fen.split()
    if len(parts) != 6:
        return "FEN must have 6 space-separated fields"
    placement, side, castling, ep, half, full = parts
    ranks = placement.split("/")
    if len(ranks) != 8:
        return "piece placement must have 8 ranks"
    for rank in ranks:
        total = 0
        for ch in rank:
            if ch in "12345678":
                total += int(ch)
            elif ch in "pnbrqkPNBRQK":
                total += 1
            else:
                return f"invalid character '{ch}' in piece placement"
        if total != 8:
            return f"rank '{rank}' does not add up to 8 squares"
    if placement.count("K") != 1 or placement.count("k") != 1:
        return "each side must have exactly one king"
    if "P" in ranks[0] + ranks[7] or "p" in ranks[0] + ranks[7]:
        return "pawns cannot stand on the first or last rank"
    if placement.count("P") > 8 or placement.count("p") > 8:
        return "more than 8 pawns for one side"
    white = sum(placement.count(c) for c in "PNBRQK")
    black = sum(placement.count(c) for c in "pnbrqk")
    if white > 16 or black > 16:
        return "more than 16 pieces for one side"
    if side not in ("w", "b"):
        return "side to move must be w or b"
    if not re.fullmatch(r"-|(?=.)K?Q?k?q?", castling):
        return "invalid castling field"
    if not re.fullmatch(r"-|[a-h][36]", ep):
        return "invalid en passant field"
    if not half.isdigit() or not full.isdigit() or int(full) < 1:
        return "invalid halfmove or fullmove counter"
    return None


def sql(text):
    return "'" + text.replace("'", "''") + "'"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--csv", default="tools/seed/positions.csv")
    ap.add_argument("--version", type=int, help="new Flyway version, higher than every existing one")
    ap.add_argument("--name", default="seed_positions")
    ap.add_argument("--outdir", default="backend/src/main/resources/db/migration")
    ap.add_argument("--check", action="store_true", help="validate only, write nothing")
    ap.add_argument("--force", action="store_true", help="overwrite an existing migration file")
    args = ap.parse_args()

    errors, rows = [], []
    with open(args.csv, newline="", encoding="utf-8-sig") as fh:
        reader = csv.DictReader(fh)
        if reader.fieldnames != HEADERS:
            sys.exit(f"CSV header must be exactly: {','.join(HEADERS)}")
        for n, row in enumerate(reader, start=2):
            fen = (row["fen"] or "").strip()
            diff = (row["difficulty"] or "").strip().upper()
            phase = (row["game_phase"] or "").strip().upper()
            verdict = (row["verdict"] or "").strip().upper()
            cats = [c.strip() for c in (row["categories"] or "").split(";") if c.strip()]
            expl = (row["explanation"] or "").strip()

            def err(msg):
                errors.append(f"line {n}: {msg}")

            problem = check_fen(fen)
            if problem:
                err(problem)
            if diff not in DIFFICULTY:
                err(f"difficulty must be one of {sorted(DIFFICULTY)}")
            if phase not in PHASE:
                err(f"game_phase must be one of {sorted(PHASE)}")
            if verdict not in VERDICT:
                err(f"verdict must be one of {sorted(VERDICT)}")
            if not cats:
                err("at least one category is required")
            for c in cats:
                if c not in CATEGORIES:
                    err(f"unknown category '{c}' (allowed: {sorted(CATEGORIES)})")
            if not expl:
                err("explanation is required")
            rows.append((fen, diff, phase, verdict, cats, expl))

    seen = {}
    for i, r in enumerate(rows, start=2):
        if r[0] in seen:
            errors.append(f"line {i}: duplicate FEN (first seen on line {seen[r[0]]})")
        seen.setdefault(r[0], i)

    if not rows and not errors:
        sys.exit("positions.csv has no data rows yet.")
    if errors:
        print("\n".join(errors), file=sys.stderr)
        sys.exit(f"\n{len(errors)} problem(s) found. Nothing written.")

    print(f"{len(rows)} positions OK")
    for label, idx in (("verdict", 3), ("difficulty", 1), ("game phase", 2)):
        counts = Counter(r[idx] for r in rows)
        print(f"  {label}: " + ", ".join(f"{k}={v}" for k, v in sorted(counts.items())))
    cat_counts = Counter(c for r in rows for c in r[4])
    print("  categories: " + ", ".join(f"{k}={v}" for k, v in sorted(cat_counts.items())))

    if args.check:
        return
    if args.version is None:
        sys.exit("--version is required (use a version higher than every existing migration)")

    out = Path(args.outdir) / f"V{args.version}__{args.name}.sql"
    if out.exists() and not args.force:
        sys.exit(f"{out} already exists. Flyway migrations must not change once merged; "
                 "use a new --version, or --force while still unmerged.")

    lines = [
        "-- Generated by tools/seed/generate_seed.py from tools/seed/positions.csv.",
        "-- Do not edit after this migration has been merged: add a new migration instead.",
        "",
    ]
    for fen, diff, phase, verdict, cats, expl in rows:
        lines.append(
            "INSERT INTO positions (fen, difficulty, game_phase, correct_verdict, explanation) VALUES "
            f"({sql(fen)}, {sql(diff)}, {sql(phase)}, {sql(verdict)}, {sql(expl)});"
        )
        names = ", ".join(sql(c) for c in cats)
        lines.append(
            "INSERT INTO position_categories (position_id, category_id) "
            f"SELECT p.id, c.id FROM positions p, categories c WHERE p.fen = {sql(fen)} AND c.name IN ({names});"
        )
        lines.append("")
    out.write_text("\n".join(lines), encoding="utf-8")
    print(f"Wrote {out}")


if __name__ == "__main__":
    main()
