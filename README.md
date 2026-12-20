# Perly GUI 1.1.0 (Fabric, Minecraft 1.21.4, Java 21)

Полная замена ванильного интерфейса: главное меню, «Играть» (серверы + миры), настройки, пауза.

## Версии
| Компонент | Версия |
|---|---|
| Minecraft | 1.21.4 |
| Yarn | 1.21.4+build.8 |
| Fabric Loader | 0.16.10 |
| Fabric API | 0.119.2+1.21.4 |
| Fabric Loom | 1.9-SNAPSHOT |
| Gradle | 8.12 |
| Java | 21 |

Версии Yarn/Loader/Fabric API заданы в `gradle.properties`.

## Сборка

### GitHub Actions
Workflow `.github/workflows/build.yml` сам ставит JDK 21 и Gradle 8.12 и запускает `gradle build`.
Готовый jar (`perly-gui-1.1.0.jar`) выкладывается как артефакт `perly-gui`.
Файлов `gradlew` / `gradle-wrapper.jar` в архиве нет, поэтому workflow вызывает `gradle`, а не `./gradlew`.

### Локально
Нужны JDK 21 и Gradle 8.12+ (или IntelliJ IDEA: открыть папку как Gradle-проект).

    gradle wrapper --gradle-version 8.12   # один раз, создаёт gradlew и gradle-wrapper.jar
    ./gradlew build                        # jar: build/libs/perly-gui-1.1.0.jar

## Статус
Исходники проверены статически (синтаксис, импорты, сверка с API Yarn 1.21.4, конфигурация Loom/Gradle,
Fabric metadata, Mixin). Полная сборка при проверке не выполнялась. Если `build` выдаст ошибки,
пришлите текст лога.

## Как подменяются экраны
`mixin/MinecraftClientMixin` перехватывает `MinecraftClient.setScreen` и через `ScreenRouter` заменяет
TitleScreen, GameMenuScreen, OptionsScreen, SelectWorldScreen и MultiplayerScreen на экраны `cc.perly.gui.screen.*`.
Других регистраций событий в моде нет.

## Структура
- `ui/PerlyScreen` — база: дизайн-пространство 1344x756, скругления, текст (Inter), иконки, анимации
- `ui/Btn`, `ui/Field` — кнопка и текстовое поле
- `screen/PerlyMainMenuScreen`, `PerlyPlayScreen`, `PerlySettingsScreen`, `PerlyPauseScreen`,
  `PerlyServerEditScreen`, `PerlyWorldRenameScreen`, `PerlyConfirmScreen`
