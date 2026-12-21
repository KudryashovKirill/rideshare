# Rideshare — запуск архива на Windows

Архив содержит готовые исходники, Docker-конфигурацию, Jenkins Pipeline, Grafana-дашборд на 12 панелей и Postman-коллекцию из 20 запросов. Jenkins использует локальный Git checkout. В архиве сохранён самостоятельный Git-снимок проекта с веткой main, поэтому дополнительно клонировать репозиторий не требуется.

## 1. Установите WSL 2 и Docker Desktop

Перед запуском Compose подготовьте локальный файл `.env` по [инструкции проекта](README.md#локальные-учётные-данные).

В PowerShell от имени администратора, если Ubuntu ещё отсутствует:

```powershell
wsl --install -d Ubuntu-24.04
```

Перезапустите Windows, откройте Ubuntu и создайте пользователя при первом входе. Установите [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) для Windows. В Docker Desktop активируйте **Settings → General → Use the WSL 2 based engine**, затем **Settings → Resources → WSL Integration → Ubuntu-24.04**. Должен быть выбран режим Linux-контейнеров.

## 2. Распакуйте в файловую систему Ubuntu

Откройте терминал Ubuntu и установите зависимости.

```bash
sudo apt update
sudo apt install -y git curl unzip openjdk-21-jdk
```

Если архив уже скачан в папку Downloads Windows, подставьте имя вашей учётной записи Windows в следующую команду.

```bash
unzip "/mnt/c/Users/ИМЯ_ПОЛЬЗОВАТЕЛЯ/Downloads/rideshare-windows.zip" -d "$HOME"
cd ~/rideshare-rmq-1.0
git status --short
java -version
docker compose version
docker info --format '{{.OSType}}'
```

Последняя команда должна вывести linux. Проверка Git должна завершиться без ошибок. Сохраните скрытую папку .git, она нужна для перечисления исходников Jenkins.

Перед первым запуском Jenkins подготовьте две тестовые базы и виртуальный хост RabbitMQ по инструкции в [разделе Jenkins](README.md#jenkins).

## 3. Запустите весь проект

```bash
sh ./mvnw -B -ntp -DskipTests clean package &&
  docker compose --profile ci up -d --build
docker compose --profile ci ps
```

При первом запуске Maven, Jenkins и Docker скачивают зависимости и образы. Дождитесь готовности сервисов и первой успешной сборки Jenkins.

Если порт 8080 уже занят, задайте свободный порт перед запуском Docker Compose:

```bash
export RIDESHARE_HOST_PORT=18080
docker compose --profile ci up -d --build
```

В таком случае REST API будет доступен на localhost:18080. Укажите этот адрес в переменной api_url коллекции Postman.

При стандартном порте 8080 проверка готовности:

```bash
bash scripts/smoke-health.sh
```

## 4. Postman и Grafana

В терминале Ubuntu команда `explorer.exe .` открывает каталог проекта в проводнике Windows. Импортируйте файл `postman/rideshare-defense.postman_collection.json` в Postman Desktop и запустите всю коллекцию через Run collection с одной итерацией и Delay 600 ms. Все 20 запросов должны пройти проверки. Коды 400, 401 и 403 предусмотрены отрицательными сценариями.

Откройте [готовый дашборд Grafana](http://localhost:3000/d/rideshare-golden-signals). На свежем стенде используйте логин admin и пароль из `GRAFANA_PASSWORD`. Выберите период Last 5 minutes. Дождитесь обновления панелей, показывающих доступность, нагрузку, ошибки, задержку p95 и события RabbitMQ.

## 5. Автоматическая сборка Jenkins

Получите пароль, созданный при первом запуске Jenkins.

```bash
docker compose exec -T jenkins cat /var/jenkins_home/secrets/rideshare-admin-password
```

Откройте [rideshare-build](http://localhost:8090/job/rideshare-build/) и войдите как admin. Дождитесь SUCCESS и запомните номер сборки.

```bash
docker compose restart jenkins
```

После перезапуска появится следующая сборка. Откройте Console Output и Artifacts, чтобы продемонстрировать автоматическую пересборку Java-проекта без вебхуков.

Подробный план демонстрации находится в [postman/README.md](postman/README.md).
