#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
# Local Android SDK/JDK are required. Service configuration is optional for local use.
# Leave USE_LOCAL_FFMPEG_DECODER unset/false to use upstream's bundled decoder.
exec ./gradlew :app:assembleFullDebug -PtestAbi="${COLOSSUS_ABI:-arm64-v8a}" "$@"
