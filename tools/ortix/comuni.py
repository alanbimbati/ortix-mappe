#!/usr/bin/env python3
"""Crea core/src/main/resources/it/ortix/mappe/comuni.csv: nome, sigla, centro e raggio di ogni Comune.
Uso: comuni.py <Elenco-comuni-italiani.csv> <Limiti generalizzati Istat .zip> <uscita>. Servono shapely, pyshp, pyproj."""
import csv, io, math, sys, zipfile
import shapefile
from pyproj import Transformer
from shapely.geometry import shape
elenco, limiti, uscita = sys.argv[1:4]
nomi = {r[4]: (r[6], r[14]) for r in csv.reader(io.StringIO(open(elenco, encoding='latin1').read()), delimiter=';') if len(r) > 20 and r[4].isdigit()}
z = zipfile.ZipFile(limiti)
base = next(n for n in z.namelist() if n.split('/')[-1].startswith('Com') and n.endswith('.shp'))[:-4]
r = shapefile.Reader(**{e: io.BytesIO(z.read(f'{base}.{e}')) for e in ('shp', 'dbf', 'shx')}, encoding='utf8')
wgs = Transformer.from_crs(32632, 4326, always_xy=True).transform
righe = []
# Sardegna 2026: l'elenco e ANNCSU hanno codici diversi da quelli dei confini. Si uniscono per nome.
usati = set()
for x in r.iterShapeRecords():
    i = str(x.record['PRO_COM_T']).zfill(6); p = shape(x.shape.__geo_interface__); c = p.representative_point()
    usati.add(i)
    raggio = max(math.dist((c.x, c.y), v) for g in getattr(p, 'geoms', [p]) for v in g.exterior.coords)
    lng, lat = wgs(c.x, c.y); nome, sigla = nomi.get(i, (x.record['COMUNE'], ''))
    punti = f'{lat:.4f};{lng:.4f};{round(raggio)}'
    righe.append((i, nome, sigla, punti))
per_nome = {}
for i, (nome, sigla) in nomi.items():
    if i not in usati: per_nome.setdefault(nome.lower(), []).append((i, nome, sigla))
righe = [q for r in righe for q in ([(*v, r[3]) for v in per_nome[r[1].lower()]] if not r[2] and len(per_nome.get(r[1].lower(), [])) == 1 else [r])]
righe = [';'.join(q) for q in righe]
senza = set(nomi) - {q[:6] for q in righe}
with open(uscita, 'w', encoding='utf8') as f:
    f.write('# Istat, elenco dei Comuni e confini amministrativi al 1 gennaio 2026. Rielaborati da tools/ortix/comuni.py\n' + '\n'.join(sorted(righe)) + '\n')
print(len(righe), 'Comuni; nell elenco senza confine:', len(senza), sorted(senza)[:10])
