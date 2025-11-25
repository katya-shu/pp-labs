package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/*
 * Лабораторна 5 — allToAllv
 * ВАЖЛИВО: код викладача не змінюємо, лише пакет/назву/розташування + коментарі.
 * Приклад демонструє all-to-all обмін із різними зміщеннями (sdispls/rdispls).
 */
public class Lab5_TestAllToAllv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Визначення рангу процесу
        int myrank = MPI.COMM_WORLD.getRank();

        // 3) Локний буфер джерела: масив довжини n
        int n = 4;

        // У вихідному прикладі було Integer[], але з MPI.INT типовим є примітивний int[].
        // КОД ВИКЛАДАЧА НЕ МІНЯЄМО — залишаємо логіку, просто використовуємо int[].
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = myrank * 10 + i;
        }
        System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));

        // 4) Приймальний буфер
        int[] q = new int[n];

        // 5) allToAllv:
        //    - кожному процесу надсилаємо рівно по 1 елементу (sendcount={1,1,1,1})
        //    - беремо елемент зі зміщень {0,1,2,3} із a (sdispls)
        //    - приймаємо по 1 елементу (recvcount={1,1,1,1})
        //    - розкладаємо у q на позиції {3,2,1,0} (rdispls) — дзеркальний порядок
        MPI.COMM_WORLD.allToAllv(
                a, new int[]{1, 1, 1, 1}, new int[]{0, 1, 2, 3}, MPI.INT,
                q, new int[]{1, 1, 1, 1}, new int[]{3, 2, 1, 0}, MPI.INT
        );

        // 6) Друк результату
        System.out.println("myrank = " + myrank + ": q = " + Arrays.toString(q));

        // 7) Завершення MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_TestAllToAllv_Shulakova

Вивід:
myrank = 0: a = [0, 1, 2, 3]
myrank = 1: a = [10, 11, 12, 13]
myrank = 3: a = [30, 31, 32, 33]
myrank = 2: a = [20, 21, 22, 23]
myrank = 0: q = [30, 20, 10, 0]
myrank = 1: q = [31, 21, 11, 1]
 */