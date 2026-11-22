#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
    umask 077
    db_password="$(openssl rand -hex 24)"
    jwt_secret="$(openssl rand -base64 32)"
    admin_password="Aa1!$(openssl rand -hex 18)"
    sed -e "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$db_password|" \
        -e "s|^JWT_SECRET_BASE64=.*|JWT_SECRET_BASE64=$jwt_secret|" \
        -e "s|^BOOTSTRAP_ADMIN_PASSWORD=.*|BOOTSTRAP_ADMIN_PASSWORD=$admin_password|" \
        .env.example > .env
    printf '%s\n' 'Создан .env. Временный пароль находится в BOOTSTRAP_ADMIN_PASSWORD.'
fi

docker compose --env-file .env -f backend/docker-compose.yml up -d --build --wait
