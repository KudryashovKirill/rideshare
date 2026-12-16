# Rideshare

## Jenkins

Команды ниже выполняются из корня проекта.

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
правки. Maven запускается с `-DskipTests`, поэтому сборку можно выполнить отдельно
от сервисов, необходимых интеграционным тестам.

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
