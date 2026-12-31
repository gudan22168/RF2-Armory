"""Forge dedicated server and two independent test clients, loopback only.
Use an installed 47.4.29 server whose EULA has already been accepted by the operator.
The fixture never changes the installation, opens a public port, or joins a real server.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import re
import shutil
import socket
import subprocess
import time

from flat import create
from run import Run, HERE, ROOT, FORGE, PROFILE, digest, resolved, require


class Dedicated(Run):
    def prepare(self):
        base=self.opt.server
        launch=base/"libraries"/"net/minecraftforge/forge"/FORGE/"win_args.txt"
        require(re.search(r"(?im)^eula=true\s*$",(base/"eula.txt").read_text("utf8")), "Use your existing accepted server install")
        require(launch.is_file(),"Need Forge server libraries")
        self.srv=game=self.work/"server"
        for folder in ("tmp","config","mods","defaultconfigs"):
            (game/folder).mkdir(exist_ok=True,parents=True)
        shutil.copyfile(base/"eula.txt", game/"eula.txt")
        jar=self.opt.stable if self.opt.case=="oldserver" else self.opt.jar
        shutil.copyfile(jar,game/"mods/rf2.jar")
        shutil.copyfile(self.opt.tacz,game/"mods/tacz.jar")
        for i,other in enumerate(self.opt.extra):
            shutil.copyfile(other,game/"mods"/f"optional-{i}.jar")
        (game/(".rf2-"+self.nonce)).touch()
        (game/"config/fml.toml").write_text("versionCheck = false\n")
        (game/"config/tacz-common.toml").write_text(
            "[ammo]\nIgnoreTeamFriendlyFire = false\nExplosiveAmmoDestroysBlock = false\nExplosiveAmmoKnockBack = true\nIgniteEntity = true\n")
        if self.opt.transfers:
            # Only the server receives this speed. Clients must use the S2C profile.
            (game/"config/rf2-armory.json").write_text('{"version":1,"guns":{"nano_gl":{"speed":25}}}',encoding="utf8")
        create(game,game/"world",True)
        (game/"server.properties").write_text(
            f"server-ip=127.0.0.1\nserver-port={self.port}\nonline-mode=false\nenforce-secure-profile=false\n"
            "enable-query=false\nenable-rcon=false\nprevent-proxy-connections=false\nnetwork-compression-threshold=256\n"
            "allow-flight=true\nview-distance=5\nsimulation-distance=5\nspawn-protection=0\nspawn-monsters=true\n"
            "max-players=2\nmotd=Local fixture\npvp=true\ndifficulty=normal\n")
        if self.opt.case=="network":
            sources=[HERE/"probe"/(name+".java") for name in ("Range","Bench","ContactTrial","Bank","FuseTrial","TestDelay")]
            self.compile(game,False,sources+sorted((HERE/"server").glob("*.java")))
        args=["-Xms512m","-Xmx2500m","-XX:ActiveProcessorCount=5","-Dfile.encoding=UTF-8",
              "-Djava.io.tmpdir="+(game/"tmp").as_posix(),"-Duser.home="+game.as_posix(),
              "-Djava.net.preferIPv4Stack=true","-Drf2.qa.session="+self.nonce,"-Drf2.lab="+",".join(self.flags)]
        for token in launch.read_text("utf8").split():
            if token=="-DlibraryDirectory=libraries":
                token="-DlibraryDirectory="+(base/"libraries").as_posix()
            else:
                token=token.replace("libraries/",(base/"libraries").as_posix()+"/")
            args.append(token)
        args.append("nogui")
        (game/"server-args.txt").write_text("\n".join('"'+s+'"' for s in args),encoding="mbcs")
        self.path=self.work/"dedicated.log"
        self.header="BUILD "+digest(jar.read_bytes())+"\nSERVER "+FORGE+" "+self.opt.case+" "+" ".join(self.flags)+"\n"

    def wait(self,flag,deadline):
        while True:
            report=self.path.read_text("utf8",errors="replace")
            require("RFTEST FAIL" not in report,report[report.find("RFTEST FAIL"):][:280])
            if flag in report:return
            require(self.server.poll() is None and time.monotonic()<deadline,str(self.path)+" waiting for "+flag)
            time.sleep(.5)

    def run(self):
        with socket.socket() as sock:
            sock.bind(("127.0.0.1",0))
            self.port=sock.getsockname()[1]
        if self.opt.delay:
            require(self.opt.case=="network","Play messages only")
            self.flags.append("delay80")
        if self.opt.transfers:
            require(self.opt.case=="network","Transfers require two play clients")
            self.flags.append("transfers")
        self.prepare()
        with self.path.open("w",encoding="utf8") as out:
            out.write(self.header);out.flush()
            args=[self.opt.jdk/"bin/java.exe","@server-args.txt"]
            self.server=subprocess.Popen(args, cwd=self.srv, stdin=subprocess.PIPE, stdout=out,
                                         stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
            try:
                self.wait('For help, type "help"',time.monotonic()+145)
                require("127.0.0.1:"+str(self.port) in self.path.read_text("utf8",errors="replace"),"loopback binding")
                print("Dedicated 127.0.0.1 ready",flush=True)
                if self.opt.case=="network":
                    with ThreadPoolExecutor(max_workers=2) as pool:
                        def first():
                            self.play("viewer alpha","viewerA",self.port)
                            self.play("viewer return","viewerA",self.port)
                        # Offset cold starts. Both clients still share every in-world phase.
                        # Do not mistake a login timeout for a successful mismatch check.
                        pilot=pool.submit(first)
                        time.sleep(5)
                        tasks=[pilot,pool.submit(self.play,"viewer bravo","viewerB",self.port)]
                        for task in tasks:task.result()
                    self.wait("RFTEST PASS",time.monotonic()+15)
                else:
                    self.play("decline","viewerA",self.port)
                    lines=self.path.read_text("utf8",errors="replace")
                    client=(self.work/"decline.log").read_text("utf8",errors="replace")
                    require("rf2_reticles:paired" in client+lines and "rejected" in (client+lines).lower() and
                            "logged in with entity" not in lines,"Expected RF2 protocol refusal")
            finally:
                if self.server.poll() is None:
                    self.server.stdin.write(b"stop\n");self.server.stdin.flush()
                    try:self.server.wait(timeout=65)
                    except subprocess.TimeoutExpired:
                        self.server.terminate();self.server.wait(timeout=15)
                        raise
                self.server.stdin.close()
        require(self.server.returncode==0, self.path)
        print(self.opt.case,"PASS dedicated server stopped",flush=True)


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("case",choices=("network","oldclient","oldserver"))
    for key in ("minecraft","server","tacz","work","jdk"):
        parser.add_argument("--"+key, type=resolved, required=True)
    parser.add_argument("--profile",default=PROFILE)
    parser.add_argument("--extra", nargs="+",type=resolved,default=[])
    parser.add_argument("--jar",type=resolved,default=ROOT/"RF2-Armory-1.2.0.jar")
    parser.add_argument("--stable",type=resolved)
    parser.add_argument("--transfers",action="store_true",help="Also switch sides midflight and replay conversions at one bench")
    parser.add_argument("--delay",action="store_true",help="Hold each local play message on client B and its server connection for 80 ms")
    parser.set_defaults(ignore=False,settings=None)
    args=parser.parse_args()
    if args.case!="network":require(args.stable and digest(args.stable.read_bytes())=='fca142014df26438c8a61f452d754d2215c994573cd5497267e9b50798edaedc',"Supply the original alpha.6 JAR")
    Dedicated(args).run()
