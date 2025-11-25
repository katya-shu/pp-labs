package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

public class Lab4_TestScatterv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // ініціалізація MPI-середовища (перед будь-якими MPI викликами)
        MPI.Init(args);

        // ранг поточного процесу у глобальному комунікаторі COMM_WORLD
        int myrank = MPI.COMM_WORLD.getRank();

        // загальна кількість процесів у COMM_WORLD
        int np = MPI.COMM_WORLD.getSize();

        // базовий розмір порції для кожного процесу (тут очікуємо np = 4)
        int n = 4;

        // вихідний буфер на root=0, містить n*np елементів
        int[] a = new int[n * np];

        if (myrank == 0) {
            // лише процес 0 ініціалізує масив 'a' послідовними значеннями
            for (int i = 0; i < a.length; i++) {
                a[i] = myrank * 10 + i; // тобто 0,1,2,...,15
            }
            System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));
        }

        // локальний приймальний буфер кожного процесу на n елементів
        int[] q = new int[n];

        // SCATTERV: root=0 розсилає змінні за розміром шматки з буфера 'a'
        // sendcounts: для кожного процесу скільки елементів віддати (усім по n)
        // displs: з яких індексів у 'a' брати дані для кожного процесу (зміщення)
        // ВАЖЛИВО: порядок індексів відповідає рангу процесу (0,1,2,3)
        MPI.COMM_WORLD.scatterv(
                a,                    // вихідний буфер на root
                new int[]{n, n, n, n},    // скільки елементів кожному процесу
                new int[]{0, 8, 4, 12},   // зміщення у 'a' для кожного процесу
                MPI.INT,               // тип даних, що розсилаються
                q,                     // локальний приймальний буфер
                n,                     // скільки елементів очікує кожний процес отримати
                MPI.INT,               // тип прийнятих даних
                0                      // root (джерело розсилання)
        );

        // кожний процес друкує свою отриману порцію
        System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // завершення MPI-середовища
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_TestScatterv_Shulakova
 */
/*
Вивід:
myrank = 0: a = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15]
myrank = 0: q = [0, 1, 2, 3]
myrank = 1: q = [8, 9, 10, 11]
myrank = 2: q = [4, 5, 6, 7]
myrank = 3: q = [12, 13, 14, 15]

 */