#!/usr/bin/env python3
"""Runs each current stores subcommand on a temp git project and checks 06's keys."""
import json
import os
import subprocess
import sys
import tempfile

K = "/mnt/ssd/proyectos/kimun/bin/kimun"
ENV = dict(os.environ, KIMUN_POD="/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter")
doc = open("docs/v2/06-superficies-y-cli.md").read()
bad = []


def run(args, cwd, raw=False):
    p = subprocess.run([K] + args, cwd=cwd, env=ENV, capture_output=True, text=True)
    if p.returncode != 0:
        bad.append(f"{args}: exit {p.returncode}: {p.stderr[:120]}")
        return None
    return p.stdout if raw else json.loads(p.stdout)["data"]


with tempfile.TemporaryDirectory(prefix="stores-contract-") as d:
    os.makedirs(os.path.join(d, "kimun"))
    open(os.path.join(d, "kimun", "d.clj"), "w").write("(ns demo)\n")
    subprocess.run(["git", "init", "-q"], cwd=d, check=True)
    subprocess.run(["git", "add", "-A"], cwd=d, check=True)
    subprocess.run(["git", "-c", "user.email=t@t", "-c", "user.name=t", "commit", "-qm", "init"], cwd=d, check=True)

    expect = {
        "health": (["--format", "json", "stores", "health"], {"verdict", "status", "moved", "loose", "missing"}),
        "sense": (["--format", "json", "stores", "sense", "--once"], {"mode", "observed-at", "certainty", "consequences", "changed"}),
        "seen": (["--format", "json", "stores", "seen"], {"head", "behind"}),
        "changed": (["--format", "json", "stores", "changed", "--since", "HEAD"], {"since", "head", "dirty", "files"}),
    }
    for name, (argv, keys) in expect.items():
        data = run(argv, d)
        if data is not None and set(data) != keys:
            bad.append(f"{name}: keys {sorted(data)} != {sorted(keys)}")
    data = run(["--format", "json", "stores", "seen", "--set", "HEAD"], d)
    if data is not None and set(data) != {"commit", "head", "behind"}:
        bad.append(f"seen --set: keys {sorted(data)}")
    hb = run(["stores", "heartbeat", "--beats", "1"], d, raw=True)
    if hb:
        events = [json.loads(l) for l in hb.splitlines() if l.strip().startswith("{")]
        got = {(e["event"], tuple(sorted(e))) for e in events}
        wanted = {
            ("started", ("beats", "event", "interval-ms", "started-at")),
            ("beat", ("at", "beat", "data", "detector", "event")),
            ("stopped", ("beats", "errors", "event", "reason", "stopped-at")),
        }
        if got != wanted:
            bad.append(f"heartbeat events: {sorted(got)}")
for key in ("verdict", "moved", "loose", "missing", "certainty", "consequences",
            "started-at", "interval-ms", "stopped-at", "detector"):
    if key not in doc:
        bad.append("06 no menciona " + key)
print("fallos:", bad)
sys.exit(1 if bad else 0)
