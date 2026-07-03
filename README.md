# Test Engine Lab: Android / Gradle unit tests (JUnit XML import)

A hands-on lab that takes a Gradle project's **JVM unit tests**, has Gradle write
a standard **JUnit XML** report, and imports it into **Buildkite Test Engine**
with a single `curl`. By the end you'll have real test analytics — timings,
pass/fail history, and flaky-test detection — flowing into a Test Engine suite.

> **Scope:** this demo covers the Android **unit-test** path (plain JVM tests, run
> by Gradle's `test` / `testDebugUnitTest` task). It runs in a lightweight
> Gradle/JDK image with **no Android SDK and no emulator**. Real **instrumented /
> UI tests** (`androidTest`, Espresso) need an emulator or device and the Android
> SDK on a specialised agent — see [Instrumented tests](#instrumented-tests-note)
> at the bottom. The Test Engine import mechanics are identical for both.

**Time:** ~15 minutes · **Level:** beginner · **Agent:** any Linux agent with Docker (`queue: aws`)

---

## What's in this repo

```
te-android-demo/
├── build.gradle.kts              # java-library + JUnit 5; `test` emits JUnit XML
├── settings.gradle.kts
├── src/main/java/com/buildkite/demo/Calculator.java   # trivial code under test
├── src/test/java/com/buildkite/demo/
│   ├── CalculatorTest.java       # 4 passing tests
│   └── FlakyTest.java            # opt-in flaky test for the stretch lab
└── .buildkite/
    ├── pipeline.yml              # runs gradle test in gradle:8-jdk17, then uploads
    └── steps/run.sh              # ← the JUnit + curl-upload wiring lives here
```

Nothing in `src/` knows about Test Engine. Gradle already writes JUnit XML to
`build/test-results/test/*.xml`; the integration is just uploading it. From
`.buildkite/steps/run.sh`:

```sh
gradle --no-daemon test          # writes build/test-results/test/*.xml
# ...then for each report file:
curl -X POST \
  -H "Authorization: Token token=\"$ANDROID_ANALYTICS_TOKEN\"" \
  -F "data=@$report" -F "format=junit" \
  -F "run_env[CI]=buildkite" -F "run_env[key]=$BUILDKITE_BUILD_ID" \
  ...run_env fields... \
  https://analytics-api.buildkite.com/v1/uploads
```

---

## The JUnit import path in one paragraph

Test Engine accepts results from a **native collector** or from an **import** of
JUnit XML / JSON. Android *could* use the native
[`test-collector-android`](https://github.com/buildkite/test-collector-android)
Gradle plugin, but the most portable approach — and the one this lab teaches — is
the import: `POST` a `multipart/form-data` request to
`https://analytics-api.buildkite.com/v1/uploads` with `format=junit`, the report
as `data=@file.xml`, an `Authorization: Token token="…"` header holding the **test
suite API token**, and `run_env[...]` fields that attach results to a specific
Buildkite build. The two **mandatory** `<testcase>` attributes are `classname`
and `name` — Gradle's JUnit XML already includes both. (JUnit import carries no
span data; for that use the native collector or JSON import.)

---

## Lab steps

### 1. Create a Test Engine suite and grab its token

1. In Buildkite (**org: `tam-sandbox`**), go to **Test Engine → New suite**.
2. Name it `android-demo`. For framework, choose **Other / JUnit** (or **Android**).
3. Copy the **API token** — this is the value of your `ANDROID_ANALYTICS_TOKEN`
   secret below.

### 2. Make the token available to the pipeline (as a Buildkite secret)

The token is stored encrypted in the cluster and pulled at job start — never
committed, never a plain env var.

1. Create a cluster secret. Its key **cannot** start with `BUILDKITE`/`BK`, so we
   call it `ANDROID_ANALYTICS_TOKEN`:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" \
     -X POST "https://api.buildkite.com/v2/organizations/tam-sandbox/clusters/<CLUSTER_ID>/secrets" \
     -H "Content-Type: application/json" \
     -d '{
       "key": "ANDROID_ANALYTICS_TOKEN",
       "value": "<the suite api_token from step 1>",
       "policy": "- pipeline_slug: te-android-demo"
     }'
   ```
   (Or create it in the UI: **Cluster → Secrets → New secret**.)

2. The pipeline declares `secrets: [ANDROID_ANALYTICS_TOKEN]` and the docker plugin
   re-exports it into the container via `environment:`. `.buildkite/steps/run.sh`
   reads it and puts it in the `Authorization` header.

   > ⚠️ **Gotcha — `$` vs `$$`.** `buildkite-agent pipeline upload` interpolates
   > `$VARIABLE` at **upload time**, *before* the secret is injected at runtime. If
   > you inline the curl in `pipeline.yml`, `$ANDROID_ANALYTICS_TOKEN` would expand
   > to an empty string and silently upload nothing — you must escape it as
   > `$$ANDROID_ANALYTICS_TOKEN`. **This repo sidesteps that** by putting the
   > command in a committed script (`.buildkite/steps/run.sh`); script file
   > contents aren't interpolated at upload time, so plain single-`$` is safe.

### 3. Push this repo and create the pipeline

```sh
# from inside te-android-demo/
git init && git add . && git commit -m "Android/Gradle unit tests + Test Engine demo"
git remote add origin git@github.com:buildkite-TAMs/te-android-demo.git
git push -u origin main
```

Create a pipeline (org `tam-sandbox`) pointing at the repo; `.buildkite/pipeline.yml`
is picked up automatically.

### 4. Run a build

Trigger a build on `main`. Watch the `:android: Gradle unit tests → Test Engine`
step:

```
--- :gradle: Running JVM unit tests
> Task :test
CalculatorTest > adds() PASSED
...
BUILD SUCCESSFUL
--- :buildkite: Uploading JUnit XML to Test Engine
Uploading build/test-results/test/TEST-com.buildkite.demo.CalculatorTest.xml
--- :white_check_mark: Upload complete
```

### ✅ Checkpoint

- The build is **green** (4 tests pass).
- In **Test Engine → android-demo** you see a **run** for this build, with all 4
  tests, their durations, and the branch/commit/build attached.

If the run appears but has no branch/commit, the `run_env[...]` fields aren't
reaching the API — check `propagate-environment: true` so the `BUILDKITE_*` CI
vars exist inside the container.

---

## Stretch lab: flaky-test detection

Test Engine spots tests that pass and fail without code changes.

1. Turn on the flaky test with an env var on the pipeline (or the build):

   ```
   RUN_FLAKY_LAB=true
   ```

   `FlakyTest.sometimesPassesSometimesFails` fails ~30% of the time on purpose.
   (Gradle runs with `ignoreFailures = true` so a failing run still uploads.)

2. Trigger the build **6–10 times** on `main`. Some pass, some fail.

3. Open **Test Engine → android-demo → Flaky tests**. After a few mixed runs the
   test is flagged **flaky**, with its reliability percentage and run history.

### 🎯 Stretch challenge

Add **upload-level custom tags** to slice results in Test Engine. In
`.buildkite/steps/run.sh`, add extra `-F` fields to the curl:

```sh
  -F "tags[team]=mobile" \
  -F "tags[platform]=android" \
```

Re-run and confirm you can filter by those tags in Test Engine.

---

## Instrumented tests note

This lab intentionally stops at **JVM unit tests** because they run anywhere with
just a JDK. **Instrumented / UI tests** (Espresso, `connectedAndroidTest`) execute
on a real device or emulator and require:

- the Android SDK + build tools,
- an emulator (AVD) or a connected device / device farm, and
- a specialised agent (an Android-tooling image, or macOS/Linux with hardware
  acceleration).

Once those tests run and produce JUnit XML (or you use the native
`test-collector-android` instrumented collector), the Test Engine upload is
exactly the same `curl … format=junit …` call shown here.

---

## What you learned

- Gradle already emits JUnit XML — importing to Test Engine is **one curl per
  report file**, no test rewrite and no native plugin required.
- Results are attributed to a build via the `run_env[...]` fields, which is why
  `propagate-environment` matters when running inside Docker.
- Flaky detection needs **multiple runs** of the same test to build history.

**Talking point for customers:** mobile teams often have a mature Gradle test
suite already. You don't need to touch it — Test Engine can ingest the JUnit XML
Gradle already produces, giving flaky detection and timing analytics on day one,
with the option to adopt the richer native Android collector later.
