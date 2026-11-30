#!/usr/bin/env bash
# Local, on-demand mutation testing for Python. Usage: scripts/mutation/mutmut.sh <cli|ml> [mutmut args]
# Default action: `mutmut run`, then `mutmut results`. Pass args to replace `run`
# (e.g. `mutmut.sh cli results`, `mutmut.sh cli show <mutant>`).
#
# It works on a COPY of the needed sources in .mutation/<target>/ (gitignored), because mutmut reads
# its config from the cwd and writes mutants/ there. Nothing is installed globally and the hashed
# CI locks are not used: deps come from `uv run --with`, using the vendored _tools/uv.
# mutmut reports surviving mutants only. It does not record which test kills which mutant.
# Env: MUTMUT_ONLY='["cli/core/env_file.py"]' narrows only_mutate to some files; MUTMUT_MEM (default 4G);
#      MUTMUT_TIMEOUT seconds (default 3600); MUTMUT_CHILDREN workers (default 2).
set -euo pipefail
target="${1:-}"; shift || true
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
case "$target" in
  cli) copy=(cli tests/cli); with=(--with-requirements "$ROOT/cli/requirements.txt") ;;
  ml)  copy=(ml-tests); with=(--with pytest --with numpy --with psycopg2-binary) ;;
  *) echo "usage: $0 <cli|ml> [mutmut args]" >&2; exit 2 ;;
esac
UV="$ROOT/_tools/uv/uv"; [[ -x "$UV" ]] || UV="$(command -v uv)"
WORK="$ROOT/.mutation/$target"
mkdir -p "$WORK"
# Refresh sources but keep mutants/ so `mutmut run` can resume.
for p in "${copy[@]}"; do
  rm -rf "${WORK:?}/${p:?}"; mkdir -p "$WORK/$(dirname "$p")"
  cp -a "$ROOT/$p" "$WORK/$p"
done
if [[ "$target" = ml ]]; then
  # mutmut derives module keys from file paths, but ml-tests import the scripts as top-level modules
  # (conftest puts the resources dir on sys.path). Put them at the work-dir root so both agree.
  cp -a "$ROOT"/scraper/src/main/resources/ml/ml_{embeddings,pipeline,train}.py "$WORK/"
fi
find "$WORK" -name __pycache__ -prune -exec rm -rf {} +
cp "$ROOT/scripts/mutation/mutmut_$target.toml" "$WORK/pyproject.toml"
if [[ -n "${MUTMUT_ONLY:-}" ]]; then sed -i "s|^only_mutate = .*|only_mutate = $MUTMUT_ONLY|" "$WORK/pyproject.toml"; fi

export UV_CACHE_DIR="$ROOT/_tools/uv/cache" UV_PYTHON_INSTALL_DIR="$ROOT/_tools/uv/python"
cd "$WORK"
run() {
  systemd-run --user --scope -q -p "MemoryMax=${MUTMUT_MEM:-4G}" -p MemorySwapMax=0 \
    timeout "${MUTMUT_TIMEOUT:-3600}" "$UV" run --python 3.11 --with "mutmut>=3.8,<4" "${with[@]}" mutmut "$@"
}
if [[ $# -eq 0 ]]; then
  run run --max-children "${MUTMUT_CHILDREN:-2}" || true
  run results
else
  run "$@"
fi
