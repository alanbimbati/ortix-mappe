#!/usr/bin/env python3
"""Elenca i siti contattati in una cattura dell'emulatore (`emulator -tcpdump file.pcap`).
Legge le domande DNS e il nome del sito in chiaro nell'avvio di TLS. Uso: traffico.py file.pcap
Per una sola app, sull'emulatore con adb root:
  iptables -I OUTPUT -m owner --uid-owner <uid> -j NFLOG --nflog-group 7   (e ip6tables)
  tcpdump -i nflog:7 -w /data/local/tmp/app.pcap"""
import collections
import re
import struct
import sys

GOOGLE = re.compile(r"(^|\.)(google|googleapis|gstatic|ggpht|googleusercontent|gvt\d|youtube|android|1e100|goo|crashlytics|firebaseio|app-measurement)\.", re.I)


def pacchetti(f):
    d = open(f, "rb").read()
    e = "<" if d[:4] in (b"\xd4\xc3\xb2\xa1", b"\x4d\x3c\xb2\xa1") else ">"
    tipo = struct.unpack(e + "I", d[20:24])[0]
    i = 24
    while i + 16 <= len(d):
        n = struct.unpack(e + "I", d[i + 8:i + 12])[0]
        p = d[i + 16:i + 16 + n]
        i += 16 + n
        yield p[14:] if tipo == 1 else nflog(p) if tipo == 239 else p


def nflog(p):
    """Il pacchetto dentro i campi NFLOG: lunghezza, tipo (9 = dati), valore allineato a 4."""
    i = 4
    while i + 4 <= len(p):
        n, t = struct.unpack("<HH", p[i:i + 4])
        if t == 9:
            return p[i + 4:i + n]
        i += max(4, (n + 3) & ~3)
    return b""


def dns(p):
    i, n = 12, []
    while i < len(p) and p[i]:
        n.append(p[i + 1:i + 1 + p[i]].decode("ascii", "replace"))
        i += 1 + p[i]
    return ".".join(n)


def sni(b):
    try:
        if b[0] != 0x16 or b[5] != 1:
            return None
        i = 43
        i += 1 + b[i]
        i += 2 + struct.unpack(">H", b[i:i + 2])[0]
        i += 1 + b[i]
        fine = i + 2 + struct.unpack(">H", b[i:i + 2])[0]
        i += 2
        while i < fine:
            t, n = struct.unpack(">HH", b[i:i + 4])
            if t == 0:
                k = struct.unpack(">H", b[i + 7:i + 9])[0]
                return b[i + 9:i + 9 + k].decode("ascii") if len(b) >= i + 9 + k else None
            i += 4 + n
    except (IndexError, struct.error, UnicodeDecodeError):
        return None


domande, siti, quic, flussi, altri = (collections.Counter() for _ in range(5))
flussi = {}
for p in pacchetti(sys.argv[1]):
    if not p:
        continue
    v = p[0] >> 4
    if v == 4 and len(p) > 20:
        h, proto, dst, src = (p[0] & 15) * 4, p[9], ".".join(map(str, p[16:20])), p[12:16]
        p = p[:struct.unpack(">H", p[2:4])[0]]
    elif v == 6 and len(p) > 40:
        h, proto, dst, src = 40, p[6], p[24:40].hex(), p[8:24]
    else:
        continue
    t = p[h:]
    if len(t) < 8:
        continue
    sp, dp = struct.unpack(">HH", t[:4])
    if proto == 17:
        if dp == 53:
            domande[dns(t[8:])] += 1
        elif dp == 443:
            quic[dst] += 1
    elif proto == 6 and len(t) >= 20:
        if t[13] & 0x12 == 2:
            altri[f"{dst}:{dp}"] += 1
        c = t[(t[12] >> 4) * 4:]
        k = (src, sp, dst, dp)
        if c and dp == 443 and k not in siti:
            b = flussi.get(k, b"")
            if b is not None:
                b += c
                s = sni(b)
                if s:
                    siti[s] += 1
                flussi[k] = None if s or len(b) > 8000 else b
print("DNS:", *sorted(domande.items()), sep="\n  ")
print("TLS:", *sorted(siti.items()), sep="\n  ")
print("QUIC:", dict(quic))
print("TCP (indirizzo:porta):", *sorted(altri.items()), sep="\n  ")
g = sorted(s for s in set(domande) | set(siti) if GOOGLE.search(s))
print("SITI DI GOOGLE:", g or "nessuno")
