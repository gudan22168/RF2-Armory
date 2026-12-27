"""Isolated Forge 47.4.29 regression runner for a merged Windows profile. Python 3.11 / JDK 17."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import tempfile
import time
import uuid
from zipfile import ZipFile

from flat import create

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
FORGE = "1.20.1-47.4.29"
PROFILE = "1.20.1-Forge_47.4.29"
CASES = ("close","pressure","angles","drill","olddrill","gallery","breach", "perforation", "stockport", "oldport", "salvo", "baseline", "balance", "balanceoff", "range", "bank", "cover", "saved", "wall", "tactics", "arsenal", "live",
         "modes", "spider", "pilot", "pair", "upgrade")
BRIDGES = {"taczcsbot": "bot", "tacz_armory": "ap", "ftbteams": "ftb",
           "ftbchunks": "chunks", "visceral_block_holes": "holes"}


def require(value, reason):
    if not value:
        raise RuntimeError(reason)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def resolved(path):
    return Path(path).resolve(strict=True)


def dependencies(files):
    """Infer expected bridges from the supplied JAR manifests, never scan a live mods folder."""
    result = set()
    for file in files:
        with ZipFile(file) as archive:
            text = archive.read("META-INF/mods.toml").decode("utf-8-sig")
        for section in re.split(r"(?m)^\s*\[\[", text):
            if not section.startswith("mods]]"):
                continue
            match = re.search(r"""(?m)^\s*modId\s*=\s*['"]([^'"]+)['"]""", section)
            if match and match[1] in BRIDGES:
                result.add(BRIDGES[match[1]])
    require(not {"bot", "ap"} <= result, "Choose one bot mod per run")
    return sorted(result)


def classpath(profile, lib):
    paths, seen = [], set()
    for row in profile["libraries"]:
        meta = row.get("downloads", {}).get("artifact")
        if not meta:
            continue
        name = row["name"].split(":")
        if "natives-" in row["name"] and not row["name"].endswith("natives-windows"):
            continue
        if row.get("rules") and row["rules"][0].get("os", {}).get("name") not in (None, "windows"):
            continue
        key = tuple(name[:2] + name[3:])
        if key not in seen:
            paths.append(resolved(lib / meta["path"]))
            seen.add(key)
    return paths


def join(paths):
    return ";".join(p.as_posix() for p in paths)


class Run:
    def __init__(self, args):
        self.opt = args
        self.lib = args.minecraft / "libraries"
        folder = args.minecraft / "versions" / args.profile
        self.profile = json.loads((folder / (folder.name+".json")).read_text("utf-8-sig"))
        self.cp = classpath(self.profile, self.lib) + [resolved(folder / (folder.name+".jar"))]
        self.flags = dependencies(args.extra)
        if args.ignore:
            self.flags.append("ignore")
        bot = "bot" in self.flags or "ap" in self.flags
        if args.case in ("tactics", "wall", "live", "arsenal", "modes", "pilot", "spider", "pair"):
            require(bot, "Supply CS Bot or Armory Protocol and dependencies via --extra")
        if args.case in ("close","pressure","angles","drill","olddrill","gallery","breach","perforation","stockport","oldport","cover", "saved", "wall"):
            require("holes" in self.flags, "Supply the Forge BLOCK-HOLES port")
        if args.case == "pair":
            require("ftb" in self.flags, "Supply FTB Teams and dependencies")
            require("chunks" not in self.flags or "holes" in self.flags, "Claim case also needs BLOCK-HOLES")
        if args.case == "upgrade":
            require(args.stable, "Supply the 1.0.0 JAR with --stable")
        self.nonce = uuid.uuid4().hex
        self.work = Path(tempfile.mkdtemp(prefix="RF2-forge-", dir=args.work))
        print("Working directory", self.work, flush=True)

    def compile(self, game, legacy):
        out = game / ("classes-old" if legacy else "classes")
        out.mkdir(exist_ok=True)
        sources = sorted((HERE / ("legacy" if legacy else "probe")).glob("*.java"))
        srg = next((self.lib / "net/minecraft/client").rglob("client-1.20.1-*-srg.jar"))
        libraries = [self.lib / f"net/minecraftforge/{x}/{FORGE}/{x}-{FORGE}.jar"
                     for x in ("fmlcore", "javafmllanguage")]
        universal = self.lib / f"net/minecraftforge/forge/{FORGE}/forge-{FORGE}-universal.jar"
        cp = [srg, universal, game/"mods/rf2.jar", game/"mods/tacz.jar", *libraries, *self.cp]
        command = [self.opt.jdk / "bin/javac.exe", "-encoding", "UTF-8", "-proc:none",
                   "-cp", join(cp), "-d", out, *sources]
        subprocess.run(command, cwd=game, check=True, creationflags=subprocess.CREATE_NO_WINDOW)
        with ZipFile(game/"mods/qa.jar", "w") as z:
            z.writestr("META-INF/mods.toml",
                       'modLoader="javafml"\nloaderVersion="[47,48)"\nlicense="All Rights Reserved"\n'
                       '[[mods]]\nmodId="localqa"\nversion="1.0.0"\ndisplayName="RF2 local tests"\n')
            z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 15, "description": "RF2 local tests"}}))
            for path in out.rglob("*.class"):
                z.write(path, path.relative_to(out).as_posix())

    def play(self, step, role="solo", port=None):
        game = self.work / role
        legacy = step == "legacy"
        selected = self.opt.stable if legacy else self.opt.jar
        flags = self.flags + step.split()
        mods = game / "mods"
        mods.mkdir(parents=True, exist_ok=True)
        (game / (".rf2-" + self.nonce)).touch()
        for directory in ("config", "defaultconfigs", "tmp"):
            (game / directory).mkdir(exist_ok=True)
        shutil.copyfile(selected, mods / "rf2.jar")
        shutil.copyfile(self.opt.tacz, mods / "tacz.jar")
        for i, jar in enumerate(self.opt.extra):
            shutil.copyfile(jar, mods / f"optional-{i}.jar")
        (game / "config/fml.toml").write_text("versionCheck = false\nearlyWindowControl = false\n")
        ignore = "true" if self.opt.ignore else "false"
        (game / "config/tacz-common.toml").write_text(
            f"[ammo]\nIgnoreTeamFriendlyFire = {ignore}\nExplosiveAmmoDestroysBlock = false\n"
            "ExplosiveAmmoKnockBack = true\nIgniteEntity = true\n")
        custom = game / "config/rf2-armory.json"
        override = {"version": 1, "guns": {"pistol": {"damage": 7.75, "rpm": 300}}, "recipes": {}, "field": {}}
        if "balanceoff" in flags:
            custom.write_text(json.dumps({"version": 1, "field": {
                "shock_grenade": {"slow_level": 0}, "mkap97": {"wave_gap_ticks": 0}}}), encoding="utf8")
        if legacy:
            custom.write_text(json.dumps(override), encoding="utf8")
        if "upgrade" in flags:
            meta = game / "tacz/rf2_armory/assets/rf2/gunpack_info.json"
            require(json.loads(meta.read_text("utf8"))["version"] == "1.0.0", "Unexpected old pack")
        self.compile(game, legacy)
        world = "rf2qa" + self.nonce
        create(game, game / "saves" / world, port is not None)
        if self.opt.settings:
            conf = game / "saves" / world / "serverconfig/rf2-combat.toml"
            conf.parent.mkdir(exist_ok=True)
            shutil.copyfile(self.opt.settings, conf)
            flags.append("settings")
        args = ["-Xmx4G", "-Xms512m", "-XX:ActiveProcessorCount=8", "-Djava.net.preferIPv4Stack=true",
                "-Dfile.encoding=UTF-8", "-Djava.io.tmpdir="+str(game/"tmp"), "-Duser.home="+str(game),
                "-Drf2.qa.session="+self.nonce, "-Drf2.lab="+",".join(flags)]
        if port is not None:
            args.append("-Drf2.localport="+str(port))
        jvm = self.profile["arguments"]["jvm"]
        start = next(i for i, a in enumerate(jvm) if isinstance(a, str) and a.startswith("-DignoreList="))
        for part in jvm[start:]:
            for k, v in {"library_directory": self.lib.as_posix(), "version_name": self.opt.profile,
                         "classpath_separator": ";"}.items():
                part = part.replace("$"+"{"+k+"}", v)
            args.append(part)
        launch = self.profile["arguments"]["game"]
        guest = role == "guest"
        ident = "712f03d9345c3527bfa76448b8d824bb" if guest else "00000000000040008000000000000001"
        args += ["-cp", join(self.cp), self.profile["mainClass"], "--username",
                 "RF2Pilot" if guest else "RF2QA", "--version", "1.20.1", "--gameDir", str(game),
                 "--assetsDir", str(self.opt.minecraft/"assets"), "--assetIndex", "5", "--uuid", ident,
                 "--accessToken", "0", "--width", "1600" if self.opt.case=="gallery" else "800",
                 "--height", "900" if self.opt.case=="gallery" else "480"]
        args += ["--quickPlayMultiplayer", "127.0.0.1:"+str(port)] if guest else ["--quickPlaySingleplayer", world]
        args += launch[launch.index("--launchTarget"):]
        argfile = game / "args.txt"
        argfile.write_text("\n".join('"'+s.replace("\\", "/")+'"' for s in args), encoding="mbcs")
        path = self.work / (step.replace(" ", "-")+".log")
        with path.open("w", encoding="utf8") as output:
            output.write("BUILD "+digest(selected.read_bytes())+"\nWORLD "+world+" "+FORGE+" "+role+" "+" ".join(flags)+"\n")
            output.flush()
            proc = subprocess.run([self.opt.jdk / "bin/java.exe", "@args.txt"], cwd=game,
                                  stdout=output, stderr=subprocess.STDOUT,
                                  creationflags=subprocess.CREATE_NO_WINDOW, timeout=390)
        body = path.read_text("utf8", errors="replace")
        require(proc.returncode == 0 and "RFTEST PASS" in body and "RFTEST FAIL" not in body, path)
        folder = game / "tacz/rf2_armory"
        files = {p.relative_to(folder).as_posix(): digest(p.read_bytes()) for p in folder.rglob("*") if p.is_file()}
        with ZipFile(selected) as jar:
            prefix = "packs/rf2_armory/"
            expected = {p[len(prefix):]: digest(jar.read(p)) for p in jar.namelist()
                        if p.startswith(prefix) and not p.endswith("/")}
        require(expected and files == expected, "Pack export mismatch in "+str(game))
        if "upgrade" in flags:
            require(json.loads(custom.read_text("utf8")) == override, "Changed the user's override")
        print(step, "PASS", len(files), "exported files", flush=True)

    def run(self):
        if self.opt.case == "pair":
            with socket.socket() as sock:
                sock.bind(("127.0.0.1", 0))
                port = sock.getsockname()[1]
            with ThreadPoolExecutor(max_workers=1) as pool:
                host = pool.submit(self.play, "host", "host", port)
                log = self.work / "host.log"
                deadline = time.monotonic() + 140
                while not log.exists() or "RFTEST PAIR_READY" not in log.read_text("utf8", errors="replace"):
                    if host.done():
                        host.result()
                        raise RuntimeError("Host ended early")
                    require(time.monotonic() < deadline, "Loopback startup timed out")
                    time.sleep(0.5)
                self.play("guest", "guest", port)
                host.result()
        else:
            cases = {"saved": ["cover savecase", "cover reuse"], "upgrade": ["legacy", "upgrade range"]}
            for step in cases.get(self.opt.case, [self.opt.case]):
                self.play(step)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("case", choices=CASES)
    parser.add_argument("--minecraft", type=resolved, required=True)
    parser.add_argument("--profile", default=PROFILE)
    parser.add_argument("--jdk", type=resolved, required=True)
    parser.add_argument("--tacz", type=resolved, required=True)
    parser.add_argument("--jar", type=resolved, default=ROOT / "RF2-Armory-1.1.0-beta.5.jar")
    parser.add_argument("--extra", nargs="+", type=resolved, default=[])
    parser.add_argument("--work", type=resolved, help="Parent directory for a new QA subfolder")
    parser.add_argument("--stable", type=resolved)
    parser.add_argument("--settings", type=resolved, help="Editor test fixture only")
    parser.add_argument("--ignore", action="store_true")
    if os.name != "nt":
        parser.error("This runner needs the merged 1.20.1 Forge Windows profile")
    Run(parser.parse_args()).run()
