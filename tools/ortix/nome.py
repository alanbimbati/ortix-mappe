#!/usr/bin/env python3
"""Mette il nome Ortix Mappe nei testi di Vela (values e values-it) e corregge quelli che parlano di
Google come fonte. Si puo' rilanciare dopo ogni unione con Vela: cio' che e' gia' a posto non cambia.

    python3 tools/ortix/nome.py            # applica
    python3 tools/ortix/nome.py --elenca   # mostra dove resta il nome Vela
"""
import re, sys

RADICE = __file__.rsplit("/tools/", 1)[0] + "/app/src/main/res/"
# I dati dei luoghi sono davvero preparati da Vela: li' il nome resta, come attribuzione.
RESTA = {"settings_places_source_open", "settings_places_source_open_hint", "settings_places_source_both_hint",
         "settings_places_source_no_google", "settings_places_source_more_title", "settings_places_source_more_body",
         "settings_offline_places_with_downloads_hint", "settings_map_look_hint", "settings_project_github_button",
         "car_alt_gearslip"}
# Testi interi: (inglese, italiano).
TESTI = {
    "app_name": ("Ortix Mappe", None),
    "settings_map_look_liberty": ("Ortix", "Ortix"),
    "settings_map_look_hint": (
        "Ortix is OpenFreeMap\\'s Liberty style with the colors, icons and road widths made by Vela. The others are OpenFreeMap\\'s Bright, Positron, Fiord and Black.",
        "Ortix è lo stile Liberty di OpenFreeMap con colori, icone e larghezze delle strade preparati da Vela. Gli altri sono gli stili Bright, Positron, Fiord e Black di OpenFreeMap."),
    "root_offline_body": (
        "Search, places and directions come from open online services, so with no signal only downloaded regions work. Download one now so you are covered.",
        "Ricerca, luoghi e percorsi arrivano da servizi aperti in rete: senza segnale funzionano solo le regioni scaricate. Scaricane una ora per non restare scoperto."),
    "place_avoid_not_honored": (
        "These routes may still use tolls, highways, or ferries: the open online router cannot avoid them. In a downloaded region they are avoided offline.",
        "Questi percorsi potrebbero comunque includere pedaggi, autostrade o traghetti: il servizio aperto in rete non può evitarli. In una regione scaricata vengono evitati anche senza rete."),
    "welcome_feature_private_body": (
        "No account, no ads, no analytics and no server of ours.",
        "Nessun account, nessuna pubblicità, nessuna statistica e nessun server nostro."),
}
VOCE = [("Vela Voice mic", "Ortix voice mic"), ("Vela Voice", "Ortix voice"), ("Vela voice", "Ortix voice"),
        ("Vela\\'s own voice", "The Ortix voice"), ("micro Vela Voice", "microfono della voce Ortix"),
        ("Micro Vela Voice", "Microfono della voce Ortix"), ("Voce Vela", "Voce Ortix"), ("voce Vela", "voce Ortix"),
        ("La voce di Vela", "La voce Ortix"), ("le voci di Vela", "le voci dell\\'app"), ("Vela Maps", "Ortix Mappe")]


def applica(file, lingua):
    testo = open(file, encoding="utf-8").read()

    def voce(m):
        apre, nome, dentro, chiude = m.groups()
        fisso = TESTI.get(nome, (None, None))[lingua]
        if fisso:
            return apre + fisso + chiude
        if nome in RESTA:
            return m.group(0)
        for a, b in VOCE:
            dentro = dentro.replace(a, b)
        return apre + re.sub(r"\bVela\b", "Ortix Mappe", dentro) + chiude

    nuovo = re.sub(r'(<string name="([^"]+)"[^>]*>)(.*?)(</string>)', voce, testo, flags=re.S)
    nuovo = re.sub(r'(<item quantity="[^"]+">)()(.*?)(</item>)', voce, nuovo, flags=re.S)
    if "--elenca" in sys.argv:
        for n, riga in enumerate(nuovo.splitlines(), 1):
            if "Vela" in riga and "<!--" not in riga:
                print(f"{file[len(RADICE):]}:{n}: {riga.strip()[:150]}")
    elif nuovo != testo:
        open(file, "w", encoding="utf-8").write(nuovo)


applica(RADICE + "values/strings.xml", 0)
applica(RADICE + "values-it/strings.xml", 1)
