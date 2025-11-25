package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/*
ПОКРАЩЕННЯ:
1) Динамічна конфігурація recvcounts для будь-якого числа процесів (np): беремо схему [1,2,3,...,np].
2) Автоматична перевірка коректності: рахуємо "очікуваний" результат через allReduce
   і звіряємо свою локальну частину reduceScatter з відповідним сегментом.
3) Акуратний порядок друку: впорядковуємо вивід за рангами та показуємо displs/recvcounts.
4) Використовуємо буфери рівно потрібного розміру (без зайвих нулів у друці).
*/

public class Lab6_MyExample_ReduceScatter_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI
        MPI.Init(args);

        // ранг і розмір
        int rank = MPI.COMM_WORLD.getRank();
        int np   = MPI.COMM_WORLD.getSize();

        // ---------------------- Параметри розбиття ----------------------
        // recvcounts[i] = скільки елементів має отримати процес i
        int[] recvcounts = new int[np];
        for (int i = 0; i < np; i++) recvcounts[i] = i + 1; // [1,2,3,...,np]

        // displs[i] = початковий індекс сегмента процесу i у глобальному масиві
        int[] displs = new int[np];
        displs[0] = 0;
        for (int i = 1; i < np; i++) displs[i] = displs[i - 1] + recvcounts[i - 1];

        // загальна довжина повідомлення, що редукується
        int nTotal = displs[np - 1] + recvcounts[np - 1];

        // ---------------------- Вхідні дані ----------------------
        // Кожен процес формує свій масив a довжини nTotal.
        // Значення залежні від рангу для наочності (легко перевіряти суму).
        int[] a = new int[nTotal];
        for (int i = 0; i < nTotal; i++) {
            a[i] = rank * 10 + i; // інший шаблон теж підійде, головне – однакова довжина у всіх
        }

        // Локальний буфер результату: рівно стільки, скільки належить цьому процесу
        int localCount = recvcounts[rank];
        int[] q = new int[localCount];

        // ---------------------- Обчислення ----------------------
        // Колективна редукція з поділом результату на непересічні частини
        MPI.COMM_WORLD.reduceScatter(a, q, recvcounts, MPI.INT, MPI.SUM);

        // Для перевірки: рахуємо "очікуваний" результат повної суми через allReduce
        int[] expectedFull = new int[nTotal];
        MPI.COMM_WORLD.allReduce(a, expectedFull, nTotal, MPI.INT, MPI.SUM);
        int start = displs[rank];
        int end   = start + localCount; // невключно
        int[] expectedLocal = Arrays.copyOfRange(expectedFull, start, end);

        // ---------------------- Вивід (впорядкований) ----------------------
        // Друкуємо схему розбиття один раз від рангу 0
        if (rank == 0) {
            System.out.println("np = " + np +
                    " | recvcounts = " + Arrays.toString(recvcounts) +
                    " | displs = " + Arrays.toString(displs) +
                    " | nTotal = " + nTotal);
        }
        MPI.COMM_WORLD.barrier();

        // Виводимо по черзі
        for (int r = 0; r < np; r++) {
            if (rank == r) {
                System.out.println("rank=" + rank +
                        " | a.len=" + a.length +
                        " | localCount=" + localCount +
                        " | q=" + Arrays.toString(q) +
                        " | expected=" + Arrays.toString(expectedLocal));
                // Проста валідація
                boolean ok = Arrays.equals(q, expectedLocal);
                System.out.println("rank=" + rank + " | VALID=" + ok);
            }
            MPI.COMM_WORLD.barrier();
        }

        // завершення паралельної частини
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab6_MyExample_ReduceScatter_Shulakova

Вивід:
np = 4 | recvcounts = [1, 2, 3, 4] | displs = [0, 1, 3, 6] | nTotal = 10
rank=0 | a.len=10 | localCount=1 | q=[60] | expected=[60]
rank=0 | VALID=true
rank=1 | a.len=10 | localCount=2 | q=[64, 68] | expected=[64, 68]
rank=1 | VALID=true
rank=2 | a.len=10 | localCount=3 | q=[72, 76, 80] | expected=[72, 76, 80]
rank=2 | VALID=true
rank=3 | a.len=10 | localCount=4 | q=[84, 88, 92, 96] | expected=[84, 88, 92, 96]
rank=3 | VALID=true
 */