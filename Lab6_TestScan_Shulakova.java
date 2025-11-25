package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab6_TestScan_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI
        MPI.Init(args);

        // визначення номера процесора
        int myrank = MPI.COMM_WORLD.getRank();

        // визначення числа процесорів у групі (використовується лише для впорядкованого друку)
        int np = MPI.COMM_WORLD.getSize();

        // довжина масивів
        int n = 5;

        // локальний масив; елементи залежать від рангу для наочності
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // буфер для результатів префіксної редукції (scan)
        int[] q = new int[n];

        // колективна операція scan із сумою:
        // на процесі i результат містить суму елементів від рангів 0..i покомпонентно
        MPI.COMM_WORLD.scan(a, q, n, MPI.INT, MPI.SUM);

        // впорядкований друк, щоб рядки не перемішувались
        for (int j = 0; j < np; j++) {
            if (myrank == j) {
                System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));
            }
            // проста бар’єрна синхронізація між кроками друку
            MPI.COMM_WORLD.barrier();
        }

        // завершення паралельної частини
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab6_TestScan_Shulakova
Вивід:
myrank = 1: a = [10, 11, 12, 13, 14]
myrank = 3: a = [30, 31, 32, 33, 34]
myrank = 0: a = [0, 1, 2, 3, 4]
myrank = 0: q = [0, 1, 2, 3, 4]
myrank = 2: a = [20, 21, 22, 23, 24]
myrank = 1: q = [10, 12, 14, 16, 18]
myrank = 2: q = [30, 33, 36, 39, 42]
myrank = 3: q = [60, 64, 68, 72, 76]
 */