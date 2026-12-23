# Развёртывание чата

Этот проект независим от симулятора Physical AI. На том же сервере по умолчанию использует порт 8081, симулятор — 8080.

Локально:
```bash
docker build -t mdpp-chat:local .
docker compose up -d --wait --pull never
```
Открыть http://localhost:8081.

Для настоящей бесплатной модели GigaChat создайте на сервере защищённый файл `.env.runtime` (права 600, не добавлять в Git):
```dotenv
LLM_PROVIDER=gigachat
GIGACHAT_AUTHORIZATION_KEY=YOUR_AUTHORIZATION_KEY
LLM_TIMEOUT=25s
LLM_RETRIES=0
```

Контейнер читает его при старте. Ключ остаётся на сервере; если ответа нет, Gateway использует fallback. Бесплатный провайдер ограничен квотой, проверяйте актуальные условия поставщика. Порт приложения будет доступен только на loopback: подключите к нему собственный HTTPS reverse proxy. Не публикуйте пользовательские данные или ключи в браузерном коде.

Папка на сервере: /opt/mdpp-chat. GitHub Actions (.github/workflows/deploy.yml) собирает и тестирует образ, проверяет чат и API с локальным клиентом, публикует образ в GHCR и обновляет контейнер по SSH. При неуспешной проверке готовности откатывает прежний образ. Для запуска настройте GitHub environment production и секреты DEPLOY_HOST, DEPLOY_USER, DEPLOY_PORT (можно оставить пустым: 22), DEPLOY_SSH_KEY и DEPLOY_KNOWN_HOSTS. На сервере пользователь деплоя должен иметь доступ к Docker и каталогу /opt/mdpp-chat. Если GHCR приватный, один раз выполните docker login ghcr.io на сервере с токеном read:packages. Ключ GigaChat вводится отдельно в .env.runtime на сервере; CI его не передаёт. При публикации образа с main workflow использует GITHUB_TOKEN. Этот проект не развёрнут удалённо.
