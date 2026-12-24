# VaultBox

Локальное хранилище идей для Android: сохраняйте ссылки, скриншоты и заметки из любых приложений через «Поделиться» и раскладывайте по проектам.

## Стек

- Kotlin, Jetpack Compose, Material 3
- Room (SQLite + FTS4), Paging 3
- Hilt, Coroutines/Flow, WorkManager
- DataStore, Coil, OkHttp, kotlinx.serialization
- minSdk 26, targetSdk 35

## Сборка

```bash
gradle assembleDebug
```

## Разрешения

- `INTERNET`, `ACCESS_NETWORK_STATE` — загрузка превью ссылок в фоне.
- `POST_NOTIFICATIONS` — напоминания по идеям (этап P1).
- Экспорт и импорт — через Storage Access Framework, без широких разрешений.
