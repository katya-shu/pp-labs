package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/*
  ПОКРАЩЕННЯ ПОРІВНЯНО З БАЗОВИМИ ПРИКЛАДАМИ:
  1) Нерівномірні локальні розміри: процес i формує масив довжини (i+1).
     Це демонструє реальний кейс з різними обсягами даних на рангах.
  2) allGatherv: збір різних за довжиною сегментів з усіх процесів
     і розсилка повного результату КОЖНОМУ процесу (на відміну від gatherv).
  3) Динамічні recvCounts і displs: автоматичний розрахунок на основі np,
     без «хардкоду» для конкретної кількості процесів.
  4) Детермінований вміст: значення rank*100 + idx дозволяють легко відстежити,
     хто що надіслав, і перевірити коректність злиття.
  5) Діагностика сегментів: на ранзі 0 виводяться межі кожного сегмента у зібраному масиві,
     щоб швидко показати відповідність recvCounts/displs та підсвітити типові помилки.
*/

public class Lab5_MyExample_AllGatherv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Ранг і кількість процесів
        int rank = MPI.COMM_WORLD.getRank();
        int np   = MPI.COMM_WORLD.getSize();

        // 3) Нерівномірні локальні розміри: процес i має (i+1) елементів
        int localLen = rank + 1;

        // 4) Локальні дані: наповнюємо шаблоном rank*100 + i
        int[] local = new int[localLen];
        for (int i = 0; i < localLen; i++) {
            local[i] = rank * 100 + i;
        }

        // 5) Розрахунок recvCounts (скільки беремо від кожного рангу) і displs (зміщення у зібраному масиві)
        int[] recvCounts = new int[np];
        for (int i = 0; i < np; i++) {
            recvCounts[i] = i + 1; // процес i має (i+1) елементів
        }
        int[] displs = new int[np];
        displs[0] = 0;
        for (int i = 1; i < np; i++) {
            displs[i] = displs[i - 1] + recvCounts[i - 1];
        }
        int total = displs[np - 1] + recvCounts[np - 1];

        // 6) Буфер для зібраних даних (отримує КОЖЕН процес)
        int[] gathered = new int[total];

        // 7) Нерівномірний колективний збір з розсиланням результату всім
        MPI.COMM_WORLD.allGatherv(
                local, localLen, MPI.INT,
                gathered, recvCounts, displs, MPI.INT
        );

        // 8) Вивід локальних і глобальних даних
        System.out.println("rank=" + rank + " | local=" + Arrays.toString(local));
        System.out.println("rank=" + rank + " | gathered(total=" + total + ") = " + Arrays.toString(gathered));

        // 9) Для зручності перевірки показуємо сегменти на ранзі 0
        if (rank == 0) {
            for (int r = 0; r < np; r++) {
                int start = displs[r];
                int end   = displs[r] + recvCounts[r];
                System.out.println("  segment from rank " + r + " -> gathered[" + start + ":" + end + ") = " +
                        Arrays.toString(Arrays.copyOfRange(gathered, start, end)));
            }
        }

        // 10) Завершення MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_MyExample_AllGatherv_Shulakova

Вивід:
rank=2 | local=[200, 201, 202]
rank=1 | local=[100, 101]
rank=0 | local=[0]
rank=3 | local=[300, 301, 302, 303]
rank=2 | gathered(total=10) = [0, 100, 101, 200, 201, 202, 300, 301, 302, 303]
rank=1 | gathered(total=10) = [0, 100, 101, 200, 201, 202, 300, 301, 302, 303]
rank=0 | gathered(total=10) = [0, 100, 101, 200, 201, 202, 300, 301, 302, 303]
rank=3 | gathered(total=10) = [0, 100, 101, 200, 201, 202, 300, 301, 302, 303]
  segment from rank 0 -> gathered[0:1) = [0]
  segment from rank 1 -> gathered[1:3) = [100, 101]
  segment from rank 2 -> gathered[3:6) = [200, 201, 202]
  segment from rank 3 -> gathered[6:10) = [300, 301, 302, 303]

 */