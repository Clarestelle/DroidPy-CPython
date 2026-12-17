#!/usr/bin/env bash
set -euo pipefail

readonly PYTHON_VERSION="3.14.11"
readonly ARCHIVE_NAME="python-${PYTHON_VERSION}-aarch64-linux-android.tar.gz"
readonly ARCHIVE_URL="https://www.python.org/ftp/python/${PYTHON_VERSION}/${ARCHIVE_NAME}"
readonly EXPECTED_SHA256="7d4ee7897a964d7045a4f0938d19491583a5e747165d69ad25dfa038189e8ab4"
readonly WORK_DIR="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/droidpy-official-cpython-${PYTHON_VERSION}"
readonly ARCHIVE="${WORK_DIR}/${ARCHIVE_NAME}"
readonly PREFIX="${WORK_DIR}/prefix"

command -v curl >/dev/null
command -v sha256sum >/dev/null
command -v tar >/dev/null
command -v readelf >/dev/null

rm -rf "${WORK_DIR}"
mkdir -p "${WORK_DIR}"

echo "Downloading pinned official CPython Android ARM64 package: ${PYTHON_VERSION}"
curl --fail --location --retry 3 --retry-delay 2 "${ARCHIVE_URL}" --output "${ARCHIVE}"

echo "${EXPECTED_SHA256}  ${ARCHIVE}" | sha256sum --check -

tar -tzf "${ARCHIVE}" | sed -e 's#^\./##' -e '/^$/d' > "${WORK_DIR}/archive-members.txt"
if ! grep -Eq '^prefix/lib/libpython3\.14\.so(\.[0-9.]+)?$' "${WORK_DIR}/archive-members.txt"; then
  echo "::error::Official Android package is missing libpython3.14.so"
  exit 1
fi
for required in \
  "prefix/lib/python3.14/os.py" \
  "prefix/lib/python3.14/encodings/__init__.py" \
  "prefix/lib/python3.14/sysconfig/__init__.py"; do
  if ! grep -Fqx "${required}" "${WORK_DIR}/archive-members.txt"; then
    echo "::error::Official Android package is missing ${required}"
    exit 1
  fi
done

# Reject absolute paths and parent traversal before extraction.
while IFS= read -r member; do
  case "${member}" in
    /*|..|../*|*/../*|*/..)
      echo "::error::Unsafe path in pinned CPython archive: ${member}"
      exit 1
      ;;
  esac
  case "${member}" in
    prefix|prefix/*|README.md|android.py|android-env.sh|testbed|testbed/*) ;;
    *)
      echo "::error::Unexpected top-level path in CPython archive: ${member}"
      exit 1
      ;;
  esac
done < "${WORK_DIR}/archive-members.txt"

tar --no-same-owner -xzf "${ARCHIVE}" -C "${WORK_DIR}"

LIBPYTHON="$(find "${PREFIX}/lib" -maxdepth 1 -type f -name 'libpython3.14.so*' -print -quit)"
if [[ -z "${LIBPYTHON}" ]]; then
  echo "::error::Extracted CPython prefix does not contain libpython3.14"
  exit 1
fi

if ! readelf -h "${LIBPYTHON}" | grep -q 'AArch64'; then
  echo "::error::libpython3.14 is not an AArch64 ELF library"
  exit 1
fi

NEEDED="$(readelf -d "${LIBPYTHON}" | sed -n 's/.*Shared library: \[\([^]]*\)\].*/\1/p' | sort -u)"
if printf '%s\n' "${NEEDED}" | grep -Eq '^(libc\.so\.6|libm\.so\.6|libpthread\.so\.0|ld-linux-aarch64\.so\.1)$'; then
  echo "::error::CPython Android library unexpectedly depends on glibc"
  printf '%s\n' "${NEEDED}"
  exit 1
fi

python3 - "${WORK_DIR}/official-cpython-android.json" "${EXPECTED_SHA256}" "${LIBPYTHON#${WORK_DIR}/}" "${NEEDED}" <<'PY'
import json
import sys
from pathlib import Path

output, digest, libpython, needed = sys.argv[1:]
manifest = {
    "distribution": "python.org",
    "version": "3.14.11",
    "archive": "python-3.14.11-aarch64-linux-android.tar.gz",
    "sha256": digest,
    "target_triplet": "aarch64-linux-android",
    "android_abi": "arm64-v8a",
    "runtime_model": "embedded-libpython-via-jni",
    "stage": "artifact-preflight-only",
    "production_runtime_enabled": False,
    "libpython": libpython,
    "libpython_needed": [item for item in needed.splitlines() if item],
}
Path(output).write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
print(json.dumps(manifest, indent=2))
PY

echo "Official CPython Android ARM64 artifact integrity and ELF preflight passed."
echo "This verifies the pinned artifact only; it does not claim JNI or on-device runtime compatibility."
