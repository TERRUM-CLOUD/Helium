# Helium changelog

## 0.10.12-beta (versionCode 31)
- Added HTTP GET/HEAD method selection for latency checks and a subscription-derived target option (recognized metadata keys: `pingTarget`, `pingUrl`, `testUrl`, `urlTest`).
- Added DNS source selection: subscription, Cloudflare, Google, or custom DNS; selected DNS is applied to the Xray runtime configuration.
- Improved server-name emoji extraction to preserve full emoji graphemes, including flags and joined emoji.
- Made the notification ping action use the running service path and pass the configured probe type, target, timeout, and HTTP method.
- Hardened VMess filter discovery for profiles whose raw configuration identifies VMess.

## 0.10.11-beta
 — versionCode 30

- Улучшен поиск активной VPN-сети для проверки публичного IP.
- Удалена фиктивная заглушка баннера подписки с надписями HELIUM / SUBSCRIPTION.
- Кнопка пинга выбранного сервера вынесена в компактную круглую кнопку рядом с MIN/PRO на главном экране.
- Нормализованы идентификаторы протоколов в фильтре, включая VMess.
- Первый emoji в имени сервера используется как его значок.
- JSON-конфигурации форматируются с отступами и подсветкой ключей, строк, чисел и логических значений.
- Тема переименована в «Бугт-Вуги».
- Нижняя навигация получила более контрастное выделение и короткий тактильный отклик.
