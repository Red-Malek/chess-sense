#!/usr/bin/env python3
"""Validate the curated ChessSense dataset and turn it into a Flyway migration or an import file.

Inputs (in this folder):
  positions.json          curated positions: FEN, verdict, explanation, categories, reference lines,
                          source and verification status (reviewed by a human, edited by hand)
  engine-analysis.json    raw engine output written by analyze_positions.mjs (never edited by hand)

Checks, for every position:
  * the FEN is a legal, playable position (python-chess), stored in normalized form
  * verdict, difficulty, game phase and categories use the allowed values
  * explanation, source name and license are present
  * at least one reference line; every move is legal from the FEN (SAN or UCI accepted,
    stored as UCI + SAN); no two lines of a position are equal
  * no two positions share a FEN (compared on placement, side, castling and en passant)
  * verification status ENGINE_CHECKED / HUMAN_APPROVED requires engine analysis of the very
    same FEN, and the engine score must fall in the band of the reference verdict:
        EQUAL         |score| <= 50 centipawns
        WHITE_BETTER  score >= +120 or White mates
        BLACK_BETTER  score <= -120 or Black mates
    scores between the bands are "unclear" and rejected. The shallower search recorded by the
    analysis must fall in the same band, so an evaluation that flips with depth is rejected too.
  * every reference line has been engine-checked at its END position (analyze_positions.mjs
    --check-lines) and that end score is in the band of the reference verdict, so an accepted
    line never "proves" a different evaluation than the one it supports
  * the first move of every reference line must be one of the engine's MultiPV first moves
    (a warning only: humans may accept a sound alternative the engine did not list)

Nothing is written when a check fails. Generated migrations insert with ON CONFLICT DO NOTHING
and only touch rows they created themselves, so they never overwrite existing data.

Usage (from the repository root):
  pip install chess==1.11.2
  python3 tools/dataset/build_dataset.py --check
  python3 tools/dataset/build_dataset.py --sql backend/src/main/resources/db/migration --version 11
  python3 tools/dataset/build_dataset.py --import-json /tmp/import.json   # for POST /api/admin/positions/import
"""
import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

try:
    import chess
except ImportError:  # pragma: no cover - explained to the user instead of a stack trace
    sys.exit("python-chess is required: pip install chess==1.11.2")

HERE = Path(__file__).resolve().parent
VERDICTS = {"WHITE_BETTER", "EQUAL", "BLACK_BETTER"}
DIFFICULTIES = {"EASY", "INTERMEDIATE", "ADVANCED"}
PHASES = {"OPENING", "MIDDLEGAME", "ENDGAME"}
CATEGORIES = {"Tactical", "Positional", "Defensive", "Technical"}
STATUSES = {"UNVERIFIED", "ENGINE_CHECKED", "HUMAN_APPROVED"}
EQUAL_MAX_CP = 50
DECISIVE_MIN_CP = 120
MIGRATION_NAME = re.compile(r"V(\d+)__.+\.sql$")


def engine_band(score_cp, mate):
    """Verdict implied by an engine score from White's point of view, or 'UNCLEAR'."""
    if mate is not None:
        return "WHITE_BETTER" if mate > 0 else "BLACK_BETTER"
    if score_cp is None:
        return "UNCLEAR"
    if abs(score_cp) <= EQUAL_MAX_CP:
        return "EQUAL"
    if score_cp >= DECISIVE_MIN_CP:
        return "WHITE_BETTER"
    if score_cp <= -DECISIVE_MIN_CP:
        return "BLACK_BETTER"
    return "UNCLEAR"


def fen_key(fen):
    """Positions are duplicates when placement, side to move, castling and en passant agree."""
    return " ".join(fen.split()[:4])


def parse_line(board, moves):
    """Returns [(uci, san)] for a list of SAN or UCI moves, or raises ValueError naming the move."""
    b = board.copy()
    result = []
    for i, text in enumerate(moves):
        move = None
        try:
            move = chess.Move.from_uci(text.lower())
            if move not in b.legal_moves:
                move = None
        except ValueError:
            move = None
        if move is None:
            try:
                move = b.parse_san(text)
            except ValueError:
                raise ValueError(f"move {i + 1} ('{text}') is not legal")
        result.append((move.uci(), b.san(move)))
        b.push(move)
    return result


