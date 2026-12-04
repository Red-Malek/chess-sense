"""Tests for build_dataset.py. Run: python3 -m unittest discover tools/dataset"""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_dataset as bd  # noqa: E402

START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"


def position(**over):
    p = {
        "id": "p1", "fen": START, "verdict": "EQUAL", "difficulty": "EASY", "game_phase": "OPENING",
        "categories": ["Positional"], "explanation": "The starting position is balanced for both sides.",
        "reference_lines": [{"moves": ["e4", "e5"]}, {"moves": ["d2d4", "d7d5"], "comment": "Queen pawn"}],
        "source": {"name": "Initial position", "license": "Original compilation"},
        "verification": {"status": "UNVERIFIED"},
    }
    p.update(over)
    return p


def analysis(fen=START, cp=20, mate=None, shallow_cp=None, end_cp=15):
    best = {"multipv": 1, "depth": 20, "scoreCpWhite": cp, "mateWhite": mate, "pv": ["e2e4", "e7e5"]}
    shallow = None if shallow_cp is None else dict(best, depth=12, scoreCpWhite=shallow_cp)
    checks = [{"index": i, "moves": moves, "depth": 18, "scoreCpWhite": end_cp, "mateWhite": None}
              for i, moves in enumerate([["e2e4", "e7e5"], ["d2d4", "d7d5"], ["c2c4"]])]
    return {"engine": "Stockfish test", "settings": {"depth": 20, "multipv": 3, "threads": 1, "hashMb": 64},
            "results": {"p1": {"fen": fen, "lines": [best], "shallow": shallow}},
            "lineChecks": {"p1": checks}}


class BandTest(unittest.TestCase):
    def test_bands(self):
        self.assertEqual(bd.engine_band(0, None), "EQUAL")
        self.assertEqual(bd.engine_band(-50, None), "EQUAL")
        self.assertEqual(bd.engine_band(80, None), "UNCLEAR")
        self.assertEqual(bd.engine_band(120, None), "WHITE_BETTER")
        self.assertEqual(bd.engine_band(-300, None), "BLACK_BETTER")
        self.assertEqual(bd.engine_band(None, -2), "BLACK_BETTER")


class ValidateTest(unittest.TestCase):
    def test_valid_position_is_normalized_to_uci_and_san(self):
        out, errors, _ = bd.validate([position()], None)
        self.assertEqual(errors, [])
        self.assertEqual(out[0]["lines"][0]["moves"], [("e2e4", "e4"), ("e7e5", "e5")])
        self.assertEqual(out[0]["lines"][1]["comment"], "Queen pawn")

    def test_illegal_line_is_reported(self):
        _, errors, _ = bd.validate([position(reference_lines=[{"moves": ["e4", "e4"]}])], None)
        self.assertTrue(any("reference line 1" in e and "move 2" in e for e in errors), errors)

    def test_missing_lines_and_metadata_are_reported(self):
        _, errors, _ = bd.validate([position(reference_lines=[], explanation="short", source={})], None)
        text = "\n".join(errors)
        self.assertIn("at least one reference line", text)
        self.assertIn("explanation", text)
        self.assertIn("source.name", text)
        self.assertIn("source.license", text)

    def test_bad_values_are_reported(self):
        _, errors, _ = bd.validate([position(fen="8/8/8/8/8/8/8/8 w - - 0 1")], None)
        self.assertTrue(any("invalid FEN" in e for e in errors))
        _, errors, _ = bd.validate([position(verdict="MAYBE", categories=["Funny"])], None)
        self.assertTrue(any("verdict" in e for e in errors))
        self.assertTrue(any("unknown category" in e for e in errors))

    def test_duplicates_are_reported(self):
        _, errors, _ = bd.validate([position(), position(id="p2", fen=START.replace(" 0 1", " 4 9"))], None)
        self.assertTrue(any("same position as p1" in e for e in errors), errors)
        _, errors, _ = bd.validate([position(reference_lines=[{"moves": ["e4"]}, {"moves": ["e2e4"]}])], None)
        self.assertTrue(any("duplicates" in e for e in errors), errors)

    def test_engine_checked_needs_matching_consistent_analysis(self):
        checked = position(verification={"status": "ENGINE_CHECKED"})
        _, errors, _ = bd.validate([checked], None)
        self.assertTrue(any("requires engine analysis" in e for e in errors))

        _, errors, _ = bd.validate([checked], analysis(cp=20))
        self.assertEqual(errors, [])

        _, errors, _ = bd.validate([checked], analysis(cp=300))
        self.assertTrue(any("band WHITE_BETTER, not EQUAL" in e for e in errors), errors)

        _, errors, _ = bd.validate([checked], analysis(cp=20, shallow_cp=200))
        self.assertTrue(any("not stable" in e for e in errors), errors)

        _, errors, _ = bd.validate([checked], analysis(cp=20, end_cp=90))
        self.assertTrue(any("reference line 1 ends in a position scored +0.90" in e for e in errors), errors)

        unchecked = analysis()
        unchecked["lineChecks"] = {}
        _, errors, _ = bd.validate([checked], unchecked)
        self.assertTrue(any("no engine check" in e for e in errors), errors)

        other = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
        _, errors, _ = bd.validate([checked], analysis(fen=other))
        self.assertTrue(any("different FEN" in e for e in errors), errors)

    def test_line_outside_engine_choices_is_only_a_warning(self):
        checked = position(verification={"status": "ENGINE_CHECKED"}, reference_lines=[{"moves": ["c4"]}])
        _, errors, warnings = bd.validate([checked], analysis())
        self.assertEqual(errors, [])
        self.assertTrue(any("not among the engine" in w for w in warnings))


class OutputTest(unittest.TestCase):
    def test_sql_is_idempotent_and_only_touches_its_own_rows(self):
        out, _, _ = bd.validate([position(verification={"status": "ENGINE_CHECKED"})], analysis())
        text = bd.to_sql(out)
        self.assertIn("ON CONFLICT (fen) DO NOTHING", text)
        self.assertIn("p.source = 'ChessSense curated dataset v1: Initial position'", text)
        self.assertIn("(0, 'e2e4', 'e4'), (1, 'e7e5', 'e5')", text)
        self.assertNotIn("UPDATE", text.upper().replace("ON CONFLICT", ""))
        self.assertNotIn("DELETE", text.upper())

    def test_import_payload_uses_uci(self):
        out, _, _ = bd.validate([position()], None)
        payload = bd.to_import(out)
        self.assertEqual(payload["positions"][0]["referenceLines"][0]["moves"], ["e2e4", "e7e5"])
        self.assertEqual(payload["positions"][0]["provenance"]["verificationStatus"], "UNVERIFIED")

    def test_refuses_to_rewrite_migration_history(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp = Path(tmp)
            (tmp / "positions.json").write_text(json.dumps([position()]))
            (tmp / "V10__existing.sql").write_text("-- existing")
            args = ["--positions", str(tmp / "positions.json"), "--analysis", str(tmp / "none.json"),
                    "--sql", str(tmp)]
            self.assertEqual(bd.main(args + ["--version", "10"]), 1)
            self.assertEqual(bd.main(args + ["--version", "11"]), 0)
            self.assertTrue((tmp / "V11__seed_curated_positions.sql").exists())


class RepositoryDatasetTest(unittest.TestCase):
    """The committed dataset itself must pass every check."""

    def test_committed_dataset_is_valid(self):
        here = Path(__file__).resolve().parent
        result = subprocess.run([sys.executable, str(here / "build_dataset.py"), "--check"],
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stderr)


if __name__ == "__main__":
    unittest.main()
