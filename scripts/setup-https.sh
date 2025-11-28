#!/bin/bash

# Скрипт для настройки HTTPS для бэкенда

echo "🔒 Настройка HTTPS для бэкенда..."

# Проверка mkcert
if ! command -v mkcert &> /dev/null; then
    echo "❌ mkcert не установлен. Установите: brew install mkcert"
    exit 1
fi

# Установка CA (если еще не установлен)
echo "📦 Установка локального CA..."
mkcert -install

# Создание папки для сертификатов
CERT_DIR="src/main/resources/certs"
mkdir -p "$CERT_DIR"
cd "$CERT_DIR"

# Создание сертификатов для IP адреса
echo "🔐 Создание сертификатов для 192.168.1.13..."
mkcert 192.168.1.13 localhost

# Конвертация в PKCS12
echo "🔄 Конвертация в PKCS12 формат..."
openssl pkcs12 -export \
  -in 192.168.1.13+1.pem \
  -inkey 192.168.1.13+1-key.pem \
  -out keystore.p12 \
  -name server \
  -password pass:changeit

echo "✅ Сертификаты созданы!"
echo "📁 Файлы:"
echo "   - keystore.p12 (для Spring Boot)"
echo ""
echo "🚀 Теперь запустите бэкенд:"
echo "   cd gas && ./gradlew bootRun"
echo ""
echo "🌐 Бэкенд будет доступен по:"
echo "   - HTTPS: https://192.168.1.13:8080"


