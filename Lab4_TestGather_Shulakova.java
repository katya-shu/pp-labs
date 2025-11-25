package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;

import java.util.Arrays;

public class Lab4_TestGather_Shulakova {
    public static void main(String[] args) throws Exception {
        // Ініціалізація MPI
        MPI.Init(args);

        // Поточний ранг процесу в COMM_WORLD (0..np-1)
        int myrank = MPI.COMM_WORLD.getRank();

        // Кількість процесів у глобальному комунікаторі
        int np = MPI.COMM_WORLD.getSize();

        // Локальний розмір фрагмента, який кожен процес відправить на root
        int n = 5;

        // Локальний буфер відправлення: кожен процес формує свій масив
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            // Для наочності елементи кодуються як rank*10 + i
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + " : a = " + Arrays.toString(a));

        // Буфер приймання на root-процесі:
        // розмір = (кількість процесів) * (елементів з кожного)
        int[] q = new int[n * np];

        // Колективна операція збирання:
        // - кожен процес відправляє 'n' елементів з масиву 'a'
        // - процес root = np-1 збирає все у 'q' у порядку зростання рангів
        // ВАЖЛИВО: на нерoot-процесах параметри recv (q, n, MPI.INT) ігноруються,
        // але виклик функції МАЄ відбутися на КОЖНОМУ процесі.
        MPI.COMM_WORLD.gather(a, n, MPI.INT, q, n, MPI.INT, np - 1);

        // Виведення лише на root, аби не засмічувати лог
        if (myrank == np - 1) {
            System.out.println("myrank = " + myrank + " : q = " + Arrays.toString(q));
        }

        // Коректне завершення MPI-середовища
        MPI.Finalize();
    }
}

      /*
      mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_TestGather_Shulakova
       */

        /*
        Вивід:
myrank = 2 : a = [20, 21, 22, 23, 24]
myrank = 0 : a = [0, 1, 2, 3, 4]
myrank = 1 : a = [10, 11, 12, 13, 14]
myrank = 3 : a = [30, 31, 32, 33, 34]
myrank = 3 : q = [0, 1, 2, 3, 4, 10, 11, 12, 13, 14, 20, 21, 22, 23, 24, 30, 31, 32, 33, 34]

         */