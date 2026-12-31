"""Verify the archived 1.1 integration runs against a rebuilt JAR. No game launch or network."""
import hashlib
import json
import math
import re
import tomllib
from zipfile import ZipFile

from field_combat import defaults_toml, schema


def require(value, label):
    if not value:
        raise ValueError(f"Integration check failed: {label}")


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify_balance(proof, actual, version):
    """Check the recorded Forge runs without hard-coding one random damage roll."""
    require(proof["sha256"] == actual and proof["version"] == version, "balance build")
    runs = proof["runs"]
    require(set(runs) == {"baseline", "balance", "balanceoff", "salvo"}, "balance fixtures")
    for case, data in runs.items():
        require(re.fullmatch("[0-9a-f]{64}", data["logSha256"]), case + " log")
        expected = proof["previous"] if case == "baseline" else actual
        require(data["build"] == expected, case + " version")
    require(proof["previous"] != actual, "baseline comparison")
    first, changed, disabled = (runs[k] for k in ("baseline", "balance", "balanceoff"))
    require(first["shock"] == disabled["shock"] and first["shock"]["speedRatio"] == 1, "vanilla speed")
    shock = changed["shock"]
    require(shock["speedRatio"] == .85 and 0 < shock["edgeTicks"] < shock["nearTicks"] == 96,
            "player shock penalty")
    require(len(changed["checks"]) == 6, "shock regression cases")
    old, new = first["measurements"], changed["measurements"]
    require(old == disabled["measurements"] and len(old) == len(new) == 14, "opt-out comparison")
    for mode in ("sticky", "scatter"):
        for suffix in ("", "-floor", "-one", "-pair", "-split", "-free", "-ally"):
            key = mode + suffix
            a, b = old[key], new[key]
            ticks = b["blasts"]
            require(len(ticks) == len(a["blasts"]), key + " charges")
            if suffix in ("-one", "-split"):
                require(a == b, key + " original timing and damage")
                continue
            require(sum(t - min(ticks) >= 10 for t in ticks) == len(ticks) // 2, key + " wave split")
            if suffix == "-ally":
                require(b["loss"] == 0, key + " friendly protection")
            if suffix in ("", "-pair"):
                require(b["loss"] > a["loss"] > 0, key + " follow-up damage")
    pulls = runs["salvo"]["triggers"]
    require(len(pulls) == 8 and {(p["mode"], p["spent"]) for p in pulls} ==
            {(mode, count) for mode in ("scatter", "sticky") for count in (1, 2, 3, 5)}, "native modes")
    for pull in pulls:
        times = pull["blasts"]
        require(len(times) == pull["spent"] and sum(t - min(times) >= 10 for t in times) == len(times) // 2,
                "native MKAP count and follow-up")
    pair = proof["lan"]
    require(pair["players"] == 2 and pair["bots"] == 8 and pair["allyTicks"] == 0 and
            0 < pair["clientSlowITicks"] <= pair["enemyTicks"] == 96, "two-player shock replication")
    if version in ("1.1.0-beta.3", "1.1.0-beta.5"):
        lane = pair["cover"]
        require(lane["gun"] == "nicw" and lane["material"] == "orange_concrete" and
                0 < lane["rounds"] <= 12 and 0 < lane["cells"] < 4096 and lane["synced"],
                "live map penetration")
        require(lane["migration"] == tomllib.loads(defaults_toml())["ballistics"], "world migration")
    print("Balance verified, 14 comparisons, 8 native triggers and 2-player shock synchronization")


def verify(root, version):
    if version=="1.2.0-alpha.6":
        from field_refit_check import verify as verify_refits
        return verify_refits(root,version)
    base = f"RF2-Armory-{version}"
    jar = root / (base + ".jar")
    actual = digest(jar)
    audio = version == "1.1.0-beta.5"
    cover = version == "1.1.0-beta.3" or audio
    locale_count = 1060 if audio else 1050
    archived = root / ("validation-" + version)

    def load(name):
        return json.loads((archived / (name + ".json")).read_text("utf8"))

    evidence = load("integration")
    pack = load("pack")
    require(evidence["version"] == pack["version"] == version, "versions")
    require(evidence["sha256"] == pack["sha256"] == actual, "JAR differs from tested build")
    require(not pack["errors"] and not pack["notes"], "static pack audit")
    counts = pack["tests"]
    for key, count in {"creative": 14, "profiles": 16, "throwables": 6, "supplies": 10,
                       "armoryRecipes": 30, "languages": 10, "localizedEntries": locale_count}.items():
        require(counts[key] == count, key)
    with ZipFile(jar) as z:
        names = z.namelist()
        require(not z.testzip() and len(names) == len(set(names)) == counts["entries"], "JAR entries")
        require(all(not n.endswith(".class") or n.startswith("rf2/reticles/") for n in names), "foreign class")
        require(not any(n.endswith((".jar", ".zip", ".java", ".py", ".log")) or "localqa" in n
                        or n.startswith(("dev/perforation/", "com/tacz", "dev/ftb/")) for n in names), "foreign archive or test")
        require(evidence["protocol"] == 10, "protocol")
        exports = [n for n in names if n.startswith("packs/rf2_armory/") and not n.endswith("/")]
        require(len(exports) == (239 if audio else 237), "number of exported resources")
        for n in exports:
            require((root / "RF2_Armory" / n[17:]).read_bytes() == z.read(n), n)

    if audio:
        from field_warning_check import verify_warning
        verify_warning(load("warning"), jar, version)

    clients = evidence["cases"]
    servers = evidence["servers"]
    require(len(clients) == (30 if cover else 29) and set(servers) == {"plain", "ftb", "bot", "ap"}, "test matrix")
    for key, row in clients.items():
        require(re.fullmatch("[0-9a-f]{64}", row["logSha256"]), key)
        require((row["build"] == actual) == (key != "migration-legacy"), key)
        expected = 237 if key == "migration-legacy" else len(exports)
        require(row["observations"][-1] == "PASS" and row["exported"] == expected, key)
        require(not {"bot", "ap"}.issubset(row["flags"]), "mutually exclusive mods")
    for key, row in servers.items():
        require(row["config"] and row["entries"] == len(exports) and row["exit"] == 0, "dedicated " + key)
        require(row["version"] == evidence["forge"] and re.fullmatch("[0-9a-f]{64}", row["logSha256"]), key)

    def check(name, *substrings):
        body = "\n".join(clients[name]["observations"])
        for fragment in substrings:
            require(fragment in body, name + " / " + fragment)
        return body

    shots = ("plain-range", "pcltest-range", "perforation-range", "migration-upgrade-range")
    if cover:
        shots += ("plain-ignore-range",)
        check("plain-ignore-range", "TaCZ ignore=true")
    for case in shots:
        check(case, "non-penetrating bullet stopped at ally", "sniper penetration", "rail penetration",
              "satchel selective damage+knockback", "impact warhead selective damage+knockback",
              "incendiary selective fire", "shock and existing slowness", "nano bounce on ally",
              "MKAP-97 attached to ally", "sticky hit-time allegiance after switch",
              "direct protection independently off", "effects protection independently off",
              "explosions independently off", "other pack unchanged")
    check("plain-range", "TaCZ ignore=false")
    check("perforation-range", "TaCZ ignore=true")
    check("migration-legacy", "stable override 7.75")
    check("migration-upgrade-range", "preserved 1.0.0 override damage 7.75")
    for host, guest in evidence["pairs"]:
        check(host, "temporary creative pilot correctly protected", "FTB party invite and join",
              "spider protection independently off", "enemy match overrides FTB",
              "joined same side before impact", "shooter changed to opposition before impact",
              "switched owner device safely disarmed", "outside player falls back to FTB",
              "end match party safe", "left party live", "client disorientation false")
        require("guest" in clients[guest]["flags"], guest)
    check("ftbphost", "stranger denied claim terrain", "mob denied claim terrain",
          "stranger charge denied claim terrain", "owner can mark claim", "server + local client recovered")
    for case in ("ftbphost", "ftbpguest"):
        line = check(case, "client mask ", "client surface restored")
        n = int(re.search(r"client mask (\d+)", line)[1])
        if cover:
            host_size = int(re.search(r"owner mask (\d+)", check("ftbphost", "owner can open reversible rocket scar"))[1])
            require(n == host_size and 900 < n < 4096, "synchronized breach")
        else:
            require(n == 163, "legacy mask")
    for case in ("cs", "protocol"):
        check(case + "-tactics", "14 bot choices and 16 TaCZ profiles",
              "bot native shootAt selected NICW GL", "alternate magazine retained",
              "blocked trajectory no debit", "one spider debit", "grenade stock exhausted",
              "splash protected bot allies")
        check(case + "-modes", "spawn protection", "manual pause", "live infection API",
              "infection interrupted leap", "new infection round safe", "FFA different identities",
              "demolition eliminated actor", "new bomb round disarmed previous device")
        check(case + "-arsenal", "projectiles=5 spent=5", "projectiles=7 spent=1",
              "unsafe launcher held, no debit", "late ally entering splash cancels trigger")
        check(case + "-spider", "bot natural run, leap and attributable detonation",
              "actual leap canceled in one tick", "owner return does not rearm", "empty-hand reclaim")
    check("cs-modes", "original practice enemy")
    check("protocol-modes", "BR human and bot same squad", "BR downed during rescue", "BR revived fighter")
    for case in ("cs-live", "protocol-live", "solobot-live", "soloap-live"):
        check(case, "first peek, 12t visible no rail shots", "rail visible reacquisition",
              "native reload after 2 rounds and resume", "native launcher shots", "natural tactical deployment")
    for case in ("aimcs-pilot", "pilotap-pilot"):
        body = check(case, "24 genuine AI rail shots", "PILOT summary d=20 shots=24")
        shots = re.findall(r"PILOT fire=(\d+) t=(\d+) gap=\d+ x=([-\d.]+) z=([-\d.]+) targetPlayer=true", body)
        require([int(r[0]) for r in shots] == list(range(1, 25)), case + " player target")
        require(all(abs(float(r[2]) - .5) <= 5.5 and abs(float(r[3]) - 20.5) <= 1.25 for r in shots), "aim lane")
        gap = min(int(b[1])-int(a[1]) for a, b in zip(shots, shots[1:]))
        landed = {int(n) for n in re.findall(r"PILOT hit=(\d+) ", body)}
        still = sum(i <= 12 for i in landed)
        moving = len(landed) - still
        require(gap >= 70 and f"still={still} moving={moving} minGap={gap}" in body, "rail summary")
    check("perforation-cover", "rail penetrated with a narrow trace" if cover else "rail penetrated without port damage", "real cut and projectile passthrough",
          "over threshold kept, no drops", "mixed magazine all packs intact",
          "unmanaged last shot removed once", "opt-in RF2 removal", "recovered after 600t")
    check("saved-cover-reuse", "scar reload", "saved holes recovered")
    for case in ("cswall-wall", "apwall-wall"):
        body = check(case, "bot respected spawn radius", "bot cut and penetrated",
                     "arena timed charge cannot remove blocks", "arena explosive packet kept cover wasp",
                     "arena overrides break opt-in", "items=0")
        require(body.count("arena recovered BlockPos") == (3 if cover else 2), "match recovery")
        if cover:
            check(case, "arena rocket opens reversible cover")
    check("apwall-wall", "Forge read editor RAIL_LOCK=23", "Forge read editor RAIL_ERROR=2.25")

    for name, expected in evidence["tests"].items():
        require(name.startswith("tests/forge/") and digest(root / name) == expected, name)
    require(load("locale")["total"] == locale_count, "localization")
    require(len(load("workshop")) == 20 and load("linkage")["samplesPerLeg"] == 1989, "model projects")
    require(len(load("spider")) == 23 and load("spider")[-1]["faces"] == 188, "spider")
    traces = load("traces")[version]
    guide = load("guide")
    require(traces["sha256"] == actual and len(traces["rows"]) == guide["trajectories"] == 12, "shots")
    for row in traces["rows"]:
        require(len(row["samples"]) == 38 and all(math.isfinite(x) and math.isfinite(y)
                                                  for x, y in row["samples"]), "trajectory")
    require(digest(root / (base + "-速查.html")) == guide["htmlSha256"], "offline guide")
    editor = load("editor")
    require(digest(root / (base + "-整合包编辑器.html")) == editor["htmlSha256"], "editor")
    balance = cover or version == "1.1.0-beta.2"
    if balance:
        require(counts["fieldOptions"] == 28, "gameplay fields")
        verify_balance(load("balance"), actual, version)
        check("squadhost", "remote player shock slow true", "remote player shock slow false",
              "remote MKAP 0 first=true second=true", "remote MKAP 1 first=true second=false",
              "remote MKAP 2 first=false second=true", "remote MKAP 3 first=false second=false",
              "remote MKAP 4 first=true second=true")
        require({"shock", "shock_mobile", "mkap", "mkap_mobile"} <= {case["name"] for case in editor["cases"]},
                "shock and MKAP editor")
    if cover:
        check("apwall-wall", "Forge read editor IMPACT=0.85", "Forge read editor BREACH=1.15",
              "Forge read editor RAIL_CUTS=3")
        require({"combat_cover", "combat_cover_mobile"} <= {c["name"] for c in editor["cases"]}, "cover controls")
        from field_cover_check import verify_cover
        penetration = load("penetration")
        verify_cover(penetration, actual, version)
        if audio:
            for frame, build in (("before", 2), ("after", 5)):
                picture = root / "media" / f"cover-beta{build}.png"
                require(digest(picture) == penetration["runs"][frame]["imageSha256"], "cover image " + frame)
    require(len(editor["cases"]) == (17 if cover else 15 if balance else 11)
            and editor["invalidImports"] == (16 if cover else 13), "editor cases")
    values = {s["id"]: {i["key"]: i["value"] for i in s["fields"]} for s in schema()}
    require(sum(map(len, values.values())) == editor["settings"] == (17 if cover else 14), "TOML keys")
    require(values == tomllib.loads(defaults_toml()), "default TOML")
    print(version, len(clients)-1, "client runs plus upgrade baseline,", len(servers), "dedicated profiles")
    print("JAR SHA256", actual)
