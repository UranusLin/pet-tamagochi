#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"

# 下次開終端機時，還是能用這份專案自己的 PostgreSQL 密碼檔。
if [ -z "${PGPASSFILE:-}" ] && [ -f .pgpass ]; then
    export PGPASSFILE="$PWD/.pgpass"
fi

# 這門課用 JDK 17。在 Mac 已經裝好 17 的情況下，讓 Maven 跟課堂用同一版。
if [ -z "${JAVA_HOME:-}" ] && [ "$(uname -s)" = Darwin ]; then
    if jdk17_home=$(/usr/libexec/java_home -F -v 17 2>/dev/null); then
        export JAVA_HOME="$jdk17_home"
    fi
fi

exec mvn -q compile exec:java