def validate(positions, analysis):
    """Returns (normalized_positions, errors, warnings)."""
    errors, warnings, out = [], [], []
    results = analysis.get("results", {}) if analysis else {}
    seen_ids, seen_fens = set(), {}
    for n, p in enumerate(positions, start=1):
        pid = p.get("id") or f"#{n}"
        def err(msg):
            errors.append(f"{pid}: {msg}")

        if pid in seen_ids:
            err("duplicate id")
        seen_ids.add(pid)

        try:
            board = chess.Board(p.get("fen", ""))
            if not board.is_valid():
                raise ValueError(str(board.status()))
            if board.is_game_over():
                raise ValueError("the game is already over in this position")
        except ValueError as e:
            err(f"invalid FEN ({e})")
            continue
        fen = board.fen()
        key = fen_key(fen)
        if key in seen_fens:
            err(f"same position as {seen_fens[key]}")
        seen_fens[key] = pid

        verdict = p.get("verdict")
        if verdict not in VERDICTS:
            err(f"verdict must be one of {sorted(VERDICTS)}")
        if p.get("difficulty") not in DIFFICULTIES:
            err(f"difficulty must be one of {sorted(DIFFICULTIES)}")
        if p.get("game_phase") not in PHASES:
            err(f"game_phase must be one of {sorted(PHASES)}")
        cats = p.get("categories") or []
        if not cats:
            err("at least one category is required")
        for c in cats:
            if c not in CATEGORIES:
                err(f"unknown category '{c}'")
        explanation = (p.get("explanation") or "").strip()
        if len(explanation) < 40:
            err("explanation is missing or too short (40 characters minimum)")
        source = p.get("source") or {}
        if not (source.get("name") or "").strip():
            err("source.name is required")
        if not (source.get("license") or "").strip():
            err("source.license is required")

        lines = []
        raw_lines = p.get("reference_lines") or []
        if not raw_lines:
            err("at least one reference line is required")
        seen_lines = set()
        for i, line in enumerate(raw_lines, start=1):
            try:
                parsed = parse_line(board, line.get("moves") or [])
            except ValueError as e:
                err(f"reference line {i}: {e}")
                continue
            if not parsed:
                err(f"reference line {i} is empty")
                continue
            ucis = tuple(m[0] for m in parsed)
            if ucis in seen_lines:
                err(f"reference line {i} duplicates an earlier line")
            seen_lines.add(ucis)
            lines.append({"moves": parsed, "comment": (line.get("comment") or "").strip() or None})

        verification = p.get("verification") or {}
        status = verification.get("status", "UNVERIFIED")
        if status not in STATUSES:
            err(f"verification.status must be one of {sorted(STATUSES)}")
        engine = None
        if status in ("ENGINE_CHECKED", "HUMAN_APPROVED"):
            r = results.get(pid)
            if not r:
                err(f"{status} requires engine analysis for this id (run analyze_positions.mjs)")
            elif fen_key(chess.Board(r["fen"]).fen()) != key:
                err("engine analysis was made for a different FEN: analyse again")
            else:
                best = r["lines"][0]
                band = engine_band(best.get("scoreCpWhite"), best.get("mateWhite"))
                if band != verdict:
                    err(f"engine score {describe(best)} is in band {band}, not {verdict}")
                shallow = r.get("shallow")
                if shallow and engine_band(shallow.get("scoreCpWhite"), shallow.get("mateWhite")) != band:
                    err(f"engine verdict is not stable: depth {shallow['depth']} gives {describe(shallow)}")
                checks = {tuple(c["moves"]): c for c in (analysis.get("lineChecks") or {}).get(pid, [])}
                for i, line in enumerate(lines, start=1):
                    check = checks.get(tuple(m[0] for m in line["moves"]))
                    if check is None:
                        err(f"reference line {i} has no engine check of its end position (run --check-lines)")
                        continue
                    end_band = engine_band(check.get("scoreCpWhite"), check.get("mateWhite"))
                    if end_band != verdict:
                        err(f"reference line {i} ends in a position scored {describe(check)} (band {end_band}), "
                            f"not {verdict}")
                firsts = {ln["pv"][0] for ln in r["lines"] if ln.get("pv")}
                for i, line in enumerate(lines, start=1):
                    if line["moves"][0][0] not in firsts:
                        warnings.append(f"{pid}: reference line {i} starts with {line['moves'][0][1]}, "
                                        "which is not among the engine's MultiPV first moves")
                engine = {
                    "name": analysis.get("engine"),
                    "depth": best["depth"],
                    "eval_cp": best.get("scoreCpWhite"),
                    "mate": best.get("mateWhite"),
                    "pv": " ".join(best["pv"]),
                    "settings": analysis.get("settings"),
                }

        out.append({
            "id": pid, "fen": fen, "verdict": verdict, "difficulty": p.get("difficulty"),
            "game_phase": p.get("game_phase"), "categories": cats, "explanation": explanation,
            "lines": lines, "source": source, "status": status,
            "notes": (verification.get("notes") or "").strip() or None, "engine": engine,
        })
    return out, errors, warnings


