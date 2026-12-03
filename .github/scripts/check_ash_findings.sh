#!/usr/bin/env bash
set -euo pipefail

results_json="$1"
ash_result="$2"
rc=0

if [ "$ash_result" != "success" ]; then
  echo "::error::ASH job did not succeed: $ash_result"
  rc=1
fi

if [ ! -f "$results_json" ]; then
  echo "::error::ASH did not produce $results_json."
  exit 1
fi

if ! jq -e '.metadata.summary_stats.actionable | type == "number" and . >= 0 and . == floor' "$results_json" > /dev/null; then
  echo "::error::ASH results have a missing or invalid actionable findings count."
  exit 1
fi

actionable=$(jq -r '.metadata.summary_stats.actionable' "$results_json")
total=$(jq -r '.metadata.summary_stats.total // 0' "$results_json")

echo "Findings by severity (after suppressions):"
jq -r '(.metadata.summary_stats.severity_counts // {})
       | to_entries[] | "  \(.key): \(.value)"' "$results_json"
echo "Total findings: $total"
echo "Actionable findings (at or above configured threshold): $actionable"

# Disabled scanners can report MISSING; enabled scanners must pass.
broken=$(jq -r --argjson req '["checkov","grype","opengrep","syft"]' '
          [ (.scanner_results // {}) as $s
            | ($req[] as $k | ($s[$k].status // "ABSENT") as $st
               | select($st != "PASSED") | "\($k) (\($st))"),
              ($s | to_entries[]
               | select(.value.status == "ERROR" and ((.key as $k | $req | index($k)) | not))
               | "\(.key) (ERROR)") ] | join(", ")' "$results_json")

if [ "$actionable" -gt 0 ]; then
  echo "::error::ASH reported $actionable actionable finding(s) at or above the configured severity threshold."
  echo "Scanners with actionable findings:"
  jq -r '.scanner_results // {}
         | to_entries[]
         | select((.value.actionable_finding_count // 0) > 0)
         | "  \(.key): \(.value.actionable_finding_count)"' "$results_json"
  rc=1
fi

if [ -n "$broken" ]; then
  echo "::error::ASH scanner(s) did not run cleanly: $broken"
  rc=1
fi

if [ "$rc" -eq 0 ]; then
  echo "No actionable ASH findings; all enabled scanners executed."
fi

exit "$rc"
