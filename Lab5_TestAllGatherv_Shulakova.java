package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/**
 * Lab 5 — allGatherv
 * Демонстрація колективної операції MPI.allGatherv:
 * кожен процес відправляє ОДНАКОВУ кількість елементів (n),
 * але збирання на кожному процесі відбувається у ВЕЛИКИЙ буфер q
 * з використанням індивідуальних зміщень (displs) для кожного рангу.
 *
 * ВАЖЛИВО:
 *  - Масиви recvcount і displs мають довжину = кількості процесів (np).
 *  - У цьому прикладі recvcount={n, n}, displs={5, 0} — тобто дані від rank=0
 *    підуть у q починаючи з індексу 5, а від rank=1 — з індексу 0.
 *  - Приклад розрахований на запуск із 2 процесами.
 */
public class Lab5_TestAllGatherv_Shulakova {
    public static void main(String[] args) throws MPIException, InterruptedException {

        // 1) Ініціалізація MPI (обов'язково перед будь-якими MPI-викликами)
        MPI.Init(args);

        // 2) Отримуємо свій ранг і розмір комунікатора
        int myrank = MPI.COMM_WORLD.getRank();   // номер поточного процесу [0..np-1]
        int np     = MPI.COMM_WORLD.getSize();   // кількість процесів у COMM_WORLD

        // 3) Локальні дані кожного процесу
        int n = 5;                               // локальна кількість елементів для відправлення
        int[] a = new int[n];                    // локальний буфер
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i;              // для наочності: 0..4, 10..14, 20..24, ...
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // 4) Глобальний буфер приймання на КОЖНОМУ процесі
        //    Розмір має бути достатнім для всіх елементів (n * np).
        int[] q = new int[n * np];

        // 5) allGatherv: збираємо дані від усіх і розкладаємо в q згідно зі зміщеннями
        //    УВАГА: цей приклад налаштований на 2 процеси: recvcount={n, n}, displs={5, 0}
        //    Якщо запустити з np != 2 — потрібно відповідно змінити масиви recvcount і displs.
        MPI.COMM_WORLD.allGatherv(
                a, n, MPI.INT,             // джерело (локальний буфер і розмір)
                q,                         // приймальний буфер на КОЖНОМУ процесі
                new int[]{n, n},           // скільки елементів беремо від кожного рангу (довжина == np)
                new int[]{5, 0},           // куди класти сегменти у q (зміщення по елементах)
                MPI.INT                    // тип елементів
        );

        // 6) Вивід результату збирання (кожен процес має однаковий q)
        System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // 7) Завершення MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 2 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_TestAllGatherv_Shulakova

Вивід:
        myrank = 0: a = [0, 1, 2, 3, 4]
        myrank = 1: a = [10, 11, 12, 13, 14]
        myrank = 0: q = [10, 11, 12, 13, 14, 0, 1, 2, 3, 4]
        myrank = 1: q = [10, 11, 12, 13, 14, 0, 1, 2, 3, 4]
*/