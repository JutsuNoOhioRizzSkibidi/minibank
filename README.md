<div align="center">

<img src="https://cdn.jsdelivr.net/gh/devicons/devicon@latest/icons/java/java-original.svg" width="90" alt="Java">

# MiniBank

</div>

## Этап 2 Сравнение пулов потоков

| Режим | Время мс | Количество потоков | Максимум ожидающих задач |
|---|---:|---:|---:|
| Single | 2964,90 | 1 | 999 |
| Fixed | 774,02 | 4 | 996 |
| Cached | 87,44 | 204 | 23 |

## Этап 7 Эксперимент с Virtual Threads

Условия эксперимента:

1) Количество задач: 1000.
2) Задержка каждой задачи: 20 мс.
3) Количество потоков FixedThreadPool: 4.

| Режим | Завершено задач | Время, мс |
|---|---:|---:|
| FixedThreadPool | 1000 | 5122,65 |
| Virtual Threads | 1000 | 34,46 |
