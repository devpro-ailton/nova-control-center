FROM php:8.4-cli
COPY --from=composer:2 /usr/bin/composer /usr/local/bin/composer
RUN apt-get update && apt-get install -y --no-install-recommends git unzip libonig-dev libcurl4-openssl-dev libxml2-dev \
    && if ! php -m | grep -qi '^mbstring$'; then docker-php-ext-install mbstring; fi \
    && if ! php -m | grep -qi '^curl$'; then docker-php-ext-install curl; fi \
    && if ! php -m | grep -qi '^dom$'; then docker-php-ext-install dom; fi \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system ncc && useradd --system --gid ncc ncc
WORKDIR /app
COPY . .
RUN mkdir -p bootstrap/cache storage/framework/cache/data storage/framework/sessions storage/framework/views storage/logs \
    && COMPOSER_ALLOW_SUPERUSER=1 composer install --no-dev --no-interaction --prefer-dist --optimize-autoloader \
    && php artisan route:list --except-vendor && php artisan view:cache \
    && chown -R ncc:ncc /app/bootstrap/cache /app/storage
USER ncc
EXPOSE 8080
CMD ["php","artisan","serve","--host=0.0.0.0","--port=8080"]
