package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab6_TestAllReduce_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI
        MPI.Init(args);

        // визначення номера процесора та числа процесорів
        int myrank = MPI.COMM_WORLD.getRank();
        int np = MPI.COMM_WORLD.getSize();

        // локний масив; елементи залежать від рангу для наочності
        int n = 5;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // буфер для результату колективної редукції (одержить кожен процес)
        int[] q = new int[n];

        // allReduce: покомпонентний добуток (MPI.PROD) усіх масивів a з кожного процесу.
        // Результат однаковий на КОЖНОМУ процесі.
        MPI.COMM_WORLD.allReduce(a, q, n, MPI.INT, MPI.PROD);

        // вивід результату у порядку рангів (для акуратного логa)
        for (int j = 0; j < np; j++) {
            if (myrank == j) {
                System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));
            }
            MPI.COMM_WORLD.barrier(); // синхронізація друку
        }

        // завершення паралельної частини
        MPI.Finalize();
    }
}

/*

mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab6_TestAllReduce_Shulakova

Вивід:
myrank = 1: a = [10, 11, 12, 13, 14]
myrank = 3: a = [30, 31, 32, 33, 34]
myrank = 0: a = [0, 1, 2, 3, 4]
myrank = 2: a = [20, 21, 22, 23, 24]
myrank = 0: q = [0, 7161, 16896, 29601, 45696]
myrank = 1: q = [0, 7161, 16896, 29601, 45696]
myrank = 2: q = [0, 7161, 16896, 29601, 45696]
myrank = 3: q = [0, 7161, 16896, 29601, 45696]
 */