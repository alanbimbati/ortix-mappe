#!/usr/bin/env python3
"""Pesa l'archivio di ogni regione, con le stesse tabelle di ArchivioSqlite, e scrive Misure.kt.
Uso: pesi.py <cartella dei .tsv di PesiTest> <cartella temporanea> <Misure.kt>"""
import glob, math, os, sqlite3, sys
righe, temp, uscita = sys.argv[1:4]
voci = []
for f in sorted(glob.glob(os.path.join(righe, '*.tsv'))):
    codice = os.path.basename(f)[:-4]; db = os.path.join(temp, codice + '.db')
    if os.path.exists(db): os.remove(db)
    c = sqlite3.connect(db); c.executescript('''PRAGMA page_size=4096; PRAGMA journal_mode=OFF; PRAGMA synchronous=OFF;
      CREATE TABLE strada(id INTEGER PRIMARY KEY, istat TEXT NOT NULL, nome TEXT NOT NULL, localita TEXT NOT NULL, civici BLOB NOT NULL);
      CREATE TABLE parola(p TEXT, s INTEGER, PRIMARY KEY(p,s)) WITHOUT ROWID;
      CREATE TABLE cella(k INTEGER, s INTEGER, PRIMARY KEY(k,s)) WITHOUT ROWID;''')
    nota = None
    with open(f, encoding='utf8', newline='\n') as r:
        for x in r:
            v = x.rstrip('\n').split('\t')
            if v[0] == 'S': c.execute('INSERT INTO strada VALUES(?,?,?,?,?)', (int(v[1]), v[2], v[3], v[4], bytes.fromhex(v[5])))
            elif v[0] == 'P': c.execute('INSERT OR IGNORE INTO parola VALUES(?,?)', (v[1], int(v[2])))
            elif v[0] == 'C': c.execute('INSERT OR IGNORE INTO cella VALUES(?,?)', (int(v[1]), int(v[2])))
            else: nota = [int(n) for n in v[1:]]
    c.execute('CREATE INDEX strada_comune ON strada(istat)'); c.commit(); c.close()
    peso = os.path.getsize(db); os.remove(db)
    voci.append((codice, math.ceil(nota[2] / 1e6), math.ceil(peso / 1e6), nota[0], nota[1]))
    print(codice, 'zip', nota[2], 'archivio', peso, 'civici', nota[0], 'con posizione', nota[1], 'scartate', nota[3])
with open(uscita, 'w', encoding='utf8') as o:
    o.write('package it.ortix.mappe.civici\n\n/** Codice: MB da scaricare, MB occupati, civici, civici con posizione. Edizione [Regioni.EDIZIONE]. */\n'
            'internal val MISURE: Map<String, IntArray> = mapOf(\n' + ''.join(f'    "{c}" to intArrayOf({s}, {o_}, {n}, {p}),\n' for c, s, o_, n, p in voci) + ')\n')
