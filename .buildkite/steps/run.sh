#!/usr/bin/env bash
# Run the Gradle unit tests, then upload the JUnit XML reports to Test Engine.
#
# This file is a COMMITTED script, so its contents are NOT interpolated by
# `buildkite-agent pipeline upload`. Plain single-$ variables
# (ANDROID_ANALYTICS_TOKEN, BUILDKITE_* CI vars) are expanded at RUNTIME inside
# the container, where the secret exists.
set -euo pipefail

echo "--- :gradle: Running JVM unit tests"
# `test` writes JUnit XML to build/test-results/test/*.xml. On a real Android
# project this would be `./gradlew testDebugUnitTest`, whose reports land under
# build/test-results/testDebugUnitTest/ — the upload below is otherwise identical.
gradle --no-daemon test

echo "--- :buildkite: Uploading JUnit XML to Test Engine"
if [[ -z "${ANDROID_ANALYTICS_TOKEN:-}" ]]; then
  echo "ANDROID_ANALYTICS_TOKEN is empty — skipping upload."
  echo "Set the ANDROID_ANALYTICS_TOKEN cluster secret to enable the upload."
  exit 0
fi

# Gradle writes one XML file per test class. Upload each; they share the same
# run_env[key] (the build id) so Test Engine groups them into one run.
shopt -s nullglob
reports=(build/test-results/test/*.xml)
if [[ ${#reports[@]} -eq 0 ]]; then
  echo "No JUnit XML reports found under build/test-results/test/ — nothing to upload."
  exit 1
fi

for report in "${reports[@]}"; do
  echo "Uploading $report"
  curl \
    -X POST \
    --fail-with-body \
    -H "Authorization: Token token=\"$ANDROID_ANALYTICS_TOKEN\"" \
    -F "data=@$report" \
    -F "format=junit" \
    -F "run_env[CI]=buildkite" \
    -F "run_env[key]=$BUILDKITE_BUILD_ID" \
    -F "run_env[url]=$BUILDKITE_BUILD_URL" \
    -F "run_env[branch]=$BUILDKITE_BRANCH" \
    -F "run_env[commit_sha]=$BUILDKITE_COMMIT" \
    -F "run_env[number]=$BUILDKITE_BUILD_NUMBER" \
    -F "run_env[job_id]=$BUILDKITE_JOB_ID" \
    -F "run_env[message]=$BUILDKITE_MESSAGE" \
    https://analytics-api.buildkite.com/v1/uploads
  echo ""
done

echo "--- :white_check_mark: Upload complete"
