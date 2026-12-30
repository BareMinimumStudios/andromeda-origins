#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
python_bin=python3
if ! "$python_bin" -c 'import tomllib' 2>/dev/null; then
    python_bin=python
fi
"$python_bin" tools/package_source.py --check
"$python_bin" tools/validate_resources.py
bash ./gradlew check build --console=plain "$@"
"$python_bin" tools/package_source.py
