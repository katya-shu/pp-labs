package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/*
 * Приклад до gatherv():
 * - кожен процес надсилає root-процесу (np-1) по n елементів;
 * - root збирає фрагменти у масив q за змiщеннями displs[]
 *   і з кiлькостями recvcount[].
 *
 * Цей конкретний приклад очікує запуск НА 3 ПРОЦЕСИ (np=3),
 * бо масиви recvcount і displs мають довжину 3.
 */

public class Lab4_TestGatherv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Номер поточного процесу (ранг) та кількість процесів
        int myrank = MPI.COMM_WORLD.getRank();
        int np     = MPI.COMM_WORLD.getSize();

        // 3) Локальний буфер кожного процесу
        int n = 2;                 // кожен процес відправляє по 2 елементи
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            // для наочності: елементи кодуються як (ранг + 10)
            a[i] = myrank + 10;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // 4) Буфер приймання на root (np-1). Розмір підібраний під приклад:
        //    recvcount[] = {2,2,2}, displs[] = {3,1,5} ⇒ максимум індексу = 5+2-1 = 6 ⇒ q.length = 7
        int[] q = new int[7];

        // 5) GATHERV:
        //    - кожен процес надсилає 'n' елементів з 'a'
        //    - root = np-1 приймає у 'q' з урахуванням recvcount[] і displs[]
        //    УВАГА: довжини recvcount[] і displs[] == кількості процесів (у нашому прикладі 3).
        MPI.COMM_WORLD.gatherv(
                a, n, MPI.INT,           // sendbuf, sendcount, sendtype
                q,                        // recvbuf (має сенс лише на root)
                new int[]{n, n, n},       // recvcount для кожного рангу [0,1,2]
                new int[]{3, 1, 5},       // displs (зміщення у q для рангів [0,1,2])
                MPI.INT,                  // recvtype
                np - 1                    // root
        );

        // 6) Друк зібраного масиву лише на root
        if (myrank == np - 1) {
            System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));
        }

        // 7) Завершення MPI
        MPI.Finalize();
    }
/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_TestGatherv_Shulakova
 */
    /*
    Вивід:
myrank = 2: a = [12, 12]
myrank = 0: a = [10, 10]
myrank = 1: a = [11, 11]
myrank = 3: a = [13, 13]
myrank = 3: q = [0, 11, 11, 10, 10, 12, 12]
     */
}
