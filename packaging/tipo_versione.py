#!/usr/bin/env python3
"""Dice se un numero di versione è quello di una stabile o di una beta.

Dalla 2.0 una stabile ha due numeri (2.0, 2.1) e una beta tre: <ultima stabile>.N, da 1 in su (2.0.1, 2.0.2).
macOS non accetta più di tre numeri, quindi così anche le beta hanno il DMG. Nella serie 1 erano tre e quattro
(1.0.67, 1.0.67.04). Una beta si numera sempre sull'ultima stabile e mai sulla prossima, o verrebbe dopo di lei.
Dalla 2.0 niente zeri iniziali: 2.01 e 2.1 per il controllo degli aggiornamenti sono lo stesso numero.

Lo usano release.yml, sourceforge.yml e gli script di pubblicazione. La stessa regola nel programma è
Aggiornamenti.isVersioneIntermedia: chi cambia questa cambia anche quella.

Uso: python3 packaging/tipo_versione.py <versione>
Stampa "stabile" o "beta" (uscita 0), altrimenti il motivo su stderr (uscita 1).
"""
import re
import sys

N = r'(?:0|[1-9][0-9]*)'
DA_2 = r'(?:[2-9]|[1-9][0-9]+)'
FORME = (
    ('stabile', rf'{DA_2}\.{N}'),
    ('beta', rf'{DA_2}\.{N}\.[1-9][0-9]*'),
    ('stabile', rf'1\.{N}\.{N}'),
    ('beta', rf'1\.{N}\.{N}\.[0-9]+'),
)


def tipo(versione):
    """'stabile', 'beta' o None se il numero non segue la regola."""
    return next((t for t, forma in FORME if re.fullmatch(forma, versione)), None)


def main():
    if len(sys.argv) != 2:
        print(__doc__, file=sys.stderr)
        return 1
    t = tipo(sys.argv[1])
    if t is None:
        print(f'{sys.argv[1]!r} non e\' un numero di versione valido: dalla 2.0 una stabile ha due numeri (2.1) e una '
              'beta tre, da 1 in su (2.0.1), senza zeri iniziali', file=sys.stderr)
        return 1
    print(t)
    return 0


if __name__ == '__main__':
    sys.exit(main())
