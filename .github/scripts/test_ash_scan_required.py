from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from ash_scan_required import scan_required


class AshScanRequiredTest(unittest.TestCase):
    def test_markdown_only_changes_are_skipped(self):
        self.assertFalse(scan_required([b"README.md", b"docs/design.md"]))

    def test_mixed_and_empty_changes_are_scanned(self):
        for paths in ([], [b"README.md", b"src/App.java"], [b"docs/README.MD"]):
            with self.subTest(paths=paths):
                self.assertTrue(scan_required(paths))

    def test_rename_from_code_to_markdown_is_scanned(self):
        script = Path(__file__).with_name("ash_scan_required.py")
        with tempfile.TemporaryDirectory() as directory:
            repo = Path(directory)
            subprocess.run(["git", "init", "-q"], cwd=repo, check=True)
            subprocess.run(["git", "config", "user.name", "Test"], cwd=repo, check=True)
            subprocess.run(["git", "config", "user.email", "test@example.invalid"], cwd=repo, check=True)
            (repo / "Example.java").write_text("class Example {}\n", encoding="utf-8")
            subprocess.run(["git", "add", "."], cwd=repo, check=True)
            subprocess.run(["git", "commit", "-qm", "base"], cwd=repo, check=True)
            base = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=repo, text=True).strip()
            (repo / "Example.java").rename(repo / "README.md")
            subprocess.run(["git", "add", "-A"], cwd=repo, check=True)
            subprocess.run(["git", "commit", "-qm", "rename"], cwd=repo, check=True)
            result = subprocess.run(
                [sys.executable, str(script), base],
                cwd=repo,
                stdout=subprocess.PIPE,
                text=True,
                check=True,
            )
            self.assertEqual(result.stdout.strip(), "true")


if __name__ == "__main__":
    unittest.main()
