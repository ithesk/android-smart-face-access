#!/bin/bash
set -eu
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
exec .local/gradle-8.9/bin/gradle "$@"
