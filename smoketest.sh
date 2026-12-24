#!/bin/bash
# Runs the check in SmokeTest.java on a real server for each given Minecraft version (all at
# once): first /stop, then the same world again, closed with SIGINT like a server app's Stop
# button does. Usage: ./smoketest.sh 26.3 1.21.11 ...   Logs in run/VERSION/logs/.
cd "$(dirname "$0")"
port=25600
for v in "$@"; do
  mkdir -p "run/$v"
  rm -rf "run/$v/world" "run/$v/logs" "run/$v"/smoketest-*.txt
  echo "eula=true" > "run/$v/eula.txt"
  printf 'server-port=%s\nlevel-type=minecraft\\:flat\nonline-mode=false\nview-distance=5\nsimulation-distance=4\npause-when-empty-seconds=2\nmanagement-server-enabled=false\n' \
    $((port++)) > "run/$v/server.properties"
done
tasks=("${@/#/:}")
tasks=("${tasks[@]/%/:runServer}")
status=0

part() {
  timeout "${SMOKE_TIMEOUT:-300}" ./gradlew "${tasks[@]}" "-Psmoketest=$1" --parallel --continue -q > "run/$1.log" 2>&1 < /dev/null &
  gradle=$!
  declare -A closed
  while kill -0 $gradle 2>/dev/null; do
    sleep 1
    [ "$1" = second ] || continue
    for v in "$@"; do
      [ -z "${closed[$v]}" ] && grep -qs READY "run/$v/smoketest-second.txt" || continue
      closed[$v]=1
      for pid in $(pgrep java); do
        [ "$(readlink "/proc/$pid/cwd")" = "$PWD/run/$v" ] && kill -INT "$pid"
      done
    done
  done
  for v in "${@:2}"; do
    result=$(cat "run/$v/smoketest-$1.txt" 2>/dev/null)
    if [ "$result" = OK ]; then
      echo "PASS $v $1"
    else
      echo "FAIL $v $1: ${result:-no result} (run/$v/logs/latest.log, run/$1.log)"
      status=1
    fi
  done
}

part first "$@"
part second "$@"
exit $status
