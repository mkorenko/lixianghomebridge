# Li Auto Passenger Home Relay

Android-мост для пассажирской кнопки **Home** в Li Auto / LiXiang. Он открывает
Smart Launcher именно в пассажирском Android-профиле — с его настройками и
списком приложений.

> Проект проверен на Li Auto L7 с Android API 32. Это не официальный продукт Li
> Auto. Используйте его на свой риск: вмешательство в поведение Home и установка
> APK через ADB могут быть несовместимы с будущими обновлениями прошивки.

## Почему нужны два APK

В этой прошивке нажатие Home пассажирского дисплея ищет обработчик
`SECONDARY_HOME` у водителя (`user 0`), хотя нужный лаунчер установлен в
профиле Copilot. Обычное приложение водителя не имеет права запускать activity
в другом Android-пользователе.

```text
Пассажирская Home → Bridge (user 0, SECONDARY_HOME)
                  → localhost:37291
                  → Relay (профиль Copilot)
                  → Smart Launcher (Copilot, display 1)
```

- **Bridge** (`app`) устанавливается только в `user 0`. Это прозрачная
  activity-обработчик `SECONDARY_HOME`; при нажатии Home она отправляет
  короткий сигнал на `127.0.0.1`.
- **Passenger Relay** (`relay`) устанавливается только в профиль Copilot.
  Его foreground service принимает сигнал и запускает Smart Launcher внутри
  этого же профиля на пассажирском дисплее.

Для работы не требуются root, Shizuku или Accessibility service. Relay требует
только разрешение overlay (`SYSTEM_ALERT_WINDOW`), чтобы Android разрешил
foreground service открыть лаунчер из фона.

## Требования

- ADB с включённой USB-отладкой;
- JDK 17;
- Android SDK Platform 35 и Build-Tools 35;
- Smart Launcher: `com.digitalworld.lixianglauncher` с activity
  `com.digitalworld.lixianglauncher.MainActivity`, установленный для Copilot.

Если Android SDK не находится автоматически, создайте локальный
`local.properties` (он намеренно не попадает в Git):

```properties
sdk.dir=/absolute/path/to/Android/sdk
```

## Сборка

```bash
./gradlew clean :app:assembleDebug :relay:assembleDebug
```

Готовые APK:

```text
app/build/outputs/apk/debug/app-debug.apk
relay/build/outputs/apk/debug/relay-debug.apk
```

## Установка

Сначала найдите ID профиля Copilot. В примерах ниже используется `21473`;
на другом автомобиле значение может отличаться.

```bash
adb shell cmd user list
```

Удалите старую установку bridge из обоих пользователей, если она была:

```bash
adb uninstall --user 0 com.valeryia.liauto.secondaryhomebridge
adb uninstall --user 21473 com.valeryia.liauto.secondaryhomebridge
```

Установите Bridge только водителю, а Relay — только Copilot:

```bash
adb install --user 0 -r app/build/outputs/apk/debug/app-debug.apk
adb install --user 21473 -r relay/build/outputs/apk/debug/relay-debug.apk
```

Выдайте Relay overlay-разрешение:

```bash
adb shell appops set --user 21473 \
  com.valeryia.liauto.passengerlauncherrelay SYSTEM_ALERT_WINDOW allow
```

Запустите Relay один раз после установки:

```bash
adb shell am start --user 21473 \
  -n com.valeryia.liauto.passengerlauncherrelay/.RelayControlActivity
```

После перезагрузки Relay запускается автоматически и через небольшую задержку
пытается открыть лаунчер, чтобы пассажирский экран не оставался чёрным.

## Проверка

Проверить, что Bridge зарегистрирован для `SECONDARY_HOME`:

```bash
adb shell cmd package query-activities --brief --user 0 \
  -a android.intent.action.MAIN \
  -c android.intent.category.SECONDARY_HOME
```

Затем очистить лог, начать просмотр и нажать физическую Home на пассажирском
дисплее:

```bash
adb logcat -c
adb logcat -s LiAutoHomeBridge LiAutoPassengerRelay ActivityTaskManager AndroidRuntime
```

Ожидаемые строки:

```text
LiAutoHomeBridge: Passenger relay was notified
LiAutoPassengerRelay: Received valid bridge signal
LiAutoPassengerRelay: Launching passenger Smart Launcher (Home button)
```

## Настройка под другой лаунчер или автомобиль

Сейчас пакет и activity Smart Launcher заданы в
`PassengerRelayService.kt`. Для другого лаунчера измените `TARGET_PACKAGE` и
`TARGET_ACTIVITY`. Пассажирский дисплей задан константой `PASSENGER_DISPLAY_ID
= 1`; его также может потребоваться изменить для другой модели или прошивки.

## Удаление

```bash
adb uninstall --user 0 com.valeryia.liauto.secondaryhomebridge
adb uninstall --user 21473 com.valeryia.liauto.passengerlauncherrelay
```

## Лицензия

[MIT](LICENSE).
