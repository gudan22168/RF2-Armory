"""RF2 multiplayer audio. Changes only the first-person handling maps and scoped RF2 effects.
Run without flags to refresh display files, subtitle labels and sound registrations.
Run --effects to rebuild the two handling cues and the rail lock tail. Existing gunfire stays untouched.
"""
from pathlib import Path
import argparse
import json

ROOT = Path(__file__).resolve().parents[1]
GUNS = ROOT / "RF2_Armory/assets/rf2/display/guns"
EXTRA = ROOT / "RF2_Reticles/resources/assets/rf2_reticles"
WARNING = "rail_warning"
CAPTION = "subtitles.rf2_reticles." + WARNING
TITLES = {
    "en_us": "Railgun targeting you", "zh_cn": "磁轨枪正在瞄准你", "zh_tw": "磁軌槍正在瞄準你",
    "fr_fr": "Un canon à rails vous vise", "de_de": "Eine Railgun zielt auf dich",
    "es_es": "Un cañón de riel te apunta", "pt_br": "Canhão elétrico mirando em você",
    "ru_ru": "Рельсотрон целится в вас",
    "ja_jp": "レールガンに狙われている", "ko_kr": "레일건이 나를 조준함",
}
LIGHT = {"pistol", "machine_pistol", "nano_mp", "silenced_smg"}
HEAVY = {"railgun", "hmg", "nano_gl", "wasp", "mkap97"}
DISPLAY_COUNT = 16


def read(p):
    return json.loads(p.read_text(encoding="utf8"))


def write(p, data):
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf8", newline="\n")


def apply():
    paths = sorted(GUNS.glob("*.json"))
    assert len(paths) == DISPLAY_COUNT
    for p in paths:
        data = read(p)
        sounds = data["sounds"]
        pitch = 1.07 if p.stem in LIGHT else .91 if p.stem in HEAVY else 1.
        # These are client-only draw and put-away slots. Do not touch reload animation events.
        sounds["draw"] = {"id": "rf2:handling/settle", "volume": .46, "pitch": pitch}
        sounds["put_away"] = {"id": "rf2:handling/cloth", "volume": .23, "pitch": pitch}
        write(p, data)
    path = EXTRA / "sounds.json"
    table = read(path)
    table[WARNING] = dict(sounds=["rf2_reticles:" + WARNING], subtitle=CAPTION)
    write(path, table)
    for path in sorted((EXTRA / "lang").glob("*.json")):
        language = read(path)
        language[CAPTION] = TITLES[path.stem]
        write(path, language)


def effects():
    from field_foley import Cue
    # A padded grip and sleeve. All transients are shaped noise, without metal or motor clicks.
    p = Cue("handling/settle", .175)
    p.wash(.000, .12, .013, .031, 550, 3440, .33)
    p.wash(.022, .12, .020, .029, 158, 730, .25)
    p.wash(.062, .26, .009, .020, 100, 335, .12)
    p.wash(.063, .08, .005, .019, 440, 1350, .21)
    p.wash(.076, .045, .006, .017, 1240, 4840, .16)
    p.finish(.136)
    p = Cue("handling/cloth", .126)
    p.wash(.001, .16, .013, .023, 470, 2230, .25)
    p.wash(.007, .16, .017, .026, 130, 520, .18)
    p.wash(.036, .05, .010, .014, 1420, 4150, .18)
    p.finish(.091)
    write_lock_tail()


def write_lock_tail():
    """Render the final two-part lock sound at the pitch heard in beta.3."""
    import numpy as np
    import soundfile as sf
    from scipy.signal import resample_poly
    from field_foley import SR, path, stable_vorbis

    source, rate = sf.read(path("fx/servo"))
    if rate != SR or source.ndim != 1 or len(source) != 153600:
        raise ValueError("Expected the original 3.2 s mono RF2 servo sound")
    # 2.5680 .. 2.9695 s. Include the quiet gap and the entire closing tick.
    # The original sound played at pitch 0.73. Bake it in once so all clients
    # hear the same timing without a second sound packet or a delayed event.
    clip = resample_poly(source[123264:142536], 100, 73)
    if len(clip) != round(.55 * SR):
        raise ValueError("Unexpected alert duration")
    # Match the old 8-block capture on the new direct-to-player sound channel.
    clip *= .852
    ramp = np.sin(np.linspace(0, np.pi / 2, 144)) ** 2
    clip[:len(ramp)] *= ramp
    clip[-len(ramp):] *= ramp[::-1]
    name = "fx/" + WARNING
    path(name).write_bytes(stable_vorbis(name, clip))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--effects", action="store_true")
    if parser.parse_args().effects:
        effects()
    apply()
