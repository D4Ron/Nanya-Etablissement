# Nanya Établissement — production image (PHP-FPM + Nginx, listens on 8080).

FROM composer:2 AS vendor
WORKDIR /app
COPY composer.json composer.lock ./
RUN composer install --no-dev --no-scripts --no-autoloader --prefer-dist --ignore-platform-reqs
COPY . .
RUN composer dump-autoload --optimize --no-dev --classmap-authoritative

FROM serversideup/php:8.3-fpm-nginx

USER root
# intl: French dates and numbers; gd: images in PDFs; pdo_pgsql ships with the base image.
RUN install-php-extensions intl gd

USER www-data
COPY --chown=www-data:www-data --from=vendor /app /var/www/html

# Filament's CSS/JS are published at build time (they are not committed).
RUN php artisan filament:assets && php artisan package:discover --ansi

# The image runs migrations, storage:link and the config/route/view caches on start.
ENV AUTORUN_ENABLED=true \
    AUTORUN_LARAVEL_MIGRATION=true \
    PHP_OPCACHE_ENABLE=1 \
    APP_ENV=production \
    APP_DEBUG=false \
    LOG_CHANNEL=stderr
