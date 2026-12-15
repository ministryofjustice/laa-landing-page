import os
import re
import subprocess
import tempfile
import textwrap
import unittest
from pathlib import Path


WORKFLOW = Path(__file__).resolve().parents[1] / "workflows/zap-active-playwright.yml"


def step_text(name):
    workflow = WORKFLOW.read_text()
    match = re.search(
        rf"(?ms)^      - name: {re.escape(name)}\n(.*?)(?=^      - name: |\Z)",
        workflow,
    )
    if not match:
        raise AssertionError(f"Workflow step not found: {name}")
    return match.group(1)


class ZapActiveWorkflowTest(unittest.TestCase):
    def resolve(self, event, target="", schedule="", ref_type="branch", sha="abc123"):
        step = step_text("Resolve scan target")
        script = textwrap.dedent(step.split("        run: |\n", 1)[1])
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory)
            gh = path / "gh"
            gh.write_text("#!/bin/sh\nprintf '%s\\n' v1.2.3\n")
            gh.chmod(0o755)
            output = path / "output"
            env = {
                **os.environ,
                "PATH": f"{path}{os.pathsep}{os.environ['PATH']}",
                "GITHUB_OUTPUT": str(output),
                "GITHUB_REPOSITORY": "example/repo",
                "GITHUB_SHA": sha,
                "EVENT_NAME": event,
                "SCHEDULE": schedule,
                "MANUAL_TARGET": target,
                "REF_TYPE": ref_type,
            }
            result = subprocess.run(
                ["bash", "-e", "-c", script],
                env=env,
                capture_output=True,
                text=True,
                check=False,
            )
            values = dict(line.split("=", 1) for line in output.read_text().splitlines()) if output.exists() else {}
            return result, values

    def test_scheduled_and_manual_environment_targets(self):
        cases = [
            ("schedule", "", "0 8 * * 1-5", "DEV", "main"),
            ("schedule", "", "0 3 * 1-3,11-12 1-5", "PROD", "v1.2.3"),
            ("workflow_dispatch", "dev", "", "DEV", "main"),
            ("workflow_dispatch", "prod", "", "PROD", "v1.2.3"),
        ]
        for event, target, schedule, expected_target, expected_ref in cases:
            with self.subTest(event=event, target=target, schedule=schedule):
                result, values = self.resolve(event, target, schedule)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(values, {"target": expected_target, "app_ref": expected_ref})

    def test_manual_branch_uses_workflow_commit(self):
        result, values = self.resolve("workflow_dispatch", "branch", sha="abc123")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(values, {"target": "BRANCH", "app_ref": "abc123"})

    def test_branch_scan_rejects_non_branch_or_missing_commit(self):
        for ref_type, sha in [("tag", "abc123"), ("branch", "")]:
            with self.subTest(ref_type=ref_type, sha=sha):
                result, values = self.resolve("workflow_dispatch", "branch", ref_type=ref_type, sha=sha)
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(values, {})

    def test_slack_steps_only_run_on_schedule(self):
        for name in ("Prepare Slack summary", "Post active scan summary to Slack"):
            with self.subTest(step=name):
                self.assertRegex(step_text(name), r"if: .*github\.event_name == 'schedule'")


if __name__ == "__main__":
    unittest.main()
