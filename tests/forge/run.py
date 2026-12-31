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
CASES = ("botimpact","impact","impact7","upgrade6","station","rack","travel","drums","hands","rotor","carry","guide","guide4","modules","dense","batch","batchsmall","twins","handover","lanes","kit","sightline","falling","corner","panels","pocket","rapid","crowd","crowdcheck","prices","upgrade11","loadout","contact","ward","compact","bench","fuse","fuse4","fuse10","fuse120","close","pressure","angles","drill","olddrill","gallery","breach", "perforation", "stockport", "oldport", "salvo", "baseline", "balance", "balanceoff", "range", "bank", "cover", "saved", "wall", "tactics", "arsenal", "live",
         "modes", "spider", "pilot", "pair", "upgrade")
BRIDGES = {"yes_steve_model":"ysm", "jei":"jei", "taczcsbot": "bot", "tacz_armory": "ap", "ftbteams": "ftb",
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
        shader=getattr(args,"shader",None)
        if shader:
            require(args.case in ("guide","drums","hands","rotor","station") and shader.is_file() and re.fullmatch(r"[A-Za-z0-9_.()+ -]+\.zip",shader.name),
                    "Use --shader with the station, guide, drums, hands or rotor test and a local shader ZIP")
            self.flags.append("shader")
        if getattr(args,"locales",False):self.flags.append("locales")
        if getattr(args,"film",False):
            require(args.case in ("station","ward","impact","impact7"),"Film requires an impact, station or Chinese ward case")
            self.flags.append("film")
        if args.ignore:
            self.flags.append("ignore")
        bot = "bot" in self.flags or "ap" in self.flags
        if args.case in ("botimpact","tactics", "wall", "live", "arsenal", "modes", "pilot", "spider", "pair"):
            require(bot, "Supply CS Bot or Armory Protocol and dependencies via --extra")
        if args.case in ("close","pressure","angles","drill","olddrill","gallery","breach","perforation","stockport","oldport","cover", "saved", "wall"):
            require("holes" in self.flags, "Supply the Forge BLOCK-HOLES port")
        if args.case == "pair":
            require("ftb" in self.flags, "Supply FTB Teams and dependencies")
            require("chunks" not in self.flags or "holes" in self.flags, "Claim case also needs BLOCK-HOLES")
        if args.case == "upgrade6":
            require(args.stable and digest(args.stable.read_bytes())=="fca142014df26438c8a61f452d754d2215c994573cd5497267e9b50798edaedc","Supply the unmodified alpha.6 JAR with --stable")
        if args.case == "carry":
            require(args.stable and digest(args.stable.read_bytes())=="86e46effaf347288adad31d08ca88699da72ac3ac9404664aee49a4b14dd89fc","Supply the original alpha.3 JAR with --stable")
        if args.case == "upgrade11":
            require(args.stable, "Supply the previous 1.1 JAR with --stable")
        if args.case == "upgrade":
            require(args.stable, "Supply the 1.0.0 JAR with --stable")
        self.nonce = uuid.uuid4().hex
        self.work = Path(tempfile.mkdtemp(prefix="RF2-forge-", dir=args.work))
        print("Working directory", self.work, flush=True)

    def compile(self, game, legacy, selected_sources=None):
        out = game / ("classes-old" if legacy else "classes")
        out.mkdir(exist_ok=True)
        sources = sorted((HERE / ("legacy11" if legacy and self.opt.case=="upgrade11" else "legacy" if legacy else "probe")).glob("*.java"))
        if "jei" in self.flags and not legacy:
            sources.extend(sorted((HERE/"extra").glob("Jei*.java")))
        if selected_sources is not None:
            sources = selected_sources
        srg = next((self.lib / "net/minecraft/client").rglob("client-1.20.1-*-srg.jar"))
        libraries = [self.lib / f"net/minecraftforge/{x}/{FORGE}/{x}-{FORGE}.jar"
                     for x in ("fmlcore", "javafmllanguage")]
        universal = self.lib / f"net/minecraftforge/forge/{FORGE}/forge-{FORGE}-universal.jar"
        cp = [srg, universal, game/"mods/rf2.jar", game/"mods/tacz.jar", *(self.opt.extra if "jei" in self.flags else []), *libraries, *self.cp]
        command = [self.opt.jdk / "bin/javac.exe", "-encoding", "UTF-8", "-proc:none",
                   "-cp", join(cp), "-d", out, *sources]
        check = subprocess.run(command[:1]+["-J-Duser.language=en", "-J-Dfile.encoding=UTF-8"]+command[1:],
                               cwd=game, capture_output=True, creationflags=subprocess.CREATE_NO_WINDOW)
        if check.returncode:
            raise RuntimeError((check.stdout+check.stderr).decode("utf8",errors="replace"))
        with ZipFile(game/"mods/qa.jar", "w") as z:
            z.writestr("META-INF/mods.toml",
                       'modLoader="javafml"\nloaderVersion="[47,48)"\nlicense="All Rights Reserved"\n'
                       '[[mods]]\nmodId="localqa"\nversion="1.0.0"\ndisplayName="RF2 local tests"\n')
            z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 15, "description": "RF2 local tests"}}))
            for path in out.rglob("*.class"):
                z.write(path, path.relative_to(out).as_posix())

    def play(self, step, role="solo", port=None):
        game = self.work / role
        legacy = step in ("legacy","legacy11")
        spectator = role.startswith("viewer")
        incompatible = step=="decline"
        selected = self.opt.stable if legacy or step in ("carry3","table6") or incompatible and self.opt.case=="oldclient" else self.opt.jar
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
        if "shader" in flags:
            shader=self.opt.shader
            (game/"shaderpacks").mkdir(exist_ok=True)
            shutil.copyfile(shader,game/"shaderpacks"/shader.name)
            (game/"config/oculus.properties").write_text(
                f"colorSpace=SRGB\nenableShaders=true\nshaderPack={shader.name}\n",encoding="ascii")
        (game / "config/fml.toml").write_text("versionCheck = false\nearlyWindowControl = false\n")
        ignore = "true" if self.opt.ignore else "false"
        (game / "config/tacz-common.toml").write_text(
            f"[ammo]\nIgnoreTeamFriendlyFire = {ignore}\nExplosiveAmmoDestroysBlock = false\n"
            "ExplosiveAmmoKnockBack = true\nIgniteEntity = true\n")
        if step in ("station","restation","rack","travel","drums","hands","rotor","guide","guide4","modules","ward","compact","loadout","legacy11","pocket","handover","batch","batchsmall","dense"):
            (game/"config/rf2-armory-client.toml").write_text('equipped = "satchel"\n')
            (game/"options.txt").write_text("lang:zh_cn\nguiScale:3\nrenderDistance:5\nmaxFps:60\n")
        custom = game / "config/rf2-armory.json"
        override = {"version": 1, "guns": {"pistol": {"damage": 7.75, "rpm": 300}}, "recipes": {}, "field": {}}
        if step=="guide4":
            custom.write_text(json.dumps({"version":1,"field":{"nano_gl":{"bounce_ticks":4,"rebound":.45}},
                "guns":{"nano_gl":{"speed":24}}}),encoding="utf8")
        if step=="dense":
            materials={"minecraft:stone_pressure_plate":1,"minecraft:redstone":1,"minecraft:diamond":1,
                       "minecraft:lapis_lazuli":2,"minecraft:quartz":3,"minecraft:iron_ingot":64}
            custom.write_text(json.dumps({"version":1,"recipes":{"refit/satchel_contact":{"materials":materials}}}),encoding="utf8")
        if step in ("prices","rapid"):
            custom.write_text(json.dumps({"version": 1, "field":{"nano_gl":{"bounce_ticks":10}},
                "recipes":{"ammo/short_fuse":{"materials":{"minecraft:iron_ingot":3}},
                           "ammo/trajectory_module":{"materials":{"minecraft:lapis_lazuli":3}},
                           "refit/satchel_contact":{"materials":{"minecraft:diamond":2}}}}),encoding="utf8")
        if step in ("fuse4","fuse10","fuse120"):
            custom.write_text(json.dumps({"version": 1, "field": {"nano_gl": {"bounce_ticks": int(step[4:])}}}), encoding="utf8")
        if "balanceoff" in flags:
            custom.write_text(json.dumps({"version": 1, "field": {
                "shock_grenade": {"slow_level": 0}, "mkap97": {"wave_gap_ticks": 0}}}), encoding="utf8")
        if legacy:
            custom.write_text(json.dumps(override), encoding="utf8")
        if step=="migrate":
            meta = game / "tacz/rf2_armory/assets/rf2/gunpack_info.json"
            require(json.loads(meta.read_text("utf8"))["version"].startswith("1.1."), "Not a 1.1 export")
            world=game/"saves"/("rf2qa"+self.nonce)
            require((world/"level.dat").is_file(),"No saved old world")
            shutil.copytree(world,self.work/"before-world")
            shutil.copytree(game/"config", self.work/"before-config")
        if "upgrade" in flags:
            meta = game / "tacz/rf2_armory/assets/rf2/gunpack_info.json"
            require(json.loads(meta.read_text("utf8"))["version"] == "1.0.0", "Unexpected old pack")
            world=game/"saves"/("rf2qa"+self.nonce)
            require((world/"level.dat").is_file(),"Missing 1.0 world")
            shutil.copytree(world,self.work/"before-world")
            shutil.copytree(game/"config",self.work/"before-config")
        if self.opt.case=="upgrade6":
            if step!="table6":
                require((game/"saves"/("rf2qa"+self.nonce)/"level.dat").is_file(),"Lost alpha.6 save")
                version=json.loads((game/"tacz/rf2_armory/assets/rf2/gunpack_info.json").read_text("utf8"))["version"]
                require(version==("1.2.0-alpha.6" if step=="retrofit7" else "1.2.0"),"Wrong workbench source world")
            self.compile(game,step=="table6",[HERE/"carry"/"Carry.java"])
        elif self.opt.case=="carry":
            if step=="carry3":
                custom.write_text(json.dumps(override),encoding="utf8")
            else:
                require(json.loads(custom.read_text("utf8"))==override,"Changed old config")
                require((game/"saves"/("rf2qa"+self.nonce)/"level.dat").is_file(),"Lost old world")
                version=json.loads((game/"tacz/rf2_armory/assets/rf2/gunpack_info.json").read_text("utf8"))["version"]
                require(version==("1.2.0-alpha.3" if step=="stack4" else "1.2.0"),"Unexpected carry version")
            self.compile(game,step=="carry3",[HERE/"carry"/"Carry.java"])
        else:self.compile(game, legacy, [HERE/"incompatible"/"Decline.java",HERE/"probe"/"Loopback.java"] if incompatible else None)
        world = "rf2qa" + self.nonce
        create(game, game / "saves" / world, port is not None)
        if step in ("crowd","crowdcheck"):
            prefs=game/"options.txt"
            prefs.write_text(prefs.read_text().replace("maxFps:60","maxFps:240"))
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
        guest = role in ("guest","viewerB")
        # Viewer sessions must match the loopback server's offline player IDs.
        # FTB Teams identifies its local member by the launch profile, not the
        # UUID in the play packet. Keep the single-player world identity intact.
        ident = ("712f03d9345c3527bfa76448b8d824bb" if guest else
                 "91d72d0bfda432368b4c5dbe779ca6d9" if spectator else "00000000000040008000000000000001")
        args += ["-cp", join(self.cp), self.profile["mainClass"], "--username",
                 "RF2Pilot" if guest else "RF2QA", "--version", "1.20.1", "--gameDir", str(game),
                 "--assetsDir", str(self.opt.minecraft/"assets"), "--assetIndex", "5", "--uuid", ident,
                 "--accessToken", "0", "--width", "1280" if step in ("crowd","crowdcheck") else "1600" if self.opt.case in ("impact","impact7","station","rack","travel","drums","hands","rotor","guide","guide4","modules","panels","gallery","ward","kit","sightline","lanes","batch") else "960" if step in ("compact","loadout","pocket","handover","batchsmall","dense") else "800",
                 "--height", "720" if step in ("crowd","crowdcheck") else "900" if self.opt.case in ("impact","impact7","station","rack","travel","drums","hands","rotor","guide","guide4","modules","panels","gallery","ward","kit","sightline","lanes","batch") else "720" if step in ("compact","loadout","pocket","handover","batchsmall","dense") else "480"]
        if not spectator:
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
                                  creationflags=subprocess.CREATE_NO_WINDOW, timeout=3100 if step=="crowd" else 390)
        body = path.read_text("utf8", errors="replace")
        require(proc.returncode == 0 and "RFTEST PASS" in body and "RFTEST FAIL" not in body, path)
        if spectator and "ftb" in flags:
            require("was not found in the known players list" not in body,"FTB client failed to identify itself")
        if incompatible:
            require("REJECTED" in body and "connected to a modded server" not in body.lower(), "Expected an incompatible connection")
            print(step, "PASS protocol mismatch", flush=True)
            return
        folder = game / "tacz/rf2_armory"
        files = {p.relative_to(folder).as_posix(): digest(p.read_bytes()) for p in folder.rglob("*") if p.is_file()}
        with ZipFile(selected) as jar:
            prefix = "packs/rf2_armory/"
            expected = {p[len(prefix):]: digest(jar.read(p)) for p in jar.namelist()
                        if p.startswith(prefix) and not p.endswith("/")}
        require(expected and files == expected, "Pack export mismatch in "+str(game))
        if "upgrade" in flags:
            require(json.loads(custom.read_text("utf8")) == override, "Changed the user's override")
        if step=="migrate":
            old=(self.work/"legacy11.log").read_text("utf8",errors="replace")
            a=re.search(r"Legacy11 (\S+) side=(\d) remaining=(\d+)",old)
            b=re.search(r"OLDLOADED (\S+) side=(\d) remaining=(\d+)",body)
            require(a and b and a.groups()[:2]==b.groups()[:2] and 0<=int(a.group(3))-int(b.group(3))<=8,"Timed device was replaced or reset")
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
            cases = {"upgrade6":["table6","retrofit7","restore7"],"station":["station","restation"],"carry":["carry3","stack4","reopen4"],"falling":["fallstart","fallresume"],"upgrade11":["legacy11","migrate","revisit"],"saved": ["cover savecase", "cover reuse"], "upgrade": ["legacy", "upgrade range"]}
            for step in cases.get(self.opt.case, [self.opt.case]):
                self.play(step)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("case", choices=CASES)
    parser.add_argument("--minecraft", type=resolved, required=True)
    parser.add_argument("--profile", default=PROFILE)
    parser.add_argument("--jdk", type=resolved, required=True)
    parser.add_argument("--tacz", type=resolved, required=True)
    parser.add_argument("--jar", type=resolved, default=ROOT / "RF2-Armory-1.2.0.jar")
    parser.add_argument("--extra", nargs="+", type=resolved, default=[])
    parser.add_argument("--work", type=resolved, help="Parent directory for a new QA subfolder")
    parser.add_argument("--stable", type=resolved)
    parser.add_argument("--shader",type=resolved,help="Optional local Oculus shader ZIP for the guide test")
    parser.add_argument("--settings", type=resolved, help="Editor test fixture only")
    parser.add_argument("--ignore", action="store_true")
    parser.add_argument("--film",action="store_true",help="Record impact, station or ward frames within the test world")
    parser.add_argument("--locales", action="store_true",help="Capture the ten UI locales in pocket or loadout")
    if os.name != "nt":
        parser.error("This runner needs the merged 1.20.1 Forge Windows profile")
    Run(parser.parse_args()).run()
