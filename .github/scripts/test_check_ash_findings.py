import json
from pathlib import Path
import subprocess
import tempfile
import unittest


SCRIPT = Path(__file__).with_name("check_ash_findings.sh")
SCANNERS = {name: {"status": "PASSED"} for name in ("checkov", "grype", "opengrep", "syft")}


class CheckAshFindingsTest(unittest.TestCase):
    def run_gate(self, data, result="success"):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "results.json"
            if data is not None:
                path.write_text(json.dumps(data), encoding="utf-8")
            return subprocess.run(
                ["bash", str(SCRIPT), str(path), result],
                text=True,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
            )

    def results(self, actionable=0, scanners=None):
        return {
            "metadata": {"summary_stats": {"actionable": actionable, "total": actionable}},
            "scanner_results": SCANNERS if scanners is None else scanners,
        }

    def test_clean_scan_passes(self):
        self.assertEqual(self.run_gate(self.results()).returncode, 0)

    def test_actionable_findings_and_failed_scan_fail(self):
        self.assertNotEqual(self.run_gate(self.results(1)).returncode, 0)
        failed = self.run_gate(self.results(), "failure")
        self.assertNotEqual(failed.returncode, 0)
        self.assertIn("ASH job did not succeed", failed.stdout)

    def test_missing_or_invalid_counts_fail(self):
        for value in (None, "0", -1, 0.5, False):
            with self.subTest(value=value):
                result = self.run_gate(self.results(value))
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("missing or invalid actionable", result.stdout)
        result = self.run_gate({"metadata": {"summary_stats": {}}, "scanner_results": SCANNERS})
        self.assertNotEqual(result.returncode, 0)
        self.assertNotEqual(self.run_gate(None).returncode, 0)

    def test_missing_or_failed_scanner_fails(self):
        missing = dict(SCANNERS)
        del missing["grype"]
        errored = {**SCANNERS, "extra": {"status": "ERROR"}}
        for scanners in (missing, errored):
            with self.subTest(scanners=scanners):
                self.assertNotEqual(self.run_gate(self.results(scanners=scanners)).returncode, 0)


if __name__ == "__main__":
    unittest.main()
