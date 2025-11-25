package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import java.util.Arrays;

/*
 * Lab 5 — allGather()
 * Комунікатор MPI.COMM_WORLD: кожен процес створює локальний фрагмент масиву a[],
 * після чого колективна операція allGather збирає всі фрагменти у масив q[]
 * і РОЗСИЛАЄ результат КОЖНОМУ процесу (не лише root).
 */
public class Lab5_TestAllGather_Shulakova {
    public static void main(String[] args) throws Exception {
        // 1) Ініціалізація MPI (після цього дозволені всі MPI-виклики)
        MPI.Init(args);

        // 2) Ранг поточного процесу в COMM_WORLD
        int myrank = MPI.COMM_WORLD.getRank();
        // 3) Розмір групи процесів
        int np = MPI.COMM_WORLD.getSize();

        // 4) Кожен процес формує свій локальний фрагмент даних
        int n = 2;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i; // для наочності у кожного процесу свій «десяток»
        }
        System.out.println("myrank = " + myrank + " : a = " + Arrays.toString(a));

        // 5) Місце під зібрані дані з усіх процесів (довжина = n * np)
        int[] q = new int[n * np];

        // 6) Колективна операція: зібрати по n елементів з кожного процесу у q[] на всіх процесах
        MPI.COMM_WORLD.allGather(a, n, MPI.INT, q, n, MPI.INT);

        // 7) Після allGather кожен процес має однаковий q[]
        System.out.println("myrank = " + myrank + " : q = " + Arrays.toString(q));

        // 8) Завершення паралельної частини
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_TestAllGather_Shulakova

Вивід:
myrank = 2 : a = [20, 21]
myrank = 3 : a = [30, 31]
myrank = 1 : a = [10, 11]
myrank = 0 : a = [0, 1]
myrank = 0 : q = [0, 1, 10, 11, 20, 21, 30, 31]
myrank = 1 : q = [0, 1, 10, 11, 20, 21, 30, 31]
myrank = 2 : q = [0, 1, 10, 11, 20, 21, 30, 31]
myrank = 3 : q = [0, 1, 10, 11, 20, 21, 30, 31]
 */