#!/bin/bash
#
# DesenePlay Gradle wrapper bootstrap script.
# On first run, downloads Gradle 8.5 into ~/.gradle/wrapper/dists and execs it.
#
# Environment requirements:
#   - Java 17+ (JAVA_HOME must point to JDK 17)
#   - Android SDK (ANDROID_HOME or ANDROID_SDK_ROOT)
#   - Android SDK platform 34 + build-tools
#

set -e

GRADLE_VERSION=8.5
GRADLE_DIST_DIR="${HOME}/.gradle/wrapper/dists"
GRADLE_HOME="${GRADLE_DIST_DIR}/gradle-${GRADLE_VERSION}"

if [ ! -x "${GRADLE_HOME}/bin/gradle" ]; then
    echo "Downloading Gradle ${GRADLE_VERSION}..."
    mkdir -p "${GRADLE_DIST_DIR}"
    ZIP="${GRADLE_DIST_DIR}/gradle-${GRADLE_VERSION}-bin.zip"
    # NOTE: the distribution is a .zip — piping it into `tar -xz` fails
    # (zip is not gzip, and tar mis-detects it). Download to a file, then
    # extract with unzip (bsdtar fallback works on Windows 10+).
    curl -fsSL -o "${ZIP}" "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
    if command -v unzip >/dev/null 2>&1; then
        unzip -q -o "${ZIP}" -d "${GRADLE_DIST_DIR}"
    else
        tar -xf "${ZIP}" -C "${GRADLE_DIST_DIR}"
    fi
    rm -f "${ZIP}"
fi

# The zip unpacks to dists/gradle-8.5/bin/gradle — exec that exact path.
exec "${GRADLE_HOME}/bin/gradle" "$@"
