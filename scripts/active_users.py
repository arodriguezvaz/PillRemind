#!/usr/bin/env python3
"""Consulta las estadísticas de usuarios activos de PillRemind.

Lee el endpoint privado ``/api/stats`` usando ``PILLREMIND_STATS_TOKEN``
(o ``--token``) y muestra DAU, WAU, MAU y distribución por versión.
No usa dependencias externas: solo la biblioteca estándar.

Uso:
    export PILLREMIND_STATS_TOKEN="..."
    python3 scripts/active_users.py
    python3 scripts/active_users.py --json
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.request
from typing import Any, Sequence

DEFAULT_URL = "https://pillremind.arodriguezvaz.duckdns.org/api/stats"
USER_AGENT = "PillRemind-active-users"


def fetch_stats(url: str, token: str) -> dict[str, Any]:
    """Descarga el JSON de estadísticas desde el servidor."""
    request = urllib.request.Request(url)
    request.add_header("Accept", "application/json")
    request.add_header("User-Agent", USER_AGENT)
    request.add_header("Authorization", f"Bearer {token}")

    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            payload = json.load(response)
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise SystemExit(
            f"Error del servidor ({error.code}): {detail}"
        ) from error
    except urllib.error.URLError as error:
        raise SystemExit(
            f"No se pudo conectar con {url}: {error.reason}"
        ) from error

    if not isinstance(payload, dict):
        raise SystemExit("El servidor devolvió una respuesta inesperada.")
    return payload


def print_report(stats: dict[str, Any]) -> None:
    """Imprime el resumen en texto plano."""
    print("Usuarios activos de PillRemind")
    print()
    print(f"  DAU (hoy):        {stats.get('dau', 0)}")
    print(f"  WAU (7 días):     {stats.get('wau', 0)}")
    print(f"  MAU (30 días):    {stats.get('mau', 0)}")
    print(f"  Total histórico:  {stats.get('total', 0)}")

    versions = stats.get("versions") or []
    if not versions:
        return

    print()
    name_width = max([len("Versión"), *(len(str(v.get("versionName", ""))) for v in versions)])
    print(f"{'Versión':<{name_width}} {'Code':>6} {'30d':>6} {'Total':>6}")
    print(f"{'-' * name_width} {'-' * 6} {'-' * 6} {'-' * 6}")
    for version in versions:
        print(
            f"{str(version.get('versionName', '?')):<{name_width}} "
            f"{int(version.get('versionCode', 0)):>6} "
            f"{int(version.get('active30d', 0)):>6} "
            f"{int(version.get('total', 0)):>6}"
        )


def parse_args(argv: Sequence[str] | None = None) -> argparse.Namespace:
    """Lee los argumentos de la línea de comandos."""
    parser = argparse.ArgumentParser(
        description="Consulta DAU/WAU/MAU y versiones activas de PillRemind."
    )
    parser.add_argument(
        "--url",
        default=DEFAULT_URL,
        help=f"URL del endpoint de estadísticas (por defecto: {DEFAULT_URL})",
    )
    parser.add_argument(
        "--token",
        default=os.environ.get("PILLREMIND_STATS_TOKEN", ""),
        help="token Bearer (por defecto lee PILLREMIND_STATS_TOKEN)",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="imprime el JSON sin formatear",
    )
    return parser.parse_args(argv)


def main(argv: Sequence[str] | None = None) -> int:
    """Punto de entrada del script."""
    args = parse_args(argv)
    if not args.token:
        raise SystemExit(
            "Falta el token: define PILLREMIND_STATS_TOKEN o pasa --token."
        )

    stats = fetch_stats(args.url, args.token)
    if args.json:
        json.dump(stats, sys.stdout, ensure_ascii=False, indent=2)
        sys.stdout.write("\n")
    else:
        print_report(stats)
    return 0


if __name__ == "__main__":
    sys.exit(main())
