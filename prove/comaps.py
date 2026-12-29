#!/usr/bin/env python3
"""Cerca in CoMaps, dentro l'emulatore, gli indirizzi di prove/riferimenti.csv.

uso: python3 -B prove/comaps.py <uscita.jsonl> <cartella delle foto> [righe da cercare, per esempio 2,10,11]
CoMaps deve essere installata con le mappe delle zone già scaricate. Senza rete.
Scrive per ogni indirizzo i risultati letti sullo schermo e, se il numero c'è, la foto della scheda, con le coordinate.
"""
import csv, difflib, json, os, re, sys, time, unicodedata, urllib.parse
from emulatore import foto, nodi, sh

QUI = os.path.dirname(os.path.abspath(__file__))


def righe():
    return list(csv.DictReader(open(os.path.join(QUI, "riferimenti.csv"), encoding="utf-8"), delimiter=";"))


def domanda(r):
    return re.sub(r"\s+", " ", r["indirizzo"].replace(",", " ")).strip() + " " + r["comune"]


def numero(indirizzo):
    """'Via Dell' Ala, 15/D' -> '15d'"""
    m = re.search(r"(\d+)\s*[/ -]?\s*([A-Za-z]?|bis|ter)\s*$", indirizzo.strip())
    return (m.group(1) + m.group(2)).lower() if m else None


def risultati():
    out = []
    for testo, ident, riquadro in nodi():
        if ident == "title" and riquadro[0] < 100:
            out.append({"titolo": testo, "zona": "", "riquadro": riquadro})
        elif ident == "region" and out:
            out[-1]["zona"] = testo
    return out


def parole(t):
    t = "".join(c for c in unicodedata.normalize("NFD", t.lower()) if not unicodedata.combining(c))
    return [w for w in re.findall(r"[a-z]{3,}", t) if w not in ("via", "viale", "piazza", "strada", "del", "della", "dell", "dei", "delle", "degli")]


def di_troppo(chiesta, trovata):
    """Quante parole in più ha la via trovata («Giuseppe» in via Giuseppe Mazzini), None se è un'altra via."""
    c, t = parole(chiesta), parole(trovata)
    if not c or not all(any(w[:5] == v[:5] or difflib.SequenceMatcher(None, w, v).ratio() > 0.85 for v in t) for w in c):
        return None
    return len(t) - len(c)


def trova(ris, n, r, perfetta=False):
    """La via col numero sta nel titolo («Via Roma, 12») o nella zona («Perugia, Via dell'Ala, 15d, Umbria»)."""
    luoghi = [r["comune"].lower()] + [w for w in parole(r["frazione"])[:1]]
    trovati = []
    for x in ris:
        pezzi = (x["titolo"] + "," + x["zona"]).split(",")
        for via, civico in zip(pezzi, pezzi[1:]):
            if re.sub(r"[\s/]", "", civico).lower() == n and any(z in x["zona"].lower() for z in luoghi):
                k = di_troppo(r["indirizzo"], via)
                if k is not None and (k == 0 or not perfetta):
                    trovati.append((k, len(trovati), x))
    return min(trovati)[2] if trovati else None


def main():
    tutte = righe()
    centro = {}
    for r in tutte:
        centro.setdefault(r["comune"], (r["lat"], r["lng"]))
    with open(sys.argv[1], "a", encoding="utf-8") as f:
        fatti = sum(1 for _ in open(sys.argv[1], encoding="utf-8"))
        solo = [int(x) for x in sys.argv[3].split(",")] if len(sys.argv) > 3 else range(len(tutte))
        for i in list(solo)[fatti:]:
            r = tutte[i]
            q = domanda(r); lat, lng = centro[r["comune"]]
            sh(f"am start -a android.intent.action.VIEW -d 'cm://search?query={urllib.parse.quote(q)}&cll={lat},{lng}&locale=it' -p app.comaps")
            prima, uguali, fine = None, 0, time.time() + 15
            time.sleep(1.5)
            while time.time() < fine and uguali < 2:
                ora = risultati(); chiave = [(x["titolo"], x["zona"]) for x in ora]
                uguali = uguali + 1 if chiave and chiave == prima else 0
                prima = chiave
                if trova(ora, numero(r["indirizzo"]), r, True): break
                time.sleep(0.4)
            n = numero(r["indirizzo"]); esatto = trova(ora, n, r)
            punto = None
            if esatto:
                a, b, c, d = esatto["riquadro"]
                sh(f"input tap {(a + c) // 2} {(b + d) // 2}"); time.sleep(1.5)
                sh("input swipe 540 1900 540 900 250"); time.sleep(1.5)
                # Con la mappa animata uiautomator non risponde: le coordinate si leggono dalla foto della scheda.
                foto(os.path.join(sys.argv[2], f"comaps-{i:02d}.png")); punto = f"comaps-{i:02d}.png"
                sh("input keyevent 4"); time.sleep(0.5)
            f.write(json.dumps({"i": i, "cercato": q, "numero": n, "esatto": esatto and [esatto["titolo"], esatto["zona"]], "punto": punto,
                                "risultati": [[x["titolo"], x["zona"]] for x in ora][:6]}, ensure_ascii=False) + "\n"); f.flush()


if __name__ == "__main__":
    main()
