#!/usr/bin/env python3
"""Comandi per provare un'app nell'emulatore indicato da ORTIX_SERIALE. Solo luoghi pubblici o finti."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

SERIALE = os.environ.get("ORTIX_SERIALE", "emulator-5594")
ADB = os.path.expanduser("~/Android/Sdk/platform-tools/adb")


def adb(*a, dopo=60):
    return subprocess.run([ADB, "-s", SERIALE, *a], capture_output=True, text=True, timeout=dopo).stdout


def sh(comando, dopo=60):
    return adb("shell", comando, dopo=dopo)


def nodi():
    """Testi visibili: (testo, id, riquadro)."""
    for _ in range(6):
        x = sh("uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; cat /data/local/tmp/ui.xml; rm -f /data/local/tmp/ui.xml")
        if x.startswith("<?xml"):
            break
        time.sleep(0.3)
    else:
        return []
    r = []
    for n in ET.fromstring(x).iter("node"):
        t = n.get("text") or n.get("content-desc")
        if t or n.get("class", "").endswith("EditText"):
            r.append((t or "", n.get("resource-id").split("/")[-1], [int(v) for v in re.findall(r"\d+", n.get("bounds"))]))
    return r


def testi():
    return [n[0] for n in nodi()]


def aspetta(regola, secondi=15):
    fine = time.time() + secondi
    while True:
        for n in nodi():
            if re.search(regola, n[0], re.I):
                return n
        if time.time() > fine:
            raise LookupError(f"non trovo {regola!r} in {testi()}")
        time.sleep(0.3)


def tocca(regola, secondi=15):
    x1, y1, x2, y2 = aspetta(regola, secondi)[2]
    sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(0.6)


def posizione(lat, lng):
    adb("emu", "geo", "fix", str(lng), str(lat))


def foto(file):
    with open(file, "wb") as f:
        f.write(subprocess.run([ADB, "-s", SERIALE, "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
