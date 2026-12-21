# Rideshare

Для запуска архивного проекта на Windows начните с [START-WINDOWS.md](START-WINDOWS.md). Коллекция и план демонстрации находятся в [postman/README.md](postman/README.md).

## Локальные учётные данные

При новой установке скопируйте `.env.example` в `.env` и заполните каждую строку отдельным случайным значением. Docker Compose читает этот файл автоматически. Для Maven и диагностических скриптов, запущенных вне Docker, задайте нужные переменные в окружении оболочки. На существующей установке используйте значения, уже настроенные в базах, брокере и Keycloak. Изменение файла само по себе не меняет пароли в сохранённых данных.

## Jenkins

Команды ниже выполняются из корня проекта. На новой установке один раз подготовьте тестовые базы и виртуальный хост в штатных контейнерах. Они сохраняются между перезапусками.

```sh
docker compose up -d --wait postgres audit-postgres rabbitmq
docker compose exec -T postgres createdb -U postgres rideshare_ci
docker compose exec -T audit-postgres createdb -U audit audit_ci
docker compose exec -T rabbitmq rabbitmqctl add_vhost rideshare-ci
docker compose exec -T rabbitmq rabbitmqctl set_permissions -p rideshare-ci guest ".*" ".*" ".*"
```

Для запуска Jenkins выполните:

```sh
docker compose up -d --build jenkins
```

Jenkins доступен по адресу [http://localhost:8090](http://localhost:8090).
Имя пользователя — `admin`. Пароль создаётся при первом запуске и хранится в томе Jenkins. Команда для просмотра пароля приведена ниже.

```sh
docker compose exec -T jenkins cat /var/jenkins_home/secrets/rideshare-admin-password
```

Задание `rideshare-build` создаётся автоматически. При каждом запуске Jenkins оно
копирует текущие исходники в рабочую папку Jenkins, собирает все модули Maven
на Java 21 и сохраняет JAR в разделе **Artifacts**. Сборка включает локальные
правки. Jenkins выполняет `clean verify` и публикует отчёты JUnit.
Jenkins ждёт готовности `postgres`, `audit-postgres` и `rabbitmq`. Тесты используют базы `rideshare_ci`, `audit_ci` и виртуальный хост RabbitMQ `rideshare-ci`.

Чтобы проверить повторную сборку исходников без новых коммитов, перезапустите Jenkins
и проверьте, что в истории задания появился новый номер.

```sh
docker compose restart jenkins
```

## Запуск на Windows

Используйте Docker Desktop с движком WSL 2 и Linux-контейнерами. Включите
интеграцию Docker Desktop с вашим дистрибутивом WSL и держите Git-репозиторий
в файловой системе этого дистрибутива, например в `~/rideshare-rmq-1.0`.
Откройте корень проекта в терминале WSL.

Для демонстрации Jenkins и Grafana достаточно одной команды.

```sh
docker compose up -d --build jenkins grafana
```

Для запуска всех сервисов сначала соберите JAR в корне проекта. Для этой
ручной сборки нужен JDK 21 в WSL. Jenkins использует JDK из своего образа.

```sh
sh ./mvnw -B -ntp -DskipTests clean package && docker compose --profile ci up -d --build
```

После запуска сервисов проверку доступности можно выполнить командой
`bash scripts/smoke-health.sh`.

## Grafana

```sh
docker compose up -d --wait grafana
curl --fail http://localhost:3000/api/health
```

Интерфейс доступен по адресу [http://localhost:3000](http://localhost:3000).
