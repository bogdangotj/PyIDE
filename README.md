<p align="center">
  <img src="docs/icon.png" width="96" alt="PyIDE icon">
</p>

<h1 align="center">PyIDE</h1>

<p align="center">
  <b>Python IDE для Android</b> — редактор кода, терминал, консоль Python и pip в одном приложении.
</p>

<p align="center">
  <a href="https://github.com/bogdangotj/PyIDE/releases/latest"><img src="https://img.shields.io/github/v/release/bogdangotj/PyIDE?label=release&color=1565C0" alt="Latest release"></a>
  <a href="https://github.com/bogdangotj/PyIDE/actions/workflows/build.yml"><img src="https://github.com/bogdangotj/PyIDE/actions/workflows/build.yml/badge.svg" alt="Build APK"></a>
  <img src="https://img.shields.io/badge/license-MIT-green" alt="MIT License">
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/Python-3.15-3776AB?logo=python&logoColor=white" alt="Python 3.15">
</p>

---

## Скачать

Готовый APK лежит в разделе [Releases](https://github.com/bogdangotj/PyIDE/releases/latest).

- **PyIDE** — основной IDE (`ru.pyide`).
- **PyPIP** — необязательный помощник для пакетов с C-расширениями (`ru.pypip`), версия 3.0.

Требования: Android 7.0+ (API 24), архитектуры `arm64-v8a` и `x86_64`.

Для Windows и Linux есть десктопная версия — см. раздел [PyIDE Desktop](#pyide-desktop-windows-и-linux).

## Возможности

### Редактор кода
- Подсветка синтаксиса Python, вкладки для нескольких файлов.
- Номера строк: включение, размер и сторона (слева/справа).
- Автодополнение, автозакрытие скобок и кавычек, быстрая панель символов.
- Найти и заменить (с учётом регистра), форматирование кода.
- Умные Отменить/Повторить: кнопки на нижней панели, пункты меню и Ctrl+Z / Ctrl+Shift+Z / Ctrl+Y. Быстрый набор слова отменяется одним шагом, автозакрытые скобки и кавычки убираются вместе с текстом.
- Линтер `pyflakes` в реальном времени и по запросу: короткая первая ошибка показывается прямо в строке статуса. В правом углу той же строки — позиция курсора: «Строка: 2  Символ: 3».
- Компиляция в `.pyc`, запуск `.py` и `.pyc`, `.txt` открываются как текст.

### Запуск
- Круглая кнопка запуска и кнопка остановки, окно вывода, поле ввода для `input()`.
- Автосохранение перед запуском.
- **Работа в фоне**: скрипт продолжает выполняться после сворачивания приложения, в статус-баре висит уведомление.

### Режимы
- **Интерпретатор** — консоль Python (REPL).
- **Терминал** — `help`, `ls`, `cd`, `cat`, `mkdir`, `rm`, `touch`, `echo`, `python`, `pip`, `pypip`.
- **Pip** — установка пакетов с PyPI, проверка и установка обновлений pip.
- **PyPIP** — поиск готовых Android-колёс и сборка простых C-расширений.

### PyPIP 3.0
- Протокол 2 и список возможностей в рукопожатии; PyIDE 1.8 предупреждает, если помощник старше 3.0.
- Кэш колёс с лимитом 500 МБ и вытеснением старых (LRU), кэш индексов с ETag и работой офлайн.
- Команды терминала: `pypip status`, `pypip search <пакет>`, `pypip versions <пакет>`, `pypip resolve`, `pypip install`, `pypip rollback <пакет>`, `pypip clear`.
- Проверка целостности файлов wheel по `RECORD` (SHA-256 и размер) и атомарная установка с откатом при ошибке.
- Локальный кэш установленных и собранных колёс: повторная установка без сети, откат на прошлую версию и переиспользование своих сборок после обновления PyIDE.
- Понятный журнал: откуда взято колесо, родное оно или чистое, размер и занятость кэша.
- Если PyPIP не установлен, в `Настройки → Запуск` и «О программе» есть **Установить PyPIP** с выбором версии: 3.0 (современная) или 2.0 (старая, намного хуже).
- Если PyPIP установлен — **Проверить обновления PyPIP**.

### Обновления
- Проверка релизов на GitHub при запуске (не чаще раза в сутки) и вручную в `Настройки → Сеть` («Проверить обновления», «Проверить обновления pip», «Проверить обновления PyPIP», «Установить PyPIP»).
- Если на GitHub версия новее, приложение показывает обе версии и список изменений релиза и спрашивает, установить ли обновление. Если ваша версия новее или совпадает с GitHub, оно так и сообщает и ничего не предлагает.
- **Умное обновление**: если для всех шагов между вашей версией и новой есть патчи (`PyIDE-patch-<from>-to-<to>.patch` в релизе новой версии), приложение скачивает и применяет патчи по порядку и собирает новый APK (пример: 1.9.0 → 2.2.1 = патчи 1.9.0→2.0.0, 2.0.0→2.1.0, 2.1.0→2.2.1). Каждый шаг проверяется по SHA-256. Если патчей нет, остаётся только полное обновление.
- **Полное обновление**: скачивает готовый APK из релиза.
- Для установки APK приложение просит разрешение Android «Установка неизвестных приложений». После загрузки установщик открывается сам.
- Формат патча PYDP1 (магия, SHA-256 старого и нового файла, команды COPY/DATA) реализован на чистой Java в `Patch.java`; на ПК патчи создаёт и применяет `tools/PatchTool.java`: `diff <old.apk> <new.apk> <patch>` и `apply <old.apk> <patch> <new.apk>`.
- **Автоматический патч в CI**: workflow `.github/workflows/patch.yml` запускается при публикации релиза (или вручную с указанием тега). Он ждёт в релизе `PyIDE-release.apk`, берёт APK прошлого релиза PyIDE, строит `PyIDE-patch-<from>-to-<to>.patch` через `PatchTool` и загружает патч в новый релиз.

### Внешний вид и настройки
- 11 тем: Dark, Light, Monokai, Dracula, AMOLED, Mono Industrial, Merbivore, Merbivore Soft, Idle Fingers, Gruvbox Dark Hard, GitHub Dark.
- Шрифты: JetBrains Mono, Source Code Pro, Cascadia Code, Fira Code, IBM Plex Mono, Ubuntu Mono, Roboto Mono, Monocraft, Nerd-варианты и свой TTF/OTF. Названия шрифтов в настройках показаны самими этими шрифтами.
- Размер шрифта 8–36, настройка пунктов меню, поиск по настройкам.
- «Перейти к строке» в меню: номер строки и, если нужно, номер символа.
- Кодировка открытия файлов: UTF-8, GBK, GB2312 (сохранение всегда в UTF-8).
- Показ невидимых символов: пробелы, табуляции и концы строк.
- «Не выключать экран во время выполнения кода» в `Настройки → Запуск`.
- Удаление файлов перемещает их в корзину; в окне открытия корзину можно открыть, восстановить файл или очистить её.
- Начальный код нового `main.py` — `print(":)")`.
- Два языка интерфейса: русский и английский (выбирается по языку системы).
- Встроенная справка с быстрым поиском по ключевым словам: результаты — карточки с подсветкой слов, сортировка по числу совпадений, клик открывает раздел. Поиск есть в меню справки, в меню трёх точек и в боковом меню.
- Ненавязчивые анимации Material You (появление окон и диалогов, отклик кнопок и строк меню, переключение вкладок) и их выключатель в `Настройки → Вид`.
- Вкладка `Настройки → Сеть` для проверки обновлений PyIDE, pip и PyPIP.
- Вкладка `Настройки → Разрешения`: необязательные разрешения для проектов — доступ ко всем файлам, камера, Bluetooth, фото и видео, музыка и аудио. Приложение спрашивает их только по нажатию «Разрешить».
- В справке есть раздел «Версия для ПК» с описанием и ссылкой на PyIDE Desktop для Windows и Linux.
- Экран лицензий open-source компонентов.

### Архив версии Python
В `Настройки → Запуск` можно выбрать `.tar.gz` или `.zip` архив с исходниками Python (например, с python.org). Архив распаковывается, его `Lib` ставится первой в путь импорта — стандартная библиотека берётся из архива. Ядро интерпретатора при этом остаётся встроенным (Python 3.15); в окне «О программе» показаны обе версии.

## PyIDE Desktop (Windows и Linux)

Десктопная версия на Python + Tkinter (ветка `desktop`). Работает на системном Python компьютера.

Запуск из исходников (нужен Python 3.9+ с Tkinter):

```bash
python -m pip install pyflakes   # по желанию: линтер в редакторе
python pyide_desktop.py          # или: python -m pyide
```

Сборка одного исполняемого файла (PyInstaller):

```bash
python -m pip install pyinstaller
python -m pip install pyinstaller
pyinstaller --noconfirm --onefile --windowed --name PyIDE --paths . --add-data "pyide/fonts;pyide/fonts" pyide_desktop.py
# Linux/macOS: замените ; на : в --add-data
```

Готовые сборки собирает GitHub Actions (`.github/workflows/desktop.yml`) при пуше в ветку `desktop` и по тегам `desktop-v*`: артефакты `PyIDE-Desktop-Windows` (`PyIDE.exe`) и `PyIDE-Desktop-Linux` (`PyIDE`). Для тега `desktop-v*` workflow также создаёт релиз GitHub с файлами `PyIDE-Desktop-Windows.exe` и `PyIDE-Desktop-Linux`. Тесты: `python test_pyide.py` (на Linux без экрана: `xvfb-run -a python test_pyide.py`).

Что есть:
- Панель инструментов под меню (новый файл, открыть, сохранить, запуск, стоп, поиск, настройки, справка), акцентная линия у активной вкладки и активной панели.
- Анимации: плавное появление диалогов, плавная смена цвета кнопок при наведении, индикатор запуска в строке состояния. Выключатель — `Настройки → Вид → Анимации`.
- Архив версии Python в `Настройки → Запуск`: `.tar.gz`, `.tar.xz` или `.zip` с python.org. Если в архиве есть исполняемый файл Python (Windows embeddable zip, переносная сборка), скрипты, консоль Python, pip и терминал работают через него. Если только исходники — их `Lib` добавляется в путь импорта системного Python. Архив можно удалить кнопкой; выбранная версия показана в настройках и в окне «О программе».
- Вкладки файлов, подсветка синтаксиса, номера строк (слева/справа), автодополнение, автозакрытие скобок и кавычек, умные отменить/повторить.
- Поиск и замена (с учётом регистра), переход к строке, форматирование кода, компиляция в `.pyc`.
- Линтер `pyflakes` в реальном времени: первая ошибка в строке состояния, клик показывает все ошибки.
- 11 тем, настройки с поиском (с иконкой лупы), справка с поиском, русский и английский языки. Окно настроек сразу перекрашивается при смене темы.
- Шрифты как в Android: системный моноширинный, JetBrains Mono, Source Code Pro, JetBrains Mono Nerd, Hasklig Nerd, Cascadia Code, Fira Code, IBM Plex Mono, Ubuntu Mono, Roboto Mono, Monocraft и свой TTF/OTF. Файлы шрифтов лежат в `pyide/fonts/` и вшиты в exe. Названия шрифтов в списке показаны этими шрифтами.
- В строке состояния — позиция курсора («Строка: 2  Символ: 3») и линтер.
- Панели: «Вывод» (результат запуска и поле ввода для `input()`), «Терминал» (`help`, `ls`, `cd`, `cat`, `mkdir`, `rm`, `touch`, `echo`, `python`, `pip` и системные команды; в Windows внешние команды идут через встроенный PowerShell), «Python» (консоль), «Pip» (установка пакетов, список, обновление pip).
- Обновление по кнопке «Проверить обновления» (в настройках, в меню «Справка» и в окне «О программе»): приложение ищет релиз GitHub с тегом `desktop-v*`, скачивает файл для Windows или Linux и перезапускается.

Чем отличается от Android-версии:
- PyPIP не нужен и удалён: на ПК pip ставит пакеты сам.
- Установка APK и умное обновление убраны: обновление идёт целым exe/бинарником по кнопке «Проверить обновления» из релизов `desktop-v*`.
- Корзина убрана: файл удаляется навсегда после подтверждения.
- Нет работы в фоне с уведомлением и «не выключать экран».
- Анимации простые (появление диалогов, наведение кнопок, индикатор запуска), а не Material You; архив версии Python работает, но не заменяет встроенный интерпретатор, а запускает свой из архива или добавляет его `Lib`.
- Невидимые символы подсвечиваются цветом, а не заменяются точками.
- Вместо жестов телефона — меню, вкладки и горячие клавиши (полный список в справке, F1).
- Настройки: `%APPDATA%\PyIDE\settings.json` (Windows) или `~/.config/PyIDE/settings.json` (Linux).

## Скриншоты

| Редактор | Запуск и вывод | Меню режимов | Терминал |
| --- | --- | --- | --- |
| ![Редактор](docs/screenshots/main.png) | ![Запуск](docs/screenshots/run.png) | ![Меню](docs/screenshots/menu.png) | ![Терминал](docs/screenshots/terminal.png) |

| Справка | Поиск в справке | Настройки → Сеть |
| --- | --- | --- |
| ![Справка](docs/screenshots/help.png) | ![Поиск в справке](docs/screenshots/help_search.png) | ![Настройки → Сеть](docs/screenshots/network.png) |

## Сборка из исходников

Что нужно: JDK 17, Android SDK (compileSdk 37), Python 3.15, Gradle 9.6.0.

> Большие бинарные файлы PyPIP (`jniLibs` и `toolchain`) хранятся в Git LFS. Перед клонированием установите [Git LFS](https://git-lfs.com/), затем выполните `git lfs install && git clone https://github.com/bogdangotj/PyIDE.git`.

```bash
cd android-ide

# 1. Укажите путь к Android SDK
echo "sdk.dir=C:/Android/Sdk" > local.properties

# 2. Создайте keystore.properties для подписи release (по желанию)
#    storeFile=release.keystore
#    storePassword=...
#    keyAlias=...
#    keyPassword=...

# 3. Соберите APK
gradle :app:assembleRelease
```

Готовый файл: `android-ide/app/build/outputs/apk/release/app-release.apk`.

Путь к Python для Chaquopy по умолчанию — `C:/Program Files/Python315/python.exe`. Его можно переопределить:

```bash
gradle :app:assembleRelease -PbuildPython=/usr/bin/python3.15
```

## Структура репозитория

```
android-ide/          Android-приложение (Java + Chaquopy)
  app/                Основное приложение PyIDE
  pypip/              Помощник PyPIP
pyide/                PyIDE Desktop (Python + Tkinter)
pyide_desktop.py      Запуск PyIDE Desktop (и вход для PyInstaller)
test_pyide.py         Тесты PyIDE Desktop
docs/screenshots/     Скриншоты Android-приложения
.github/workflows/    CI: build.yml (APK), patch.yml (патчи), desktop.yml (Windows/Linux)
```

## Технологии

- [Chaquopy](https://chaquo.com/chaquopy/) 17.2.0 — Python 3.15 внутри Android.
- Android Gradle Plugin 9.4.1, Java 17, minSdk 24, targetSdk 37.
- `pyflakes` для проверки кода, `pip` для пакетов.

## Лицензия

Код проекта распространяется по лицензии [MIT](LICENSE). Лицензии сторонних компонентов и шрифтов лежат в `android-ide/app/src/main/assets/licenses/`.

© 2026 Kostyl Studios
