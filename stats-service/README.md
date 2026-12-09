# PillRemind Stats Service

Micro-servicio mínimo (Python 3 + SQLite, sin dependencias externas) para contar instalaciones activas (DAU / WAU / MAU) y versiones en uso sin almacenar IPs ni identificadores en crudo.

## Despliegue junto a `pillremind-web`

1. Copia `.env.example` a `.env` en el servidor y rellena `STATS_SALT` y `STATS_ADMIN_TOKEN` con valores aleatorios (`openssl rand -hex 32`).
2. Añade el servicio al `compose.yaml` de la web (en la misma red Docker interna, sin exponer puertos al host):

```yaml
  pillremind-stats:
    build: /ruta/a/stats-service
    container_name: pillremind-stats
    restart: unless-stopped
    env_file:
      - /ruta/a/stats-service/.env
    volumes:
      - /opt/pillremind/stats:/data
    networks:
      - npm
```

3. En la configuración de Nginx de `pillremind-web` (`default.conf`), añade el proxy interno:

```nginx
    location /api/ {
        proxy_pass http://pillremind-stats:8080/;
        proxy_set_header Host $host;
    }
```

## Consulta desde tu equipo

```bash
export PILLREMIND_STATS_TOKEN="<tu_STATS_ADMIN_TOKEN>"
python3 scripts/active_users.py
```
