# CampfireTimer

Плагин для Spigot/Paper (Minecraft 26.4.1+), который тушит костры через заданное время.

## Возможности

- Костёр гаснет через `burn-time-seconds` секунд после зажигания.
- **Shift+ПКМ** по костру показывает, сколько времени осталось до погасания.
- **ПКМ палкой** по горящему костру продлевает горение на `stick-extend-seconds` секунд. Палка тратится (в креативе не тратится). Время горения не может превысить `max-burn-time-seconds`.
- Все параметры и сообщения лежат в `plugins/CampfireTimer/config.yml`.
- Команды `/campfire` для управления из игры.
- Таймеры сохраняются в `plugins/CampfireTimer/timers.yml` и не теряются после перезапуска сервера.

## Сборка

Нужны JDK 25 и Maven (сервер Minecraft 26.4.1 тоже требует Java 25):

```bash
mvn package
```

Готовый файл: `target/CampfireTimer-1.0.0.jar`. Положите его в папку `plugins` сервера.

## Команды

Команда: `/campfire` (алиасы: `/cf`, `/campfires`, `/kostry`). Команды находят костёр, на который смотрит игрок.

| Команда | Права | Что делает |
| --- | --- | --- |
| `/campfire help` | — | Список команд |
| `/campfire info` | `campfiretimer.use` | Показать остаток времени у костра |
| `/campfire list` | `campfiretimer.admin` | Список всех костров под присмотром |
| `/campfire extend <секунды>` | `campfiretimer.admin` | Продлить горение (не выше максимума) |
| `/campfire set <секунды>` | `campfiretimer.admin` | Задать остаток времени (`0` — потушить) |
| `/campfire extinguish` | `campfiretimer.admin` | Потушить костёр |
| `/campfire reload` | `campfiretimer.admin` | Перезагрузить конфиг |

## Права

- `campfiretimer.use` — Shift+ПКМ для проверки времени и продление палками (по умолчанию: все).
- `campfiretimer.admin` — команды управления (по умолчанию: операторы).

## Конфиг

`config.yml` создаётся при первом запуске. Основные параметры в секции `settings`:

- `burn-time-seconds` — время горения после зажигания (по умолчанию 300).
- `max-burn-time-seconds` — максимальное время горения (по умолчанию 3600).
- `stick-extend-seconds` — сколько секунд добавляет одна палка (по умолчанию 60).
- `consume-stick`, `stick-enabled`, `check-enabled` — поведение палок и проверки.
- `command-reach-distance`, `check-interval-ticks`, `save-timers`, `register-untracked-campfires`.
- `extinguish-sound`, `extinguish-particles`, `extend-sound` — звуки и частицы.

Секции `time` и `messages` задают формат времени и все тексты плагина.
