# MESHFOSS + дополнительный вход «Моя школа»

Основа Android-приложения подключена как Git submodule из
[fourtexec/MESHFOSS](https://github.com/fourtexec/MESHFOSS), закреплённый на
конкретном upstream-коммите. Это полноценный исходный проект, а не новый
Compose-каркас.

## Получить исходники

Клонировать репозиторий с подмодулем:

```bash
git clone --recurse-submodules https://github.com/ivanmaspa/mesh-expressive-tz.git
cd mesh-expressive-tz
```

Если репозиторий уже клонирован без подмодуля:

```bash
git submodule update --init --recursive
```

## Сборка

GitHub Actions собирает исходный MESHFOSS из каталога `MESHFOSS/`:
JDK 17, Android SDK 37.1, Gradle Wrapper upstream-проекта.

## Цель доработки

Сохранить все экраны и возможности MESHFOSS и добавить отдельный второй
вариант входа в ФГИС «Моя школа» через ЕСИА, исследованный в
[МЭШ Expressive](https://github.com/ametistik1337/mesh_expressive).

Важно: протокол ЕСИА/«Моя школа» из МЭШ Expressive является исследованной
реализацией, а не подтверждённым публичным API. Он должен быть изолирован от
QR-входа МЭШ, не должен перехватывать или подменять основной вход, а токены
должны храниться только в защищённом хранилище Android Keystore.

## Лицензия

Основной проект MESHFOSS распространяется по GPL-3.0. Сохраняются исходные
лицензионные и авторские уведомления внутри подмодуля.
