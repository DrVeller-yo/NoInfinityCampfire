# CampfireTimer

Плагин для Spigot/Paper (Minecraft 26.4.1+), который тушит костры через заданное время.

## Возможности

- Костёр гаснет через `burn-time-seconds` секунд после зажигания (по умолчанию 180 секунд, 3 минуты).
- **Shift+ПКМ** по костру показывает, сколько времени осталось до погасания.
- **ПКМ топливом** по горящему костру продлевает горение. Каждый предмет даёт своё время (секция `fuels`). Предмет тратится (в креативе не тратится). Время горения не может превысить `max-burn-time-seconds`.
- Поставленные факелы исчезают через `torches.lifetime-seconds` секунд.
- Каждые `hand-torches.check-interval-seconds` секунд у каждого игрока есть шанс `hand-torches.extinguish-chance-percent` процентов, что один факел в руке превратится в палку. Игрок получает сообщение в чат.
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

- `burn-time-seconds` — время горения после зажигания (по умолчанию 180).
- `max-burn-time-seconds` — максимальное время горения (по умолчанию 3600).
- `fuel-enabled`, `consume-fuel`, `check-enabled` — поведение топлива и проверки.
- `fuels` — список предметов-топлива: `ID предмета: секунды`.
- `torches` — исчезновение поставленных факелов.
- `hand-torches` — проверка факелов в руке игрока (интервал и шанс).
- `command-reach-distance`, `check-interval-ticks`, `save-timers`, `register-untracked-campfires`.
- `extinguish-sound`, `extinguish-particles`, `extend-sound` — звуки и частицы.

Секции `time` и `messages` задают формат времени и все тексты плагина.
