"""Cross-check archived cover trials from the two game builds and port opt-out."""
import re


def require(condition, message):
    if not condition:
        raise ValueError(f"Cover verification failed for {message}")


def verify_cover(proof, sha, version):
    require((proof["version"], proof["sha256"]) == (version, sha), "build")
    require(proof["previous"] != sha, "previous binary")
    runs = proof["runs"]
    expected = {"oldport", "stockport", "perforation", "breach", "angles", "drill", "olddrill", "before", "after", "close", "pressure", "pressureShared"}
    require(set(runs) == expected, "trial set")
    for k, row in runs.items():
        old = k in ("oldport", "olddrill", "before")
        require(row["build"] == (proof["previous"] if old else sha), "trial " + k)
        require(re.fullmatch(r"[a-f0-9]{64}", row["logSha256"]), "log " + k)
    before = runs["oldport"]["matrix"]
    new = runs["perforation"]["matrix"]
    require(before == runs["stockport"]["matrix"], "original port behavior with boost off")
    require(set(new) == set(before) and len(new) == 8, "weapons")
    require(before["tacz:m95"] == new["tacz:m95"], "other gun pack")
    for gun, results in new.items():
        require(set(results) == {"planks", "concrete", "polished_deepslate", "iron", "double_concrete"}, gun)
        for material, row in results.items():
            require(0 < row["first"] <= row["cut"] <= row["pass"] <= 96 and row["damage"] > 0,
                    f"{gun} {material} real hit")
            require(0 <= row["depth"] <= 16 and 0 <= row["voxels"] <= row["final"] < 4096,
                    f"{gun} {material} opening")
    for gun in ("pistol", "nano_mp", "assault_rifle", "nicw", "precision_rifle", "hmg"):
        counts = {mat: r["pass"] for mat, r in new[gun].items()}
        require(counts["planks"] <= counts["concrete"] < counts["iron"], "resistance " + gun)
        require(counts["double_concrete"] > counts["concrete"], "work across walls " + gun)
        require(counts["concrete"] < (before[gun]["concrete"]["pass"] or 97), gun + " tuned")
    require(new["hmg"]["concrete"]["pass"] == 1 and new["assault_rifle"]["concrete"]["pass"] == 2,
            "close-range concrete")
    native, previous = (runs[k]["results"] for k in ("drill", "olddrill"))
    require(len(native) == 8 and set(previous) == set(native), "TaCZ actions")
    for gun, test in native.items():
        require(test["rounds"] == previous[gun]["rounds"] and 0 < test["final"] < 4096, "trigger " + gun)
        if gun not in ("wasp", "nano_gl"):
            require(0 < test["hit"] <= test["rounds"], "witness " + gun)
    close = runs["close"]["results"]
    require(set(close) == {"pistol", "machine_pistol", "nano_mp", "silenced_smg", "shotgun", "shotgun_fire",
                           "nicw_gl", "mkap97"}, "short-range trigger table")
    require(all(0 < c["final"] < 4096 and 0 < c["first"] <= c["rounds"] for c in close.values()),
            "short-range cover kept")
    for gun in ("pistol", "machine_pistol", "nano_mp", "silenced_smg", "shotgun"):
        require(0 < close[gun]["hit"] <= close[gun]["rounds"], "close-range witness " + gun)
    for load_test in ("pressure", "pressureShared"):
        before_repair, after_repair = runs[load_test]["panels"]
        require(before_repair["rounds"] == 480 and before_repair["blasts"] == 10 and before_repair["marked"] == 24
                and before_repair["voxels"] > 24000, "sustained crossfire")
        require(before_repair["drops"] == after_repair["drops"] == after_repair["marked"] == after_repair["voxels"] == 0,
                "sustained crossfire repair")
    require(runs["before"]["geometry"] == [0, 0, 0] and all(0 < n < 4096 for n in runs["after"]["geometry"]),
            "same camera")
    require(runs["before"]["imageSha256"] != runs["after"]["imageSha256"], "rendered frames")
    hits = runs["breach"]["hits"]
    for key in ("wasp", "nano_gl", "nicw_follow", "charge", "iron_follow", "beam"):
        require(hits[key]["depth"] == 16, "complete bore " + key)
    for key in ("nicw_gl", "iron", "mkap97"):
        require(0 < hits[key]["depth"] < 16, "partial bore " + key)
    require(hits["seam"]["side"] > 0 and hits["seam"]["next"] == 0, "seam")
    require(0 < hits["beam"]["mask"] == hits["beam"]["next"] < 200, "rail")
    require(2400 <= hits["stress"]["mask"] < 3900, "sustained explosives")
    for case, required in {
        "breach": ["same explosion respects cover", "pistol crossed actual rocket opening", "two rail traces",
                   "bedrock", "chest", "obsidian", "other launcher unchanged", "special cuts disabled",
                   "no premature adhesive cut", "blast and adjacent masks recovered"],
        "angles": ["top of bottom slab", "Forge veto left wall pristine", "airburst beyond contact range",
                   "blast scales", "across four corners", "adjacent concealed panel", "distributed HMG burst"]
                  + ["through " + d for d in ("down", "up", "north", "south", "west", "east")]
    }.items():
        body = "\n".join(runs[case]["checks"])
        require(body.endswith("PASS") and all(x in body for x in required), case)
    print("Verified 40 fixed lines of fire per build, opt-out, 16 native profiles, sustained fire and restoration")
