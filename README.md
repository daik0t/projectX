-_-

###  сборка контейнера после успешной сборки запуск можно производить через docker desktop

```
docker compose up --build
```

### просмотр базы данных 

```
docker exec -it projectx_db psql -U postgres projectx
```

## CI

Запускается при push в `main`, на pull request, при тегах `v*` и вручную.
