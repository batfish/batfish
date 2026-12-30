#!/bin/bash

set -euo pipefail

if [[ $(bazel version) != *azelisk* ]]; then
  echo "The recommended way to use bazel is to install bazelisk as the bazel command."
fi

if [ "${1-}" = "-d" ]
then
  DEBUG="--jvm_flag=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5009 --jvm_flag=-ea"
else
  DEBUG=
fi


# The launcher is run from bazel-bin, so it needs the runfiles tree that
# .bazelrc otherwise leaves out.
bazel build --build_runfile_links //projects/allinone:allinone_main

# Listen on loopback only. To reach the service from another machine, forward
# its ports over SSH.
./bazel-bin/projects/allinone/allinone_main \
    --jvm_flag=-Xmx12g \
    --jvm_flag=-Dlog4j2.configurationFile=tools/log4j2.yaml \
    ${DEBUG} \
    -runclient false \
    -coordinatorargs "-templatedirs ./questions -workbindhost 127.0.0.1"
