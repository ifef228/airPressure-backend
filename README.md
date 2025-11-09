# AtmosphericTempCalc - Backend

Spring Boot приложение для расчета температуры атмосферного воздуха на основе состава газов.

## 🚀 Запуск приложения

### Предварительные требования
- Java 17+
- PostgreSQL (запущенный в Docker)
- Gradle

### 1. Запуск базы данных
```bash
cd ../infra
docker-compose up -d postgres
```

### 2. Создание базы данных
```bash
# Подключение к PostgreSQL
docker exec -it my_postgres psql -U my_user -d my_database

# Выполнение SQL скрипта (если нужно)
\i /docker-entrypoint-initdb.d/init.sql
```

### 3. Запуск приложения
```bash
cd gas
./gradlew bootRun
```

Приложение будет доступно по адресу: http://localhost:8080

## 📊 Структура базы данных

### Таблицы:
- **gas** - информация о газах (id, name, formula, detailed_description)
- **users** - пользователи системы (id, password, login)
- **calc_order** - заказы на расчет (id, user_id, temp_result, timestamp)
- **gas_order** - заказы газов (id, gas_id, calc_order_id, concentration, temperature)

### Связи:
- users → calc_order (1:many)
- calc_order → gas_order (1:many)
- gas → gas_order (1:many)

## 🔧 API Endpoints

### Основные страницы:
- `GET /` - главная страница с поиском газов
- `GET /gas/{id}` - детальная страница газа
- `GET /calculation` - страница расчета температуры

### API для корзины:
- `POST /api/cart/add/{gasId}` - добавить газ в корзину
- `POST /api/cart/remove/{gasId}` - удалить газ из корзины
- `GET /api/cart/count` - получить количество элементов в корзине
- `GET /api/cart/items` - получить список ID газов в корзине
- `POST /api/cart/clear` - очистить корзину

### Расчеты:
- `POST /calculation/calculate` - выполнить расчет температуры

## 🔄 Логика корзины

### Принцип работы:
- **Корзина** = активный заказ без результата (`temp_result IS NULL`) для пользователя ID = 4
- При первом добавлении газа создается новая корзина в базе данных с реальным ID
- Все операции с корзиной работают через базу данных (без HTTP сессий)
- После расчета корзина очищается, создается новый заказ с результатом

### Безопасность:
- Все модели всегда имеют реальные ID из базы данных
- Нет объектов с `id = null`
- Корзина автоматически создается при первом обращении

## 🎯 Функционал

### ✅ Реализовано:
- Поиск и фильтрация газов
- Добавление/удаление газов в корзину через сессии
- Расчет температуры на основе концентрации газов
- Сохранение расчетов в базу данных
- Отображение детальной информации о газах
- Адаптивный дизайн

### 🔄 Логика расчета температуры:
- CO₂: +0.1°C на каждый % концентрации (парниковый эффект)
- O₂: -0.05°C на каждый % концентрации (охлаждающий эффект)
- Ar: +0.02°C на каждый % концентрации (нейтральный)
- N₂: -0.03°C на каждый % концентрации (охлаждающий эффект)
- H₂O: +0.15°C на каждый % концентрации (парниковый эффект)

## 🛠️ Технологии

- **Backend**: Spring Boot 3.x, Kotlin
- **Database**: PostgreSQL
- **ORM**: JPA/Hibernate
- **Templates**: Thymeleaf
- **Build Tool**: Gradle
- **Frontend**: HTML, CSS, JavaScript, Tailwind CSS

## 📝 Конфигурация

Настройки базы данных в `application.properties`:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/my_database
spring.datasource.username=my_user
spring.datasource.password=my_password
```

## 🐛 Отладка

Для включения SQL логов добавьте в `application.properties`:
```properties
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
```