def describe(line):
    if line.get("checkmate"):
        return "checkmate"
    if line.get("mateWhite") is not None:
        return f"mate {line['mateWhite']}"
    return f"{line['scoreCpWhite'] / 100:+.2f}"


def sql(value):
    if value is None:
        return "NULL"
    if isinstance(value, int):
        return str(value)
    return "'" + str(value).replace("'", "''") + "'"


def source_tag(p):
    """Value of positions.source: identifies rows created by this dataset."""
    return f"ChessSense curated dataset v1: {p['source']['name']}"


def to_sql(positions):
    out = [
        "-- Generated by tools/dataset/build_dataset.py from tools/dataset/positions.json",
        "-- and tools/dataset/engine-analysis.json. Do not edit: change the inputs and add a new migration.",
        "-- Idempotent and non-destructive: existing positions (same FEN) are left untouched, and",
        "-- categories and lines are only added to rows that this script created (matched by source).",
        "",
    ]
    for p in positions:
        e = p["engine"] or {}
        fen, tag = sql(p["fen"]), sql(source_tag(p))
        notes = p["notes"]
        if e:
            settings = e.get("settings") or {}
            extra = (f"Engine: {e['name']}, depth {e['depth']}, MultiPV {settings.get('multipv')}, "
                     f"{settings.get('threads')} thread, {settings.get('hashMb')} MB hash.")
            notes = f"{notes} {extra}" if notes else extra
        out.append(f"-- {p['id']}")
        out.append(
            "INSERT INTO positions (fen, difficulty, game_phase, correct_verdict, explanation, source, "
            "source_url, license, verification_status, verification_notes, engine_name, engine_depth, "
            "engine_eval_cp, engine_mate, engine_pv) VALUES ("
            + ", ".join([fen, sql(p["difficulty"]), sql(p["game_phase"]), sql(p["verdict"]),
                         sql(p["explanation"]), tag, sql(p["source"].get("url")), sql(p["source"]["license"]),
                         sql(p["status"]), sql(notes), sql(e.get("name")), sql(e.get("depth")),
                         sql(e.get("eval_cp")), sql(e.get("mate")), sql(e.get("pv"))])
            + ") ON CONFLICT (fen) DO NOTHING;")
        names = ", ".join(sql(c) for c in p["categories"])
        out.append(
            "INSERT INTO position_categories (position_id, category_id) SELECT p.id, c.id FROM positions p "
            f"JOIN categories c ON c.name IN ({names}) WHERE p.fen = {fen} AND p.source = {tag} "
            "ON CONFLICT DO NOTHING;")
        for i, line in enumerate(p["lines"]):
            out.append(
                "INSERT INTO position_reference_lines (position_id, line_index, comment) "
                f"SELECT p.id, {i}, {sql(line['comment'])} FROM positions p WHERE p.fen = {fen} AND p.source = {tag} "
                "ON CONFLICT (position_id, line_index) DO NOTHING;")
            values = ", ".join(f"({ply}, {sql(u)}, {sql(s)})" for ply, (u, s) in enumerate(line["moves"]))
            out.append(
                "INSERT INTO position_reference_moves (reference_line_id, ply_index, uci_move, san_move) "
                "SELECT l.id, v.ply, v.uci, v.san FROM position_reference_lines l "
                "JOIN positions p ON p.id = l.position_id "
                f"CROSS JOIN (VALUES {values}) AS v(ply, uci, san) "
                f"WHERE p.fen = {fen} AND p.source = {tag} AND l.line_index = {i} "
                "ON CONFLICT (reference_line_id, ply_index) DO NOTHING;")
        out.append("")
    return "\n".join(out)


