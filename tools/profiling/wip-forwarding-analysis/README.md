# IpRangeSet work: measurement tool and prototype

Not part of the build, and not for merge. These go with the first commit on this branch, which is
the range-set tree itself. Its commit message says what has to change to rebuild it on master.

## FaStats.java

Computes a snapshot's dataplane and measures the forwarding analysis in it: the stored size, the
size of each category of space, and a digest per category of the addresses of every space. Compile
and run it against the profiling runner jar of the build under test:

```
bazel build //tools/profiling:dataplaneRunner_deploy.jar
JAR=bazel-bin/tools/profiling/dataplaneRunner_deploy.jar
javac -cp $JAR -d out tools/profiling/wip-forwarding-analysis/FaStats.java
java -Xmx80g -cp $JAR:out FaStats SNAPSHOT_DIR [flags]
```

Flags:

- `--load`: store and load the dataplane again and report the time and the heap.
- `--fa-time`: construct the forwarding analysis alone, four times.
- `--bdd`: convert every space with one `IpSpaceToBDD`, as `BDDReachabilityAnalysisFactory` does,
  and report the time per category and a digest of the structure of each BDD.
- `--keep DIR`: store under `DIR` and exit. Then `FaStats --load-only DIR` in a fresh JVM reports
  the load time and the heap of the loaded dataplane.
- `--identity`: only on the first commit's tree, which has `getSnapshotIpSpaces`.

To check that two builds compute the same spaces, run each and compare the `DIGEST` lines and the
digests on the `BDD` lines.

## mkvariant.py

`mkvariant.py SRC DST K` copies the snapshot `SRC` to `DST` without its aggregation routers and
gives each ToR `K` static default routes toward them. The next hops are then on devices missing
from the snapshot, so the dispositions of each uplink are as large as the snapshot. It is written
for the google-freedome network of batfish/test-networks.

## refer-prototype.diff, refer-prototype-IpSpaceToIpRangeSet.java

An earlier, untested prototype against master at 24b63e85bd in which the dispositions refer to the
owned and internal IPs by name and are evaluated through those names, with a limit of 64 ranges.
The diff has the tracked files only. Its `IpSpaceToIpRangeSet`, which resolves an
`IpSpaceReference`, is the second file; the other new classes are those of the first commit.
batfish/batfish#10586 has since merged the named references themselves.

## rangeset-msg.txt

The commit message drafted for the first commit's tree, with its measurements.
