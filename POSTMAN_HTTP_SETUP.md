# Настройка HTTP для работы с Postman

## Проблема
При попытке сделать запрос через Postman возникает ошибка:
```
Bad Request - This combination of host and port requires TLS.
```

Это происходит потому, что сервер настроен на HTTPS по умолчанию.

## Решение

### Вариант 1: Запуск с профилем разработки (рекомендуется)

Запустите приложение с профилем `dev`, который отключает SSL:

```bash
cd gas
./gradlew bootRun --args='--spring.profiles.active=dev'
```

Или через IDE:
- Добавьте в конфигурацию запуска: `--spring.profiles.active=dev`
- Или установите переменную окружения: `SPRING_PROFILES_ACTIVE=dev`

После этого сервер будет работать по HTTP на порту 8080:
- **HTTP:** `http://localhost:8080`
- **HTTP (по IP):** `http://192.168.1.13:8080` (замените на ваш IP)

### Вариант 2: Временное отключение SSL в application.yml

Если нужно отключить SSL глобально, отредактируйте `application.yml`:

```yaml
server:
  port: 8080
  address: 0.0.0.0
  ssl:
    enabled: false  # Измените на false
```

⚠️ **Внимание:** Не коммитьте это изменение в production!

### Вариант 3: Использование HTTPS в Postman

Если нужно использовать HTTPS:

1. **Отключите проверку SSL сертификата в Postman:**
   - File → Settings → General
   - Отключите "SSL certificate verification"

2. **Или импортируйте сертификат:**
   - Сертификат находится в `gas/src/main/resources/certs/keystore.p12`
   - Пароль: `changeit`

## Использование в Postman

После настройки HTTP используйте следующие URL:

- **Базовый URL:** `http://localhost:8080/api`
- **Примеры endpoints:**
  - `GET http://localhost:8080/api/gas-orders` - Список заявок
  - `POST http://localhost:8080/api/users/login` - Вход
  - `GET http://localhost:8080/api/gases` - Список газов

### Добавление токена авторизации

1. Выполните запрос на `/api/users/login` с телом:
```json
{
  "login": "your_username",
  "password": "your_password"
}
```

2. Скопируйте токен из ответа

3. В Postman добавьте заголовок:
   - Key: `Authorization`
   - Value: `Bearer YOUR_TOKEN_HERE`

## Проверка

После запуска с профилем `dev` проверьте:
```bash
curl http://localhost:8080/api/gases
```

Если получаете ответ (даже с ошибкой авторизации), значит HTTP работает!
