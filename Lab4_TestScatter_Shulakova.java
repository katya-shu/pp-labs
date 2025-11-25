package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab4_TestScatter_Shulakova {
    public static void main(String[] args) throws MPIException {
        // Ініціалізація MPI
        MPI.Init(args);

        // Отримуємо ранг (унікальний номер) поточного процесу в COMM_WORLD
        int myrank = MPI.COMM_WORLD.getRank();

        // Дізнаємось загальну кількість процесів у COMM_WORLD
        int np = MPI.COMM_WORLD.getSize();

        // Розмір вихідного масиву (у прикладі очікується np=2, бо далі беремо n/2 елементів на процес)
        int n = 6;

        // Буфер-відправник: лише ранг 0 його заповнює; інші ранги ігнорують вміст 'a'
        int[] a = new int[n];

        if (myrank == 0) {
            // На процесі-джерелі (root) формуємо дані 0..n-1
            for (int i = 0; i < n; i++) {
                a[i] = i;
            }
            // Друкуємо весь масив, який буде розіслано шматками
            System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));
        }

        // Буфер-приймач: кожний процес отримає рівно n/2 елементів
        // УВАГА: цей код коректний для np = 2 (бо 2*(n/2) == n).
        int[] q = new int[n / 2];

        // Колективна операція SCATTER:
        // root=0 розсилає q.length елементів кожному процесу (у порядку зростання рангів).
        // На кожному процесі 'q' заповнюється "своєю" порцією.
        MPI.COMM_WORLD.scatter(a, n / 2, MPI.INT, q, n / 2, MPI.INT, 0);

        // Друк порції, отриманої кожним процесом
        System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // Коректне завершення середовища MPI
        MPI.Finalize();
    }

    /*

mpirun -np 2 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_TestScatter_Shulakova

    Вивід:
    myrank = 0: a = [0, 1, 2, 3, 4, 5]
myrank = 0: q = [0, 1, 2]
myrank = 1: q = [3, 4, 5]

     */
}
