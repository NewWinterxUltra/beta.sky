# Friends.Sky для Android — нативная версия (Jetpack Compose · Material 3 Expressive)

Это замена WebView-обёртки. Приложение работает напрямую с тем же проектом Supabase,
что и сайт: те же таблицы, правила RLS, edge function `anonet-auth` и вход с кодом из письма.

## Что умеет
- Вход / регистрация (ник + пароль → 6-значный код на почту), сброс пароля, гостевой режим
- Лента: Все · Фото · Подписки · Мои · Репосты · Топ, поиск, pull-to-refresh, бесконечная подгрузка
- Истории за 24 часа (просмотр с автопрокруткой)
- Лайки, репосты (как на сайте — с копией поста), сохранённое, комментарии, удаление своего
- Новая публикация с фото (сжатие в JPEG data URL, как делает сайт)
- Личные сообщения: список диалогов, переписка, фото, отметки «прочитано» (опрос раз в 4 с, как в вебе)
- Уведомления: лайки, комментарии, репосты, упоминания, подписки; «прочитать все»
- Профили: подписка/отписка, статистика, редактирование био, аватара и пароля
- Тема: системная/светлая/тёмная, цвета из обоев (Material You)

Пока через веб-версию (кнопка в настройках): net.moments (видео), мемы, звонки,
группы и каналы, кошелёк/магазин, админ-панель.

## Material 3 Expressive в интерфейсе
`MaterialExpressiveTheme` + `MotionScheme.expressive()`, `ShortNavigationBar`,
`FloatingActionButtonMenu` + `ToggleFloatingActionButton`, `LoadingIndicator` /
`ContainedLoadingIndicator`, `PullToRefreshDefaults.LoadingIndicator`, волнистые
`LinearWavyProgressIndicator` / `CircularWavyProgressIndicator`, соединённые группы
`ToggleButton` (`ButtonGroupDefaults.connected*ButtonShapes`), формы `MaterialShapes`
(аватары-«печенья», вращающаяся подложка профиля), сегментированные списки,
кнопки-«пилюли» с морфингом формы при нажатии.

## Сборка
- Android Studio (последняя стабильная), JDK 17. Откройте папку `android/`.
- Или GitHub Actions: workflow `.github/workflows/android.yml` собирает подписанный APK
  и публикует релиз, как раньше.
- Пакет `sky.friends.app` и ключ `friendssky.jks` прежние → обновление ставится поверх старого APK.
  Положите `friendssky.jks` в папку `android/` (рядом с этим файлом).

## Структура
```
app/src/main/java/sky/friends/app/
  SkyApplication.kt     — сервис-локатор (Sky.api, Sky.auth)
  MainActivity.kt
  data/                 — клиент Supabase (OkHttp), модели, сессия, вход, API соцсети, картинки
  ui/                   — тема, навигация, компоненты и экраны
```
