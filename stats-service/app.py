#!/usr/bin/env python3
"""Micro-servicio mínimo para contar instalaciones activas de PillRemind.

Usa solo la biblioteca estándar de Python 3 y SQLite. No registra IPs ni
almacena identificadores en crudo: cada ``id`` se combina con ``STATS_SALT``
y se guarda únicamente su hash SHA-256 junto con la versión y las fechas
``first_seen`` / ``last_seen`` (UTC, formato YYYY-MM-DD).
"""

from __future__ import annotations

import hashlib
import hmac
import json
import os
import sqlite3
import threading
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any

MAX_BODY_BYTES = 1024
MAX_ID_LENGTH = 128
MAX_VERSION_NAME_LENGTH = 32

DB_PATH = os.environ.get("STATS_DB_PATH", "/data/stats.db")
SALT = os.environ.get("STATS_SALT", "")
ADMIN_TOKEN = os.environ.get("STATS_ADMIN_TOKEN", "")
PORT = int(os.environ.get("PORT", "8080"))

_DB_LOCK = threading.Lock()


def init_db(db_path: str) -> sqlite3.Connection:
    """Abre la base de datos SQLite y crea la tabla si no existe."""
    Path(db_path).parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(db_path, check_same_thread=False)
    conn.execute("PRAGMA journal_mode=WAL;")
    conn.execute(
        """
        CREATE TABLE IF NOT EXISTS active_installs (
            install_hash TEXT PRIMARY KEY,
            version_code INTEGER NOT NULL,
            version_name TEXT NOT NULL,
            first_seen TEXT NOT NULL,
            last_seen TEXT NOT NULL
        );
        """
    )
    conn.execute(
        """
        CREATE INDEX IF NOT EXISTS idx_active_installs_last_seen
            ON active_installs(last_seen);
        """
    )
    conn.commit()
    return conn


_CONN = init_db(DB_PATH)


def hash_install_id(install_id: str) -> str:
    """Calcula el hash SHA-256 con salt del identificador de instalación."""
    return hashlib.sha256(f"{SALT}:{install_id}".encode("utf-8")).hexdigest()


def utc_today() -> str:
    """Devuelve la fecha UTC actual en formato YYYY-MM-DD."""
    return datetime.now(timezone.utc).date().isoformat()


def utc_days_ago(days: int) -> str:
    """Devuelve la fecha UTC de hace ``days`` días en formato YYYY-MM-DD."""
    return (datetime.now(timezone.utc).date() - timedelta(days=days)).isoformat()


def record_ping(install_id: str, version_code: int, version_name: str) -> None:
    """Inserta o actualiza la actividad de una instalación."""
    today = utc_today()
    install_hash = hash_install_id(install_id)
    with _DB_LOCK:
        _CONN.execute(
            """
            INSERT INTO active_installs (
                install_hash, version_code, version_name, first_seen, last_seen
            ) VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(install_hash) DO UPDATE SET
                version_code = excluded.version_code,
                version_name = excluded.version_name,
                last_seen = excluded.last_seen;
            """,
            (install_hash, version_code, version_name, today, today),
        )
        _CONN.commit()


def query_stats() -> dict[str, Any]:
    """Calcula DAU, WAU, MAU, total y distribución por versión."""
    today = utc_today()
    wau_since = utc_days_ago(6)
    mau_since = utc_days_ago(29)

    with _DB_LOCK:
        dau = _CONN.execute(
            "SELECT COUNT(*) FROM active_installs WHERE last_seen = ?;",
            (today,),
        ).fetchone()[0]
        wau = _CONN.execute(
            "SELECT COUNT(*) FROM active_installs WHERE last_seen >= ?;",
            (wau_since,),
        ).fetchone()[0]
        mau = _CONN.execute(
            "SELECT COUNT(*) FROM active_installs WHERE last_seen >= ?;",
            (mau_since,),
        ).fetchone()[0]
        total = _CONN.execute(
            "SELECT COUNT(*) FROM active_installs;"
        ).fetchone()[0]
        rows = _CONN.execute(
            """
            SELECT
                version_name,
                version_code,
                SUM(CASE WHEN last_seen >= ? THEN 1 ELSE 0 END) AS active_30d,
                COUNT(*) AS total
            FROM active_installs
            GROUP BY version_name, version_code
            ORDER BY version_code DESC;
            """,
            (mau_since,),
        ).fetchall()

    return {
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "dau": dau,
        "wau": wau,
        "mau": mau,
        "total": total,
        "versions": [
            {
                "versionName": row[0],
                "versionCode": row[1],
                "active30d": row[2],
                "total": row[3],
            }
            for row in rows
        ],
    }


class StatsHandler(BaseHTTPRequestHandler):
    """Manejador HTTP para /health, /ping y /stats."""

    server_version = "PillRemindStats/1.0"

    def log_message(self, format: str, *args: Any) -> None:
        # No registrar IPs ni rutas detalladas en stdout.
        return

    def _send_json(self, status: int, payload: dict[str, Any]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _send_empty(self, status: int) -> None:
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.send_header("Cache-Control", "no-store")
        self.end_headers()

    def do_GET(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path == "/health":
            self._send_json(200, {"status": "ok"})
            return

        if path == "/stats":
            if not ADMIN_TOKEN:
                self._send_json(503, {"error": "admin token not configured"})
                return
            auth = self.headers.get("Authorization", "")
            expected = f"Bearer {ADMIN_TOKEN}"
            if not hmac.compare_digest(auth, expected):
                self._send_json(401, {"error": "unauthorized"})
                return
            self._send_json(200, query_stats())
            return

        self._send_json(404, {"error": "not found"})

    def do_POST(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path != "/ping":
            self._send_json(404, {"error": "not found"})
            return

        if not SALT:
            self._send_json(503, {"error": "salt not configured"})
            return

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self._send_json(400, {"error": "invalid content-length"})
            return

        if length <= 0 or length > MAX_BODY_BYTES:
            self._send_json(400, {"error": "invalid body size"})
            return

        raw = self.rfile.read(length)
        try:
            data = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            self._send_json(400, {"error": "invalid json"})
            return

        if not isinstance(data, dict):
            self._send_json(400, {"error": "invalid payload"})
            return

        install_id = data.get("id")
        version_code = data.get("versionCode")
        version_name = data.get("versionName")

        if (
            not isinstance(install_id, str)
            or not (1 <= len(install_id.strip()) <= MAX_ID_LENGTH)
            or not isinstance(version_code, int)
            or isinstance(version_code, bool)
            or version_code < 1
            or not isinstance(version_name, str)
            or not (1 <= len(version_name.strip()) <= MAX_VERSION_NAME_LENGTH)
        ):
            self._send_json(400, {"error": "invalid fields"})
            return

        record_ping(install_id.strip(), version_code, version_name.strip())
        self._send_empty(204)


def main() -> None:
    if not SALT or not ADMIN_TOKEN:
        raise SystemExit(
            "Define STATS_SALT y STATS_ADMIN_TOKEN antes de arrancar el servicio."
        )
    server = ThreadingHTTPServer(("0.0.0.0", PORT), StatsHandler)
    print(f"pillremind-stats escuchando en :{PORT}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
