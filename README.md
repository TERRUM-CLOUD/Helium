# Helium
[![GitHub all releases](https://img.shields.io/github/downloads/TERRUM-CLOUD/Helium/total.svg)](https://github.com/TERRUM-CLOUD/Helium/releases)
[![Latest Release](https://img.shields.io/github/v/release/TERRUM-CLOUD/Helium?label=release&color=success)](https://github.com/TERRUM-CLOUD/Helium/releases/latest)



**Helium** is an Android VPN client built around Xray / libXray. It offers a deliberately simple connection experience alongside a PRO workspace for users who want detailed server information and network diagnostics.

**Release:** `1.0.0` · **Android application ID:** `cloud.terrum.helium` · **Minimum Android:** 7.0 (API 24)

[Русский](#русский) · [English](#english)

---

## Русский

### О проекте

Helium — клиент для подключения к VPN-серверам и управления конфигурациями Xray. Интерфейс разделён на два режима:

- **MIN** — короткий путь к подключению и основные элементы управления.
- **PRO** — расширенная информация о серверах, задержка, диагностика и сетевые настройки.

Проект распространяется как исходный код Android-приложения. Наличие исходников не означает, что конкретная сборка прошла проверку на всех устройствах и сетях.

### Возможности

#### Подключение и профили
- Импорт одиночных конфигураций и подписок из буфера обмена, QR-кода и поддерживаемых файлов/ссылок.
- Работа с конфигурациями VLESS, VMess, Trojan, Shadowsocks, Hysteria2, TUIC и WireGuard в пределах возможностей включённого ядра.
- Организация серверов внутри карточек подписок; независимые конфигурации отображаются отдельно.
- Обновление и удаление подписок, управление отдельными серверами.
- Распознавание начального emoji/флага в имени сервера: символ отображается как флаг, а префикс убирается из видимого названия.

#### Диагностика сети
- Проверка задержки серверов, одиночный и пакетный запуск проверок.
- Настраиваемые HTTPS-цели проверки, включая пользовательские адреса.
- Отображение результатов пинга и состояния проверки в списке серверов.
- Дополнительная информация о сервере в PRO: протокол, транспорт, безопасность, адрес, TLS/Reality и доступные параметры конфигурации.
- Статистика трафика и график в PRO.

#### Настройки и интеграция с Android
- Настройки DNS и сетевых параметров Xray.
- Маршрутизация по приложениям в поддерживаемых режимах Android.
- Системное VPN-уведомление и плитка быстрых настроек.
- Несколько тем оформления.
- Проверка новых версий через GitHub Releases и загрузка APK с передачей установки системному установщику Android.

> Поддержка конкретных протоколов, транспортов и дополнительных параметров зависит от конфигурации, версии libXray и возможностей удалённого сервера. Некоторые изменения применяются после переподключения.

### Технологический стек

- Kotlin, Android SDK, Android `VpnService`
- Jetpack Compose, Material 3
- Kotlin Coroutines
- Xray через включённый `libXray.aar`
- GitHub Releases API для проверки обновлений

### Структура репозитория

```text
.
├── app/                 # Android-приложение
│   ├── libs/             # локальная библиотека libXray.aar (если включена)
│   └── src/main/         # Kotlin-код, ресурсы и AndroidManifest.xml
├── gradle/               # Gradle Wrapper и каталог версий
├── scripts/              # вспомогательные скрипты
├── tools/libXray/         # исходники/инструменты libXray
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── CHANGELOG.md
├── RELEASE.md
└── SECURITY.md
```

### Требования для сборки

- Android Studio с поддержкой Android Gradle Plugin `9.3.2`.
- JDK, совместимый с Gradle `9.5.0` и установленным Android Gradle Plugin.
- Android SDK Platform `37` и необходимые Build Tools.
- `app/libs/libXray.aar`, если используемая конфигурация проекта требует локальный AAR. Если файла нет, изучите `LIBXRAY_SETUP_RU.md` и подготовьте библиотеку отдельно.

### Сборка

1. Клонируйте репозиторий и откройте корневую папку проекта в Android Studio.
2. Проверьте наличие Android SDK Platform 37 и совместимого JDK.
3. Убедитесь, что необходимый `libXray.aar` находится в `app/libs/`.
4. Выполните Gradle Sync.
5. Для debug APK запустите **Build → Build Bundle(s) / APK(s) → Build APK(s)** либо выполните:

```bash
./gradlew assembleDebug
```

Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

Ожидаемый путь debug APK: `app/build/outputs/apk/debug/`.

Для release APK/AAB настройте подпись приложения в Android Studio/Gradle и храните ключи подписи вне репозитория. Не публикуйте keystore и пароли.

### Обновления приложения

Встроенная проверка обновлений использует опубликованные GitHub Releases. Загрузка APK выполняется системным механизмом Android DownloadManager; установка передаётся системному установщику и требует подтверждения пользователя. Проверка SHA-256 возможна, когда digest опубликован вместе с релизом.

**Важно о versionCode:** Android требует монотонного увеличения `versionCode` для обновления поверх уже установленной версии. В этом релизе `versionName` равен `1.0.0`, а `versionCode` сохранён выше предыдущего кода, чтобы не блокировать обновление с тестовой сборки `1.0.1`.

### Безопасность и приватность

- Используйте только доверенные серверы и подписки.
- Не отправляйте другим людям приватные ссылки подписок, ключи, UUID, пароли и QR-коды конфигураций.
- Не коммитьте keystore, токены и локальные файлы с секретами.
- Устанавливайте APK только из доверенного источника.
- См. [SECURITY.md](SECURITY.md) для сообщения об уязвимостях.

### Лицензии

Перед публичным распространением проверьте лицензии самого проекта, `libXray` и всех сторонних зависимостей. Компоненты могут распространяться на разных условиях; наличие их исходников в репозитории не означает, что на весь репозиторий автоматически распространяется одна лицензия.

### Ссылки

- Репозиторий: <https://github.com/TERRUM-CLOUD/Helium>
- Релизы: <https://github.com/TERRUM-CLOUD/Helium/releases>
- История изменений: [CHANGELOG.md](CHANGELOG.md)
- Подготовка libXray: [LIBXRAY_SETUP_RU.md](LIBXRAY_SETUP_RU.md)

---

## English

### About

Helium is an Android VPN client built around Xray/libXray. It provides two interface modes:

- **MIN** — a streamlined connection screen with essential controls.
- **PRO** — expanded server details, latency information, diagnostics, and network settings.

This repository contains the Android application source code. Source availability does not imply that every build has been tested on every device, Android release, or network environment.

### Features

#### Connections and profiles
- Import individual configurations and subscriptions from the clipboard, QR codes, and supported files or links.
- Xray-based profiles for VLESS, VMess, Trojan, Shadowsocks, Hysteria2, TUIC, and WireGuard, subject to the bundled core's capabilities.
- Subscription servers are grouped under their subscription; standalone profiles remain separate.
- Subscription refresh and removal, plus per-server actions.
- A leading emoji or flag in a server name is extracted and displayed as the server flag instead of remaining in the visible name.

#### Network diagnostics
- Individual and batch server latency checks.
- Configurable HTTPS probe endpoints, including custom targets.
- Ping results and in-progress check states in the server list.
- Expanded PRO server details, including protocol, transport, security, address, TLS/Reality, and available configuration parameters.
- Traffic statistics and a PRO graph.

#### Android integration and settings
- DNS and Xray network settings.
- Per-app routing where supported by Android and the selected mode.
- Persistent VPN notification and Android Quick Settings tile.
- Multiple appearance themes.
- GitHub Releases update checks and APK downloads handed off to the Android package installer.

> Actual protocol, transport, and advanced-option support depends on the profile, bundled libXray version, and remote server. Some settings take effect only after reconnecting.

### Technology

- Kotlin, Android SDK, Android `VpnService`
- Jetpack Compose and Material 3
- Kotlin Coroutines
- Xray through the bundled `libXray.aar`
- GitHub Releases API for update checks

### Build requirements

- Android Studio compatible with Android Gradle Plugin `9.3.2`.
- A JDK compatible with Gradle `9.5.0` and the selected Android Gradle Plugin.
- Android SDK Platform `37` and required Build Tools.
- `app/libs/libXray.aar` when required by the current project configuration. If it is missing, see `LIBXRAY_SETUP_RU.md` and build/stage the library separately.

### Build the app

1. Clone the repository and open its root directory in Android Studio.
2. Install Android SDK Platform 37 and configure a compatible JDK.
3. Make sure the required `libXray.aar` is available under `app/libs/`.
4. Sync the Gradle project.
5. Build a debug APK using **Build → Build Bundle(s) / APK(s) → Build APK(s)**, or run:

```bash
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

The expected debug APK location is `app/build/outputs/apk/debug/`.

For a release APK/AAB, configure signing in Android Studio/Gradle and keep signing keys outside the repository. Never commit keystores or passwords.

### App updates

The in-app updater checks published GitHub Releases. APK downloads use Android's system DownloadManager, and installation is handed to the Android package installer, which requires user confirmation. SHA-256 verification is available when a digest is published with the release.

**About versionCode:** Android requires `versionCode` to increase monotonically for in-place upgrades. This release uses `versionName` `1.0.0` while keeping a code higher than the previously tested `1.0.1` build, so users are not blocked from upgrading from that build.

### Security and privacy

- Use VPN servers and subscriptions you trust.
- Treat subscription URLs, UUIDs, passwords, configuration QR codes, and private keys as secrets.
- Do not commit keystores, access tokens, or local secret files.
- Install APKs only from trusted sources.
- See [SECURITY.md](SECURITY.md) for vulnerability reports.

### Licensing

Before redistributing the project, review the licenses of this application, libXray, and all third-party dependencies. Components may have different license terms; including their source code does not automatically place the entire repository under a single license.

### Links

- Repository: <https://github.com/TERRUM-CLOUD/Helium>
- Releases: <https://github.com/TERRUM-CLOUD/Helium/releases>
- Changelog: [CHANGELOG.md](CHANGELOG.md)
- libXray setup: [LIBXRAY_SETUP_RU.md](LIBXRAY_SETUP_RU.md)
