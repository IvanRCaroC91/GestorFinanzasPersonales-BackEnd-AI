#!/bin/bash
# SOLO PARA DESARROLLO LOCAL.
#
# Prepara la base de datos del servicio de asistente. PostgreSQL ejecuta este script una
# sola vez, la primera vez que arranca con la carpeta de datos vacia.
#
# Crea dos usuarios con permisos distintos:
#   - El migrador: es el dueno de la base. Lo usa Flyway para crear y cambiar tablas.
#   - El de la aplicacion: lo usa el servicio. Solo puede leer y escribir datos, con los
#     permisos que le conceden las migraciones. No puede crear ni cambiar tablas.
#
# Los nombres y las contrasenas llegan por variables de entorno (ver compose.yaml y .env).

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
    -v migrador="$ASISTENTE_BD_MIGRADOR_USUARIO" \
    -v migrador_contrasena="$ASISTENTE_BD_MIGRADOR_CONTRASENA" \
    -v aplicacion="$ASISTENTE_BD_USUARIO" \
    -v aplicacion_contrasena="$ASISTENTE_BD_CONTRASENA" <<'EOSQL'
CREATE ROLE :"migrador" LOGIN PASSWORD :'migrador_contrasena';
CREATE ROLE :"aplicacion" LOGIN PASSWORD :'aplicacion_contrasena';

CREATE DATABASE asistente OWNER :"migrador";

-- Solo estos dos usuarios pueden conectarse a la base de asistente.
REVOKE CONNECT ON DATABASE asistente FROM PUBLIC;
GRANT CONNECT ON DATABASE asistente TO :"aplicacion";
EOSQL
