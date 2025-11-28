# 🔒 Настройка HTTPS для бэкенда

## Шаг 1: Установка mkcert

```bash
brew install mkcert
mkcert -install
```

## Шаг 2: Создание сертификатов

```bash
cd gas/src/main/resources/certs
mkcert 192.168.1.13 localhost
```

Это создаст:
- `192.168.1.13+1.pem` (сертификат)
- `192.168.1.13+1-key.pem` (приватный ключ)

## Шаг 3: Конвертация в PKCS12

```bash
cd gas/src/main/resources/certs
openssl pkcs12 -export \
  -in 192.168.1.13+1.pem \
  -inkey 192.168.1.13+1-key.pem \
  -out keystore.p12 \
  -name server \
  -password pass:changeit
```

## Шаг 4: Настройка Spring Boot

Файл `application.yml` уже настроен для HTTPS на порту 8443.

## Шаг 5: Запуск бэкенда

```bash
./gradlew bootRun
```

Бэкенд будет доступен по:
- HTTP: `http://192.168.1.13:8080`
- HTTPS: `https://192.168.1.13:8443`

## Шаг 6: Обновление фронтенда

Файл `atmosphere-calculator/src/services/api.ts` уже настроен на HTTPS.

---

**Готово! Бэкенд работает по HTTPS! 🎉**


