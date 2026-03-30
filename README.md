# Маклер: система обміну квартир

Проєкт реалізує всі пункти курсового завдання:

- об'єктно-орієнтовану модель предметної області;
- консольну логіку `Broker`;
- REST API на вбудованому Java HTTP-сервері;
- клієнтську частину на HTML, CSS, JavaScript;
- збереження квартир і заявок у JSON;
- алгоритм пошуку відповідного варіанту обміну;
- тестування та контрольний приклад.

## Структура

- `src/Apartment.java` і `src/ExchangeRequest.java` — сутності предметної області.
- `src/Broker.java` — консольне меню та робота з картотекою.
- `src/ExchangeMatcher.java` — спільний алгоритм пошуку відповідностей.
- `src/JSONStorage.java` — збереження даних у `data/*.json`.
- `src/ApiServer.java` — REST API та роздача статичних файлів.
- `src/ProjectSelfTest.java` — вбудований self-test типових сценаріїв.
- `public/` — клієнтський інтерфейс.
- `docs/object-oriented-analysis.md` — ОО-аналіз предметної області.
- `docs/control-example.md` — контрольний приклад і результати тестування.

## Запуск

Скомпілювати проєкт:

```bash
javac -cp target/dependency/json-20231013.jar -d out src/*.java
```

Запустити сервер:

```bash
java -cp out:target/dependency/json-20231013.jar ApiServer
```

Після запуску відкрити:

```text
http://localhost:8080
```

Запустити консольний режим:

```bash
java -cp out:target/dependency/json-20231013.jar Broker
```

Запустити автоматизовану перевірку:

```bash
java -cp out:target/dependency/json-20231013.jar ProjectSelfTest
```

## Алгоритм пошуку

Відповідність між двома варіантами обміну вважається знайденою, якщо:

- збігається кількість кімнат;
- збігається поверх;
- різниця площі становить не більше 10%.

Цей самий алгоритм використовується в консолі, REST API і веб-інтерфейсі.

