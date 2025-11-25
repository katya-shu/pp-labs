package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

import java.util.ArrayList;
import java.util.Arrays;

public class Lab3_TestCreateIntracomm_Shulakova {
    public static void main(String[] args) throws MPIException {
        // Ініціалізація середовища MPI.
        // Після цього виклику доступні комунікатори, групи, ранги тощо.
        MPI.Init(args);

        // Поточний ранг процесу всередині глобального комунікатора MPI.COMM_WORLD.
        int myrank = MPI.COMM_WORLD.getRank();

        // ---- ПІДГОТОВКА СПИСКІВ РАНГІВ ДЛЯ ДВОХ ПІДГРУП ----
        // s  = {0,1,2}  -> перша підмножина процесів
        // s1 = {3,4}    -> друга підмножина процесів
        // ВАЖЛИВО: тут навмисно використовуються «сирі» ArrayList, як у прикладі викладача.
        ArrayList s = new ArrayList();
        s.add(0);
        s.add(1);
        s.add(2);

        ArrayList s1 = new ArrayList();
        s1.add(3);

        // ---- СТВОРЕННЯ ДВОХ ГРУП З COMM_WORLD ----
        // MPI.COMM_WORLD.getGroup() повертає групу, пов’язану з COMM_WORLD.
        // .incl(int[]) формує підгрупу, до якої входять тільки ранги з переданого масиву.

        mpi.Group g  = MPI.COMM_WORLD.getGroup().incl(new int[]{0, 1, 2});
        mpi.Group g2 = MPI.COMM_WORLD.getGroup().incl(new int[]{3});

        // ---- ПОБУДОВА ДВОХ НОВИХ ВНУТРІШНІХ КОМУНІКАТОРІВ ----
        // create(Group) створює новий Intracomm, який «бачить» лише процеси з відповідної групи.
        // COMM_NEW   діє лише для {0,1,2}
        // COMM_NEW_1 діє лише для {3,4}
        Intracomm COMM_NEW   = MPI.COMM_WORLD.create(g);
        Intracomm COMM_NEW_1 = MPI.COMM_WORLD.create(g2);

        // ---- РОБОЧІ ДАНІ: МАСИВ a ДОВЖИНИ n ----
        int n = 5;
        int[] a = new int[n];

        // На рангах 0 і 3 заповнюємо масив a різними значеннями і друкуємо їх.
        // Ідея: кожен «лідер» своєї підгрупи (0 у першій, 3 у другій) ініціалізує масив.
        if (myrank == 0 || myrank == 3) {
            for (int i = 0; i < n; i++) {
                // Для наочності елемент = (номер рангу)*10 + i
                a[i] = myrank * 10 + i;
            }
            // Локальний друк вихідних даних на лідерських процесах (0 і 3).
            System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));
        }

        // ---- КОЛЕКТИВНІ РОЗСИЛКИ ВСЕРЕДИНІ НОВИХ КОМУНІКАТОРІВ ----
        // Якщо поточний ранг належить першій підгрупі {0,1,2}, то виконуємо bcast у COMM_NEW із коренем 0.
        // Після виклику всі процеси з {0,1,2} матимуть однаковий масив a, який задав ранг 0.
        if (s.contains(myrank)) {
            COMM_NEW.bcast(a, a.length, MPI.INT, 0);
        }

        // Якщо поточний ранг належить другій підгрупі {3}, то виконуємо bcast у COMM_NEW_1 із коренем 0 підкомунікатора.
        // У цьому підкомунікаторі «локальний» корінь = 0 відповідає глобальному рангу 3.
        if (s1.contains(myrank)) {
            COMM_NEW_1.bcast(a, a.length, MPI.INT, 0);
        }

        // ---- ДРУК РЕЗУЛЬТАТІВ НА НЕ-ЛІДЕРСЬКИХ ПРОЦЕСАХ ----
        // Після bcast усі члени кожної підгрупи мають однакові дані:
        // - для ранги {0,1,2} масив буде, як у ранга 0: [0,1,2,3,4]
        // - для ранги {}   масив буде, як у ранга 3: [30,31,32,33,34]
        if (myrank != 0 && myrank != 3) {
            System.out.println("myrank = " + myrank + ": a = " + Arrays.toString(a));
        }

        // Завершення роботи MPI (після цього виклик будь-яких MPI-функцій заборонено).
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab3_TestCreateIntracomm_Shulakova

Вивід:
myrank = 3: a = [30, 31, 32, 33, 34]
myrank = 0: a = [0, 1, 2, 3, 4]
myrank = 2: a = [0, 1, 2, 3, 4]
myrank = 1: a = [0, 1, 2, 3, 4]

 */
