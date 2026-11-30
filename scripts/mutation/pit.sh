#!/usr/bin/env bash
# Local, on-demand PIT run. Usage: scripts/mutation/pit.sh [targetClasses] [targetTests]
# Defaults come from the pom (ar.scraper.indices.*). Report: scraper/target/pit-reports/
# Env: JDK24 (compile), JRE21 (minions), PIT_THREADS, PIT_MATRIX (false = stop at first kill, much faster), PIT_TIMEOUT (seconds), PIT_MEM (systemd MemoryMax).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
JDK24="${JDK24:-/home/santiago/openjdk-24_linux-x64_bin/jdk-24}"
JRE21="${JRE21:-/usr/lib/jvm/java-21-openjdk-amd64/bin/java}"
TESTS_DIR="$ROOT/scraper/src/test/java"

# Tests that need Docker or a booted context. A name glob cannot see inheritance,
# so list them by marker (see the pitest comment in scraper/pom.xml).
excluded="$(grep -rlE 'PostgresTestBase|@SpringBootTest|@Testcontainers|@AnalyzeClasses|@WebMvcTest|@DataJdbcTest|@AutoConfigureMockMvc' "$TESTS_DIR" \
  | sed -e "s|^$TESTS_DIR/||" -e 's|\.java$||' -e 's|/|.|g' | paste -sd, -)"

args=(-f "$ROOT/scraper/pom.xml" clean test-compile org.pitest:pitest-maven:mutationCoverage
      "-Dpit.jvm=$JRE21" "-Dpit.excludedTests=$excluded" "-Dpit.threads=${PIT_THREADS:-2}" "-Dpit.fullMatrix=${PIT_MATRIX:-true}")
[[ $# -ge 1 ]] && args+=("-Dpit.targetClasses=$1")
[[ $# -ge 2 ]] && args+=("-Dpit.targetTests=$2")

JAVA_HOME="$JDK24" exec systemd-run --user --scope -q -p "MemoryMax=${PIT_MEM:-6G}" -p MemorySwapMax=0 \
  timeout "${PIT_TIMEOUT:-3600}" mvn "${args[@]}"
