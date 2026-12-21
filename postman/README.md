# Демонстрация Rideshare

## 1. Запуск

Подготовьте `.env` по [инструкции проекта](../README.md#локальные-учётные-данные). В локальном окружении Postman задайте `operator_password`, `bff_client_secret` и `service_client_secret` из одноимённых переменных `.env`, записанных заглавными буквами. Храните значения локально.

Откройте Docker Desktop с Linux-контейнерами. На Windows выполняйте команды в Ubuntu (WSL 2), из корня проекта с JDK 21.

```bash
sh ./mvnw -B -ntp -DskipTests clean package && docker compose --profile ci up -d --build
docker compose --profile ci ps
```

Дождитесь готовности сервисов. Если порт 8080 занят на машине, установите свободный порт перед запуском.

```bash
export RIDESHARE_HOST_PORT=18080
docker compose --profile ci up -d --build
```

В этом случае измените переменную `api_url` в Postman на `http://localhost:18080`. По умолчанию она уже равна `http://localhost:8080`.

## 2. Коллекция Postman

1. В Postman Desktop нажмите **Import** и выберите файл `rideshare-defense.postman_collection.json`.
2. Откройте коллекцию **Rideshare · демонстрация за 20 запросов** и нажмите **Run collection**.
3. Оставьте одну итерацию и установите **Delay = 600 ms**. Запустите все папки по порядку.
4. Проверьте результаты. Все 20 запросов должны пройти проверки; токены, UUID пользователей, поездки и брони подставляются автоматически. Коды 400, 401 и 403 в обозначенных отрицательных сценариях ожидаемы.
5. В папке 03 покажите заголовок `Idempotency-Replayed: true` и совпадение UUID поездки в двух ответах. В папке 04 покажите статус брони `CONFIRMED`, два оставшихся места и штатный ответ аудит-сервиса.

Коллекция создаёт уникальные учебные записи при каждом запуске. Используются существующие demo-учётные записи Keycloak, Authorization Code с PKCE и Client Credentials для межсервисного вызова. Проверки HTTP 401 и 403 подтверждают ограничения REST и внутреннего Audit API.

## 3. Grafana

Откройте [Rideshare · Обзор работы микросервисов](http://localhost:3000/d/rideshare-golden-signals). На свежем стенде вход выполняется с логином `admin` и паролем из `GRAFANA_PASSWORD`. Дашборд и источники данных загружаются автоматически.

1. Выберите период **Last 5 minutes** и включите обновление каждые 5 секунд.
2. После прогона Postman дождитесь двух обновлений.
3. Покажите четыре верхних показателя, нагрузку по сервисам, p95 задержки, HTTP-коды и график **Outbox → RabbitMQ → Inbox**. Три зелёных показателя доступности означают, что Prometheus получает данные всех целей.
4. Отдельно покажите, что ожидаемые 4xx появились в соответствующей серии и что на штатном прогоне нет серверных 5xx.

## 4. Jenkins

Задание [rideshare-build](http://localhost:8090/job/rideshare-build/) создаётся при старте Jenkins. Имя администратора — `admin`. Сгенерированный пароль первого запуска лежит в томе Jenkins.

```bash
docker compose exec -T jenkins cat /var/jenkins_home/secrets/rideshare-admin-password
```

Дождитесь успешной сборки, запомните её номер и перезапустите Jenkins.

```bash
docker compose restart jenkins
```

После старта обновите страницу задания. Появится следующая сборка даже при том же коммите. В **Console Output** дождитесь `Finished: SUCCESS`, а в **Artifacts** откройте собранные JAR.

Вебхуки не используются. Локальный скрипт инициализации Jenkins ставит Pipeline в очередь автоматически.
