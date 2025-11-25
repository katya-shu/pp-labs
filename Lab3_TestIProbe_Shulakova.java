package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Status;

import java.util.Arrays;

/**
 * Демонстрація неблокувального "зонда" (перевірки наявності повідомлення без блокування).
 * Ранг 0 розсилає масив int усім іншим; інші ранги у циклі викликають iProbe()
 * і лише після того, як статус стане доступним (не null), виконують recv().
 */
public class Lab3_TestIProbe_Shulakova {
    public static void main(String[] args) throws MPIException, InterruptedException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Отримуємо номер процесу (ранг) і розмір групи
        int rank = MPI.COMM_WORLD.getRank();
        int size = MPI.COMM_WORLD.getSize();

        int n = 5;
        int[] buf = new int[n];

        if (rank == 0) {
            // 3) Відправник формує дані
            for (int i = 0; i < n; i++) buf[i] = 100 + i;

            // 4) Блокувальні send усім іншим рангам з тегом 11
            for (int dst = 1; dst < size; dst++) {
                MPI.COMM_WORLD.send(buf, n, MPI.INT, dst, 11);
                System.out.println("rank=0: надіслано до " + dst + " → " + Arrays.toString(buf));
            }
        } else {
            // 5) Неблокувальна перевірка наявності повідомлення від rank=0 з тегом 11
            Status st = null;
            while (st == null) {
                st = MPI.COMM_WORLD.iProbe(0, 11); // iProbe НЕ блокує — повертає null, якщо ще нічого немає
                // (Опційно) невелика пауза, щоб не крутити гарячий цикл
                if (st == null) Thread.sleep(1);
            }

            // 6) Як тільки статус з’явився — можна подивитися атрибути і виконати приймання
            int count = st.getCount(MPI.INT);          // скільки елементів прийде
            int src   = st.getSource();                // від кого прийде
            int tag   = st.getTag();                   // з яким тегом
            System.out.println("rank=" + rank + ": iProbe=OK, count=" + count + ", src=" + src + ", tag=" + tag);

            // 7) Тепер блокуємось на recv() і забираємо саме повідомлення
            int[] recv = new int[count];
            MPI.COMM_WORLD.recv(recv, count, MPI.INT, src, tag);
            System.out.println("rank=" + rank + ": отримано " + Arrays.toString(recv));
        }

        // 8) Завершення MPI
        MPI.Finalize();
    }

    /*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab3_TestIProbe_Shulakova
     */
    /*
    Вивід:
    rank=1: iProbe=OK, count=5, src=0, tag=11
rank=1: отримано [100, 101, 102, 103, 104]
rank=2: iProbe=OK, count=5, src=0, tag=11
rank=3: iProbe=OK, count=5, src=0, tag=11
rank=2: отримано [100, 101, 102, 103, 104]
rank=3: отримано [100, 101, 102, 103, 104]

     */
}
