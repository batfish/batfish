#!/usr/bin/env python3
"""mkvariant.py SRC DST K: SRC without its aggregation routers, where each ToR instead has a static
default route to the first K of its uplink neighbors. The next hops are then on devices missing
from the snapshot, so the ToR forwards everything it has no connected route for toward one."""
import pathlib, re, shutil, sys

src, dst, k = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), int(sys.argv[3])
if dst.exists():
    shutil.rmtree(dst)
(dst / "configs").mkdir(parents=True)
if (src / "batfish").exists():
    shutil.copytree(src / "batfish", dst / "batfish")
tors = 0
for cfg in sorted((src / "configs").iterdir()):
    if "-agg-" in cfg.name:
        continue
    text = cfg.read_text()
    if "-tor-" in cfg.name:
        neighbors = re.findall(r"neighbor (\S+) remote-as", text)[:k]
        text += "".join(f"ip route 0.0.0.0 0.0.0.0 {n}\n" for n in neighbors)
        tors += 1
    (dst / "configs" / cfg.name).write_text(text)
print(f"{dst}: {len(list((dst / 'configs').iterdir()))} configs, {tors} ToRs with {k} default routes")
