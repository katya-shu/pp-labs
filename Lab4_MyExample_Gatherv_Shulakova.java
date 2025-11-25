package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;
/*
приклад з «нерівними шматками»:
кожен процес надсилає різну кількість елементів,
root збирає все в один масив у правильних позиціях.
При цьому розміри і зсуви обчислюються динамічно (не хардкодно),
і root роздає їх усім через bcast, щоб виклик gatherv був коректний
 на кожному рангу.
 */
public class Lab4_MyExample_Gatherv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізуємо MPI
        MPI.Init(args);

        // 2) Базові параметри комунікації
        int rank = MPI.COMM_WORLD.getRank();   // ранг поточного процесу
        int np   = MPI.COMM_WORLD.getSize();   // загальна кількість процесів

        // 3) Локальні дані КОЖНОГО процесу: робимо нерівний розмір
        //    Напр., процес 0 шле 2 елементи, 1 -> 3, 2 -> 4, ... (rank + 2)
        int localN = rank + 2;
        int[] local = new int[localN];

        // Заповнюємо локальний масив впізнаваними значеннями:
        // наприклад, 100*rank + i
        for (int i = 0; i < localN; i++) {
            local[i] = rank * 100 + i;
        }
        System.out.println("rank=" + rank + " | local=" + Arrays.toString(local));

        // 4) Спочатку root збере від усіх КІЛЬКІСТЬ елементів (по 1 числу з кожного)
        int root = 0;
        int[] sendLocalCount = new int[]{ localN }; // те, що шле кожен процес (1 число)
        int[] recvCounts = new int[np];             // сюди root збере всі localN
        MPI.COMM_WORLD.gather(sendLocalCount, 1, MPI.INT,
                recvCounts,     1, MPI.INT,
                root);

        // 5) На root обчислюємо масив зсувів (displs) і сумарну довжину приймального буфера
        int[] displs = new int[np];
        int total = 0;
        if (rank == root) {
            for (int i = 0; i < np; i++) {
                displs[i] = total;      // зсув для i-го процесу в загальному масиві
                total += recvCounts[i]; // нарощуємо сумарну довжину
            }
        }

        // 6) Роздаємо (bcast) recvCounts і displs усім процесам,
        //    щоб виклик gatherv був «узгоджений» по аргументах
        //    (у Java-обгортці часто зручно, коли всі мають валідні масиви).
        MPI.COMM_WORLD.bcast(recvCounts, recvCounts.length, MPI.INT, root);
        MPI.COMM_WORLD.bcast(displs,    displs.length,    MPI.INT, root);

        // 7) На root виділяємо приймальний буфер потрібної довжини,
        //    на інших процесах — порожній (ігнорується в gatherv, але має існувати як об'єкт)
        int[] gathered = (rank == root) ? new int[total] : new int[0];

        // 8) Збираємо нерівні шматки в один масив на root за допомогою GATHERV
        MPI.COMM_WORLD.gatherv(
                local,           // (sendbuf) локальні дані кожного процесу
                local.length,    // (sendcount) скільки відправляє КОЖЕН процес
                MPI.INT,         // (sendtype)
                gathered,        // (recvbuf) лише на root має достатній розмір
                recvCounts,      // (recvcounts) скільки елементів від КОЖНОГО процесу
                displs,          // (displs) зсуви для запису в 'gathered'
                MPI.INT,         // (recvtype)
                root             // (root)
        );

        // 9) Друкуємо результат на root: бачимо всі шматки у правильному порядку
        if (rank == root) {
            System.out.println("ROOT gathered (" + total + " elems): " + Arrays.toString(gathered));
            // Для зручності покажемо також «мітки» ділянок, звідки який ранг
            for (int r = 0; r < np; r++) {
                int from = displs[r];
                int to   = displs[r] + recvCounts[r]; // не включно
                System.out.println("  segment from rank " + r +
                        " -> gathered[" + from + ":" + to + ") = " +
                        Arrays.toString(Arrays.copyOfRange(gathered, from, to)));
            }
        }

        // 10) Завершуємо MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_MyExample_Gatherv_Shulakova
 */
/*
Вивід:
rank=2 | local=[200, 201, 202, 203]
rank=0 | local=[0, 1]
rank=3 | local=[300, 301, 302, 303, 304]
rank=1 | local=[100, 101, 102]
ROOT gathered (14 elems): [0, 1, 100, 101, 102, 200, 201, 202, 203, 300, 301, 302, 303, 304]
  segment from rank 0 -> gathered[0:2) = [0, 1]
  segment from rank 1 -> gathered[2:5) = [100, 101, 102]
  segment from rank 2 -> gathered[5:9) = [200, 201, 202, 203]
  segment from rank 3 -> gathered[9:14) = [300, 301, 302, 303, 304]

 */