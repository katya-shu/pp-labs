package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Status;

/**
 * ЛАБА 3 — приклад використання MPI.Comm.probe()
 *
 * Що демонструється:
 * 1) Блокувальне "прощупування" (probe) на боці приймача:
 *    - очікування доступності повідомлення (джерело і тег відомі);
 *    - отримання метаданих через Status (source, tag, getCount()).
 * 2) Подальше звичайне приймання recv після probe з тими самими (source, tag).
 *
 * Ключові поняття:
 * - probe() НЕ приймає дані, лише повідомляє, що повідомлення доступне,
 *   і дозволяє дізнатися його розмір/атрибути через Status.
 * - getCount(datatype) повертає кількість елементів типу datatype у повідомленні.
 * - Після probe обов’язково викликаємо відповідний recv(), інакше повідомлення лишиться у черзі.
 */
public class Lab3_TestProbe_Shulakova {
    public static void main(String[] args) throws MPIException, InterruptedException {
        // 1) Ініціалізація середовища MPI: має бути викликано ПЕРШИМ у програмі з MPI
        MPI.Init(args);

        // Розмір пересилуваного масиву
        int n = 5;

        // 2) Визначаємо свій ранг у комунікаторі COMM_WORLD (0..size-1)
        int rank = MPI.COMM_WORLD.getRank();

        // 3) Скільки процесів у COMM_WORLD
        int size = MPI.COMM_WORLD.getSize();

        // Роль процесів:
        // rank==0 — відправник; усі інші ранги — приймачі, які спершу роблять probe(), потім recv()
        if (rank == 0) {
            // Буфер для відправлення: 5 цілих (значення тут не важливі для демонстрації)
            int[] array = new int[n];

            // Відправляємо ОДНАКОВЕ повідомлення кожному приймачу з тегом 1
            for (int i = 1; i < size; i++) {
                // БЛОКУВАЛЬНЕ відправлення: send(buf, count, type, dest, tag)
                // dest = i (конкретний процес), tag = 1 (ідентифікатор повідомлення)
                MPI.COMM_WORLD.send(array, n, MPI.INT, i, 1);
                System.out.println("rank = " + rank + " відправлено до " + i);
            }
        } else {
            // На приймачі спершу «прощупуємо» наявність повідомлення від rank 0 з тегом 1.
            // probe(source, tag) — БЛОКУЄТЬСЯ, доки повідомлення не стане доступним у вхідній черзі.
            Status st = null;
            while (st == null) {
                // Після повернення з probe отримаємо об’єкт Status з метаданими повідомлення.
                st = MPI.COMM_WORLD.probe(0, 1);
            }

            // Витягаємо з Status метадані повідомлення:
            // 1) Кількість елементів типу MPI.INT, які ПРИЙДУТЬ у наступному recv()
            System.out.println("st.getCount(MPI.INT) = " + st.getCount(MPI.INT));
            // 2) Тег повідомлення
            System.out.println("st.getTag() = " + st.getTag());
            // 3) Джерело (ранг відправника)
            System.out.println("st.getSource() = " + st.getSource());

            // Створюємо приймальний буфер потрібного розміру (n елементів)
            int[] array = new int[n];

            // Тепер виконуємо безпосередній прийом ІЗ ТИМИ Ж (source, tag), що використовували у probe()
            // Це фактично зніме повідомлення з вхідної черги і скопіює у буфер.
            MPI.COMM_WORLD.recv(array, n, MPI.INT, 0, 1);

            System.out.println("rank = " + rank + " отримано");
        }

        // 4) Коректне завершення роботи MPI — ПІСЛЯ всіх комунікацій
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab3_TestProbe_Shulakova
 */
/*
Вивід:
st.getCount(MPI.INT) = 5
st.getTag() = 1
st.getSource() = 0
rank = 1 отримано
rank = 0 відправлено до 1
rank = 0 відправлено до 2
rank = 0 відправлено до 3
st.getCount(MPI.INT) = 5
st.getCount(MPI.INT) = 5
st.getTag() = 1
st.getTag() = 1
st.getSource() = 0
st.getSource() = 0
rank = 2 отримано
rank = 3 отримано
 */
