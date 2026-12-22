#!/usr/bin/env bash
# Incremental arm64 debug build for the Unofficial Telegram MCP fork.
set -euo pipefail

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
export PATH="$JAVA_HOME/bin:$PATH"
export CCACHE_DIR="${CCACHE_DIR:-/root/.cache/ccache}"
export CMAKE_BUILD_PARALLEL_LEVEL="${CMAKE_BUILD_PARALLEL_LEVEL:-2}"

START=$(date +%s)
./gradlew :TMessagesProj_App:assembleAfatDebug \
  -Pandroid.injected.build.abi=arm64-v8a \
  -PTGMCP_ARM64_ONLY \
  --build-cache \
  --console=plain "$@"
END=$(date +%s)

APK="TMessagesProj_App/build/intermediates/apk/afat/debug/app.apk"
echo "Build duration: $((END - START))s"
if [ -f "$APK" ]; then
  ls -lh "$APK"
  sha256sum "$APK"
fi
if command -v ccache >/dev/null 2>&1; then
  ccache -s | grep -E 'Hits:|Misses:|Cache size' || true
fi