def to_import(positions):
    """Payload for POST /api/admin/positions/import."""
    items = []
    for p in positions:
        e = p["engine"] or {}
        items.append({
            "fen": p["fen"], "difficulty": p["difficulty"], "gamePhase": p["game_phase"],
            "correctVerdict": p["verdict"], "explanation": p["explanation"], "categories": p["categories"],
            "referenceLines": [{"moves": [u for u, _ in l["moves"]], "comment": l["comment"]} for l in p["lines"]],
            "provenance": {
                "source": source_tag(p), "sourceUrl": p["source"].get("url"), "license": p["source"]["license"],
                "verificationStatus": p["status"], "verificationNotes": p["notes"],
                "engineName": e.get("name"), "engineDepth": e.get("depth"), "engineEvalCp": e.get("eval_cp"),
                "engineMate": e.get("mate"), "enginePv": e.get("pv"),
            },
        })
    return {"positions": items}


def summary(positions):
    lines = [f"{len(positions)} positions OK"]
    for label, key in (("verdict", "verdict"), ("difficulty", "difficulty"), ("game phase", "game_phase"),
                       ("verification", "status")):
        counts = Counter(p[key] for p in positions)
        lines.append(f"  {label}: " + ", ".join(f"{k}={v}" for k, v in sorted(counts.items())))
    cats = Counter(c for p in positions for c in p["categories"])
    lines.append("  categories: " + ", ".join(f"{k}={v}" for k, v in sorted(cats.items())))
    lines.append(f"  reference lines: {sum(len(p['lines']) for p in positions)}")
    return "\n".join(lines)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--positions", default=str(HERE / "positions.json"))
    ap.add_argument("--analysis", default=str(HERE / "engine-analysis.json"))
    ap.add_argument("--check", action="store_true", help="validate and report only")
    ap.add_argument("--sql", metavar="MIGRATION_DIR", help="write a Flyway migration into this folder")
    ap.add_argument("--version", type=int, help="Flyway version of the migration (must be new)")
    ap.add_argument("--name", default="seed_curated_positions")
    ap.add_argument("--import-json", metavar="FILE", help="write a POST /api/admin/positions/import body")
    args = ap.parse_args(argv)

    positions = json.loads(Path(args.positions).read_text(encoding="utf-8"))
    analysis_path = Path(args.analysis)
    analysis = json.loads(analysis_path.read_text(encoding="utf-8")) if analysis_path.exists() else None
    normalized, errors, warnings = validate(positions, analysis)
    for w in warnings:
        print(f"warning: {w}", file=sys.stderr)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        print(f"\n{len(errors)} problem(s) found. Nothing written.", file=sys.stderr)
        return 1
    print(summary(normalized))
    if args.check:
        return 0

    if args.sql:
        if args.version is None:
            print("--version is required with --sql (check the existing migrations first)", file=sys.stderr)
            return 1
        folder = Path(args.sql)
        existing = [int(m.group(1)) for f in folder.glob("V*__*.sql") if (m := MIGRATION_NAME.match(f.name))]
        if existing and args.version <= max(existing):
            print(f"V{args.version} is not newer than the latest migration V{max(existing)}: Flyway history "
                  "must not be rewritten. Use a higher --version.", file=sys.stderr)
            return 1
        target = folder / f"V{args.version}__{args.name}.sql"
        target.write_text(to_sql(normalized), encoding="utf-8")
        print(f"Wrote {target}")
    if args.import_json:
        Path(args.import_json).write_text(json.dumps(to_import(normalized), indent=1), encoding="utf-8")
        print(f"Wrote {args.import_json}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
