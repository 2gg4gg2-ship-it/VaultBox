# VaultBox

Личное офлайн-хранилище идей для Android. Сохраняйте ссылки, скриншоты и заметки из TikTok, YouTube, Instagram, Telegram и браузера в 2–3 нажатия и раскладывайте их по проектам.

## Стек

- Kotlin 2.0.21, Jetpack Compose, Material 3, Navigation Compose
- Room (SQLite + FTS4), Paging 3, Hilt, Coroutines/Flow, WorkManager
- DataStore Preferences, Coil, OkHttp, kotlinx.serialization
- minSdk 26, targetSdk 35, JDK 17, Gradle 8.9, AGP 8.7.3

## Сборка

```bash
# debug
gradle assembleDebug

# модульные тесты
gradle testDebugUnitTest
```

Подписанный release собирается, если заданы переменные окружения:

```bash
export VAULTBOX_KEYSTORE_PATH=/path/to/vaultbox-release.jks
export VAULTBOX_STORE_PASS=your_password
export VAULTBOX_KEY_ALIAS=vaultbox
gradle assembleRelease
```

В GitHub Actions keystore передаётся через секреты `VAULTBOX_KEYSTORE_B64` и `VAULTBOX_STORE_PASS`.

## Разрешения

- `INTERNET`, `ACCESS_NETWORK_STATE` — фоновая загрузка превью ссылок (oEmbed/OpenGraph).
- `POST_NOTIFICATIONS` — напоминания по идеям (API 33+).
- `RECEIVE_BOOT_COMPLETED` — перепланирование напоминаний после перезагрузки.

Доступ к файлам для экспорта и импорта идёт через Storage Access Framework, без разрешений на хранилище. Приложение не использует Google Play Services, Firebase и аналитику.

## Структура

```text
app/src/main/java/com/vaultbox/app/
  core/       url-парсер, текстовый нормализатор, медиахранилище
  data/       Room, репозитории, сеть, воркеры
  domain/     use-case экспорта и импорта, модели резервных копий
  ui/         Compose-экраны, тема, ShareActivity
```

## Архитектура

MVVM + UDF: экран получает `UiState` из `StateFlow`, действия идут в ViewModel, ViewModel — в репозиторий. Слои разделены: `ui` → `domain` → `data`. Сохранение идеи — атомарная запись в Room, превью догружается в фоне через WorkManager и не блокирует сохранение.
