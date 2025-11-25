package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab6_TestReduce_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI (обов’язково перед будь-якими викликами MPI)
        MPI.Init(args);

        // визначення номера (рангу) поточного процесора у COMM_WORLD
        int myrank = MPI.COMM_WORLD.getRank();

        // формуємо локальний масив розміру n
        int n = 5;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            // для наочності елементи залежать від рангу процесу
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // буфер для результату редукції (має сенс лише на root)
        int[] q = new int[n];

        // колективна операція редукції:
        // усі процеси передають свої a[], а на root=0 обчислюється покомпонентна сума (MPI.SUM)
        MPI.COMM_WORLD.reduce(a, q, n, MPI.INT, MPI.SUM, 0);

        // друк результату лише на процесі-«корені» (root=0)
        if (myrank == 0)
            System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // завершення роботи MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab6_TestReduce_Shulakova

myrank = 2: a = [20, 21, 22, 23, 24]
myrank = 0: a = [0, 1, 2, 3, 4]
myrank = 3: a = [30, 31, 32, 33, 34]
myrank = 1: a = [10, 11, 12, 13, 14]
myrank = 0: q = [60, 64, 68, 72, 76]
 */