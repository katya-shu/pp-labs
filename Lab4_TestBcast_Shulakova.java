package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;
import java.util.Random;

/**
 * Процесор з номером 0 пересилає масив чисел іншим процесорам,
 * використовуючи колективну операцію широкомовлення (bcast).
 *
 * ВАЖЛИВО:
 * - bcast() викликається КОЖНИМ процесом у комунікаторі.
 * - Параметри (count, type, source) мають бути узгоджені на всіх процесах.
 * - Після повернення з bcast буфер на кожному процесі містить ідентичні дані.
 */
public class Lab4_TestBcast_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI середовища (паралельна секція починається тут)
        //    Після цього виклику доступні всі MPI-функції.
        MPI.Init(args);

        // 2) Отримуємо ранг (номер) поточного процесу у COMM_WORLD.
        //    Діапазон рангів: [0 .. size-1]. Тут 0 — процес-джерело (root).
        int myrank = MPI.COMM_WORLD.getRank();

        // 3) Підготуємо буфер: цілочисельний масив фіксованої довжини n.
        //    За умовою прикладу ініціалізацію робить лише процес 0.
        int n = 5;
        int[] a = new int[n];

        // 4) На процесі 0 заповнюємо масив детермінованими значеннями
        //    (щоб легко перевіряти результат на інших процесах).
        if (myrank == 0) {
            for (int i = 0; i < n; i++) {
                // прикладові дані: 0,1,2,3,4 (формула з прикладу викладача)
                a[i] = myrank * 10 + i;
            }
            // Друк вихідного вмісту буфера на процесі-джерелі
            System.out.println("myrank = " + myrank + " : a = " + Arrays.toString(a));
        }

        // 5) Колективна операція широкомовлення (broadcast):
        //    MPI.COMM_WORLD.bcast(buf, count, type, root)
        //    - buf    : масив-буфер, який буде заповнений однаковими даними на всіх процесах
        //    - count  : кількість елементів, що передаються (має збігатися на всіх процесах)
        //    - type   : тип елементів (тут MPI.INT)
        //    - root   : ранг процесу-джерела (тут 0), з якого дані розсилаються всім
        //
        //    ПОВЕДІНКА:
        //    * Процес root (0) віддає свій буфер; інші процеси отримують у свої буфери копію.
        //    * Повернення з bcast гарантує, що локальний буфер кожного процесу вже заповнений.
        MPI.COMM_WORLD.bcast(a, a.length, MPI.INT, 0);

        // 6) Для контролю виводимо отримані дані на всіх процесах, крім кореня (за прикладом).
        if (myrank != 0) {
            System.out.println("myrank = " + myrank + " : a = " + Arrays.toString(a));
        }

        // 7) Завершення паралельної частини програми.
        MPI.Finalize();
    }
}
/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab4_TestBcast_Shulakova
 */
/*
Вивід:
myrank = 0 : a = [0, 1, 2, 3, 4]
myrank = 3 : a = [0, 1, 2, 3, 4]
myrank = 2 : a = [0, 1, 2, 3, 4]
myrank = 1 : a = [0, 1, 2, 3, 4]
 */