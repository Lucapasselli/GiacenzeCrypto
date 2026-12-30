#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Ricava il testo leggibile di un documento di prassi che l'archivio ha solo come
scansione, dalla banca dati ufficiale del Ministero dell'economia e delle finanze
(Documentazione Economica e Finanziaria, def.finanze.it).

Serve per i documenti anteriori alle pubblicazioni in PDF dell'Agenzia delle
entrate: la Gazzetta Ufficiale del 1998 e' una scansione senza testo, quindi non si
puo' cercare. Il file ufficiale resta la scansione; quello prodotto qui e' un
**derivato**, sta in una sottocartella ``Testo/`` e lo dichiara nelle prime righe.

Il testo non viene cambiato: si tolgono i collegamenti della banca dati, gli spazi
ripetuti e gli a capo a meta' riga, e i titoli dei paragrafi numerati diventano
titoli di Markdown. Un titolo si riconosce perche' comincia come una voce del
sommario che apre il documento, mai a orecchio.

``testi_prassi.json`` e' una lista di oggetti con questi campi:

  out         file da scrivere, relativo a Normativa/
  file        il file ufficiale (la scansione) di cui questo e' il testo
  titolo      titolo per esteso
  url         la pagina di def.finanze.it
  data        data del documento, ISO AAAA-MM-GG
  argomenti   elenco di etichette tematiche, come in elenco_prassi.json

Uso:  python3 testo_prassi.py
"""

import html
import json
import os
import re
import urllib.request

UA = ("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/126.0 Safari/537.36")
QUI = os.path.dirname(os.path.abspath(__file__))
RADICE = os.path.dirname(QUI)
NUMERO = re.compile(r"^(?:Capitolo [IVX]+\b|\d+(?:\.\d+)+)")


def testo_della_pagina(pagina):
    """Il documento e' dentro uno script della pagina, come stringa JavaScript."""
    i = pagina.index("var xmlParteUnica")
    i = pagina.index("'", i) + 1
    m = re.compile(r"(?:[^'\\]|\\.)*", re.S).match(pagina, i)
    s = re.sub(r"\\(.)", lambda c: {"n": "\n", "r": "", "t": " "}.get(c.group(1), c.group(1)), m.group(0), flags=re.S)
    corpo = re.search(r"<testo>\s*<!\[CDATA\[(.*?)\]\]>\s*</testo>", s, re.S).group(1)
    corpo = re.sub(r"<br\s*/?>", "\n", corpo)
    return html.unescape(re.sub(r"</?[A-Za-z][^>]*>", "", corpo))


def pulito(s):
    return re.sub(r"\s+", " ", s).strip()


def paragrafi(testo):
    """Un paragrafo comincia dove la riga rientra di almeno quattro spazi, o dopo una riga vuota."""
    fuori, ora = [], []
    for riga in testo.split("\n"):
        rientra = len(riga) - len(riga.lstrip()) >= 4
        if (not riga.strip() or rientra or NUMERO.match(riga.strip())) and ora:
            fuori.append(pulito(" ".join(ora)))
            ora = []
        if riga.strip():
            ora.append(riga.strip())
    if ora:
        fuori.append(pulito(" ".join(ora)))
    return [p for p in fuori if p]


def diviso(paragrafo, titolo):
    """
    Il titolo e quello che lo segue nello stesso paragrafo: qualche volta il testo
    comincia sulla riga del titolo. Dove finisce lo dice il sommario, che puo' avere
    qualche parola diversa: conta l'ultima.
    """
    parole, attese = paragrafo.split(" "), titolo.split(" ")
    ultima = attese[-1].strip(".,)").lower()
    for scarto in (0, 1, -1, 2, -2, 3, -3):
        n = len(attese) + scarto
        if 0 < n <= len(parole) and parole[n - 1].strip(".,)").lower() == ultima:
            return " ".join(parole[:n]), " ".join(parole[n:])
    return paragrafo, ""


def main():
    with open(os.path.join(QUI, "testi_prassi.json"), encoding="utf-8") as f:
        voci = json.load(f)
    for v in voci:
        req = urllib.request.Request(v["url"], headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=180) as r:
            testo = testo_della_pagina(r.read().decode("iso-8859-1"))
        p = paragrafi(testo)
        # Il sommario finisce dove i numeri ricominciano dal primo
        primo = next(x for x in p if re.match(r"\d+(\.\d+)+ ", x)).split(" ")[0]
        inizio = [i for i, x in enumerate(p) if x.split(" ")[0] == primo]
        sommario = {x.split(" ")[0]: x for x in p[:inizio[1]] if re.match(r"\d+(\.\d+)+ ", x)}
        righe, titoli = [], 0
        for i, x in enumerate(p):
            numero = x.split(" ")[0]
            titolo = i >= inizio[1] - 1 and (numero in sommario or re.match(r"Capitolo [IVX]+ ", x))
            titoli += bool(titolo)
            if not titolo:
                righe.append(x)
                continue
            t, resto = diviso(x, sommario.get(numero, x))
            righe.append("## " + t)
            if resto:
                righe.append(resto)
        intestazione = [
            f"# {v['titolo']}", "",
            "> **Testo derivato, senza valore ufficiale.** Il documento ufficiale e' la Gazzetta Ufficiale,",
            f"> nell'archivio come `{v['file']}`, che e' una scansione.",
            f"> Il testo viene dalla banca dati del Ministero dell'economia e delle finanze: {v['url']}",
            "> Le parole non sono cambiate. Sono stati tolti i collegamenti, gli spazi ripetuti e gli a capo a meta' riga.", ""]
        dest = os.path.join(RADICE, v["out"])
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "w", encoding="utf-8") as f:
            f.write("\n".join(intestazione) + "\n" + "\n\n".join(righe) + "\n")
        print(f"-> {v['out']}  {len(p)} paragrafi, {titoli} titoli, {sum(map(len, p))} caratteri")


if __name__ == "__main__":
    main()
