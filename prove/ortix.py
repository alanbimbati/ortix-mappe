#!/usr/bin/env python3
"""Cerca in Ortix Mappe, dentro l'emulatore, gli indirizzi di prove/riferimenti.csv.

uso: python3 -B prove/ortix.py <uscita.jsonl> [riga ...]
Con le righe (da 0) ripete solo quelle, svuotando prima la ricerca e aspettando più a lungo: così non restano risultati di prima.
Servono i civici delle regioni già scaricati nell'app. Le ricerche in rete passano da Photon: una alla volta, con una pausa.
Le coordinate si leggono dal testo di «Condividi».
"""
import json, re, sys, time, urllib.parse
from comaps import domanda, numero, righe
from emulatore import nodi, sh

AVVISI = ("Approssimato", "altra via")


def schede():
    """Le righe dei risultati: ogni scheda finisce col tasto Condividi."""
    out, ora = [], []
    for testo, _, riquadro in nodi():
        if testo == "Condividi":
            out.append({"testi": ora, "condividi": riquadro}); ora = []
        elif testo not in ("Indicazioni", ""):
            ora.append(testo)
    for s in out:
        i = next((k for k, t in enumerate(s["testi"]) if re.search(r"\bk?m · |· (Indirizzo|Address)", t)), 0)
        s["testi"] = s["testi"][max(0, i - 1):]
    return out


def esatta(tutte, n, comune):
    for s in tutte:
        t = " | ".join(s["testi"])
        if any(a in t for a in AVVISI) or comune.lower() not in t.lower():
            continue
        if any(numero(x.split(",")[0]) == n for x in s["testi"][:1]):
            return s
    return None


def cerca(i, r, pulito):
    q = domanda(r)
    if pulito:
        for t, _, (a, b, c, d) in nodi():
            if t == "Cancella ricerca":
                sh(f"input tap {(a + c) // 2} {(b + d) // 2}"); time.sleep(2)
                break
    sh(f"am start -a android.intent.action.VIEW -d 'geo:0,0?q={urllib.parse.quote(q)}' -p it.ortix.mappe")
    time.sleep(6 if pulito else 3)
    prima, ora, uguali, fine = None, [], 0, time.time() + (30 if pulito else 9)
    while time.time() < fine:
        ora = schede(); chiave = [s["testi"] for s in ora]
        uguali = uguali + 1 if chiave and chiave == prima else 0
        if uguali >= (2 if pulito else 1): break
        prima = chiave; time.sleep(1 if pulito else 0.5)
    s = esatta(ora, numero(r["indirizzo"]), r["comune"]); punto = None
    if s:
        a, b, c, d = s["condividi"]
        sh(f"input tap {(a + c) // 2} {(b + d) // 2}"); time.sleep(1.5)
        for t, _, _ in nodi():
            m = re.search(r"mlat=(-?[\d.]+)&mlon=(-?[\d.]+)", t)
            if m: punto = [float(m.group(1)), float(m.group(2))]
        sh("input keyevent 4"); time.sleep(0.4)
    return {"i": i, "cercato": q, "numero": numero(r["indirizzo"]), "esatto": s and s["testi"], "punto": punto,
            "risultati": [x["testi"] for x in ora][:4]}


def main():
    uscita, scelte = sys.argv[1], [int(x) for x in sys.argv[2:]]
    tutte = list(enumerate(righe()))
    with open(uscita, "a", encoding="utf-8") as f:
        fatti = sum(1 for _ in open(uscita, encoding="utf-8"))
        for i, r in [tutte[x] for x in scelte] if scelte else tutte[fatti:]:
            f.write(json.dumps(cerca(i, r, bool(scelte)), ensure_ascii=False) + "\n"); f.flush()


if __name__ == "__main__":
    main()
