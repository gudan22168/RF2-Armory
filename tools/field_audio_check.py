"""Validate the multiplayer sound update against a locally supplied pre-update RF2 Armory JAR.

Example: python tools/field_audio_check.py <beta.2.jar> <beta.5.jar>
The runtime checks (network recipients, OpenAL output and gain) are separate.
Run field_release_check.py for the full release checks.
"""
import argparse
import hashlib
import io
import json
import math
from pathlib import Path
from zipfile import ZipFile

import soundfile as sf

from field_audio import CAPTION, DISPLAY_COUNT, HEAVY, LIGHT, TITLES, WARNING


def require(condition, description):
    if not condition:
        raise ValueError(description)


def compare(old, new):
    gun_root = "packs/rf2_armory/assets/rf2/"
    mod_root = "assets/rf2_reticles/"
    effects = {
        gun_root + "tacz_sounds/handling/settle.ogg": (.175, .20),
        gun_root + "tacz_sounds/handling/cloth.ogg": (.126, .16),
        mod_root + "sounds/rail_warning.ogg": (.550, .45),
    }
    with ZipFile(old) as base, ZipFile(new) as candidate:
        before, after = set(base.namelist()), set(candidate.namelist())
        require(not base.testzip() and not candidate.testzip(), "JAR CRC")
        require(len(after) == len(candidate.namelist()), "duplicate JAR paths")
        require(before <= after, "missing files")
        additions = set(effects) | {"rf2/reticles/mixin/DistantFire.class"}
        info = gun_root + "gunpack_info.json"
        previous = json.loads(base.read(info))["version"]
        require(previous in {"1.1.0-beta.2", "1.1.0-beta.3"}, "expected beta.2 or beta.3 baseline")
        if previous == "1.1.0-beta.2":
            # beta.3 added the optional terrain bridge before the audio changes.
            additions.update("rf2/reticles/" + name + ".class" for name in (
                "CoverCuts", "CoverCuts$Crater", "CoverCuts$Surface", "PortScars",
                "PortScars$Cut", "TerrainPolicy$Impact", "mixin/BlastSurface"))
        require(after - before == additions, "unexpected additions")
        related = [p for p in before if p.startswith(gun_root + "display/guns/") and p.endswith(".json")]
        require(len(related) == DISPLAY_COUNT, "incomplete firearm set")
        for path in related:
            name = Path(path).stem
            original, current = [json.loads(z.read(path)) for z in (base, candidate)]
            pitch = 1.07 if name in LIGHT else .91 if name in HEAVY else 1.
            for key, clip, gain in (("draw", "settle", .46), ("put_away", "cloth", .23)):
                original["sounds"].pop(key, None)
                require(current["sounds"].pop(key) == dict(id="rf2:handling/" + clip, pitch=pitch, volume=gain), path + " " + key)
            require(current == original, "changed gun behavior or existing sound " + path)
        unchanged = [p for p in before if p.endswith(".ogg") or p.startswith("packs/rf2_armory/data/")]
        for path in unchanged:
            require(candidate.read(path) == base.read(path), "old audio or gameplay data changed " + path)
        for path, (seconds, limit) in effects.items():
            samples, rate = sf.read(io.BytesIO(candidate.read(path)))
            peak = max(abs(samples))
            require(samples.ndim == 1 and rate >= 44100, "expected mono source " + path)
            require(.012 < peak < limit and math.isfinite(peak), "gain " + path)
            require(abs(len(samples) / rate - seconds) < .003, "duration " + path)
        # Independently check both parts and the pause in the encoded warning.
        import numpy as np
        from scipy.signal import resample_poly
        servo = mod_root + "sounds/servo.ogg"
        warning = mod_root + "sounds/rail_warning.ogg"
        expected, rate = sf.read(io.BytesIO(base.read(servo)))
        clip, clip_rate = sf.read(io.BytesIO(candidate.read(warning)))
        require(rate == clip_rate == 48000 and len(clip) == 26400, "lock timing")
        reference = resample_poly(expected[123264:142536], 100, 73)
        for start, stop in [(0, .26), (.41, .55)]:
            span = slice(round(rate * start), round(rate * stop))
            part = clip[span]
            original = reference[span]
            require(np.corrcoef(original, part)[0,1] > .985, "lock tail waveform")
            require(.80 < np.linalg.norm(part) / np.linalg.norm(original) < .90, "lock level")
        require(np.max(np.abs(clip[14400:19200])) < .001, "lock pause")
        for lang, name in TITLES.items():
            loc = mod_root + "lang/" + lang + ".json"
            current = json.loads(candidate.read(loc))
            require(current.pop(CAPTION) == name and current == json.loads(base.read(loc)), "subtitles " + lang)
        registry = mod_root + "sounds.json"
        table = json.loads(candidate.read(registry))
        require(table.pop(WARNING) == dict(sounds=["rf2_reticles:" + WARNING], subtitle=CAPTION), "rail warning registration")
        require(table == json.loads(base.read(registry)), "original sound registration")
        config = "rf2_reticles.mixins.json"
        mixins = json.loads(candidate.read(config))
        mixins["client"].remove("DistantFire")
        if previous == "1.1.0-beta.2":
            mixins["mixins"].remove("BlastSurface")
        require(mixins == json.loads(base.read(config)), "unexpected mixin change")
        return {"baseSha256": hashlib.sha256(old.read_bytes()).hexdigest(),
                "jarSha256": hashlib.sha256(new.read_bytes()).hexdigest(),
                "profiles": len(related), "languages": len(TITLES),
                "unchangedOgg": sum(p.endswith(".ogg") for p in unchanged),
                "unchangedData": sum(not p.endswith(".ogg") for p in unchanged),
                "newOgg": len(effects)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pre_update", type=Path)
    parser.add_argument("candidate", type=Path)
    args = parser.parse_args()
    print(json.dumps(compare(args.pre_update, args.candidate), indent=2))
