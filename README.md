# IV-Bans

[![Paper](https://img.shields.io/badge/Paper-1.20-2f6fb3?style=flat-square)](https://papermc.io/)
![Minecraft](https://img.shields.io/badge/Minecraft-1.20-3fa34d?style=flat-square)
![Java](https://img.shields.io/badge/Java-17-orange?style=flat-square)
![Version](https://img.shields.io/badge/version-1.0.0-blue?style=flat-square)

Range IP ban plugin

[Скачать последний релиз](https://github.com/InkVortexOff/iv-bans/releases/latest) · [Все релизы](https://github.com/InkVortexOff/iv-bans/releases) · [Сообщить о проблеме](https://github.com/InkVortexOff/iv-bans/issues)

## Возможности

- **Range IP ban plugin**
- Команда `/ivban` — Ban a range of IP addresses with a delay between bans
- Команда `/ivcancel` — Cancel a running range ban
- Гибкая конфигурация (`config.yml`): разделы `ban-command`, `delay-ms`.

## Команды

| Команда | Описание |
| --- | --- |
| `/ivban` | Ban a range of IP addresses with a delay between bans · `/ivban <startIP> <endIP> <delayMs>` |
| `/ivcancel` | Cancel a running range ban · `/ivcancel` |

## Права

| Право | Назначение |
| --- | --- |
| `ivbans.admin` | Allows use of all IV-Bans commands |

## Установка

1. Скачайте `IV-Bans-1.0.0.jar` со страницы релизов.
2. Положите jar в папку `plugins/` сервера Paper.
3. Запустите сервер — конфигурация появится в `plugins/IV-Bans/config.yml`.

## Сборка из исходников

```bash
mvn clean package
```

## Автор

Разработано студией **InkVortexOff**.

## Лицензия

MIT — см. файл [LICENSE](LICENSE).
