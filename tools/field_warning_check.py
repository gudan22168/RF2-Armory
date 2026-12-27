"""Verify the event and audio measurements captured with two Forge clients."""
from zipfile import ZipFile
import hashlib


def require(condition, label):
    if not condition:
        raise ValueError("Warning check failed for " + label)


def verify_warning(proof, jar, version):
    sha = hashlib.sha256(jar.read_bytes()).hexdigest()
    require(proof["version"] == version and proof["sha256"] == sha, "tested build")
    with ZipFile(jar) as z:
        for path, expected in proof["resources"].items():
            require(hashlib.sha256(z.read(path)).hexdigest() == expected, path)
    require(len(proof["resources"]) == 3, "sound files")
    require(set(proof["comparisons"]) == {"beta.2", "beta.3"}, "previous versions")
    for previous, comparison in proof["comparisons"].items():
        require(comparison["jarSha256"] == sha and comparison["baseSha256"] != sha, previous)
        require((comparison["profiles"], comparison["languages"], comparison["unchangedOgg"],
                 comparison["unchangedData"], comparison["newOgg"]) == (16, 10, 54, 74, 3), previous)

    host = {"solo", "fireHost", "multi", "stagger", "reacquire", "far", "fireFar", "relock"}
    guest = {"wing", "fireGuest"}
    both = {"split", "custom"}
    quiet = {"setup", "idle", "botbot", "ally", "lost", "wall", "inspectPrep", "inspect", "finish", "cleanup"}
    fires = {"fireHost", "fireFar", "fireGuest"}
    require(set(proof["sessions"]) == {"direct", "delayed"}, "session types")
    for name, session in proof["sessions"].items():
        lag = session["simulatedRoundTripMs"]
        require((name == "direct" and lag == 0) or (name == "delayed" and 95 < lag < 110), name)
        scenes = session["eventsMs"]
        require(set(scenes) == host | guest | both | quiet, name + " coverage")
        for scene, channels in scenes.items():
            require(set(channels) == {"host", "guest"}, scene + " participants")
            for role, who in (("host", host), ("guest", guest)):
                event = channels[role]
                label = f"{name}/{scene}/{role}"
                expected = int(scene in who or scene in both)
                require(len(event["alerts"]) == expected, label + " target")
                require(len(event["servo"]) == int(scene == "inspect" and role == "host"),
                        label + " inspection")
                shots = event["railShots"]
                require(len(shots) == (2 if scene == "custom" else int(scene in fires)), label + " gunfire")
                if scene in fires and expected:
                    require(shots[0] - event["alerts"][0] >= 550, label + " cue before shot")
        audio = session["cueAudio"]
        require(set(audio) == {"solo-host", "wing-guest", "multi-host", "stagger-host", "fireHost-host",
                               "fireGuest-guest", "fireFar-host", "far-host", "split-host", "split-guest",
                               "relock-host"}, name + " audio")
        for key, sample in audio.items():
            require(sample["refCorr"] > .99 and sample["assetCorr"] > .99, key + " waveform")
            require(180 <= sample["pauseMs"] <= 200 and abs(sample["levelDifferenceDb"]) < .5,
                    key + " lock pause and level")
    print("Verified target-only warnings and audible gunfire on both clients, direct and delayed")
