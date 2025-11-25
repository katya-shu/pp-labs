package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab6_TestReduceScatter_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI
        MPI.Init(args);

        // визначення номера процесора
        int myrank = MPI.COMM_WORLD.getRank();

        // довжина локального масиву (сума recvcounts має дорівнювати n)
        int n = 10;

        // локальний масив; елементи залежать від рангу для наочності
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // буфер приймання; кожен процес отримає лише свою частину (решта елементів залишаться нулями)
        int[] q = new int[n];

        // reduceScatter: спочатку колективна редукція (SUM) покомпонентно,
        // потім розрізання результату на частини згідно recvcounts і розсилка відповідним процесам
        MPI.COMM_WORLD.reduceScatter(
                a,                       // sendbuf
                q,                       // recvbuf
                new int[]{1, 2, 3, 4},   // recvcounts (для 4 процесів: 1+2+3+4 = 10)
                MPI.INT,                 // тип даних
                MPI.SUM                  // операція редукції
        );

        // вивід результату (на кожному процесі своя заповнена ділянка q)
        System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // завершення паралельної частини
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab6_TestReduceScatter_Shulakova

Вивід:
myrank = 2: a = [20, 21, 22, 23, 24, 25, 26, 27, 28, 29]
myrank = 0: a = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9]
myrank = 3: a = [30, 31, 32, 33, 34, 35, 36, 37, 38, 39]
myrank = 1: a = [10, 11, 12, 13, 14, 15, 16, 17, 18, 19]
myrank = 0: q = [60, 0, 0, 0, 0, 0, 0, 0, 0, 0]
myrank = 3: q = [84, 88, 92, 96, 0, 0, 0, 0, 0, 0]
myrank = 2: q = [72, 76, 80, 0, 0, 0, 0, 0, 0, 0]
myrank = 1: q = [64, 68, 0, 0, 0, 0, 0, 0, 0, 0]
 */