package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.nio.IntBuffer;
import java.util.Random;

/**
 *  Виклики iSend/iRecv повертаються ОДРАЗУ після ініціалізації операції. Без очікування (wait/test) завершення
 *  обмін НЕ гарантується на момент наступних дій. Тут свідомо НЕ додаємо очікування, аби лишатися 1:1 з прикладом.
 *
 * Пояснення основних понять:
 *  - MPI.Init(args) / MPI.Finalize() — «рамки» паралельної частини; виклики MPI поза ними заборонені.
 *  - MPI.COMM_WORLD — комунікатор, що включає всі процеси поточного запуску.
 *  - getRank() — ранг (ідентифікатор) процесу в COMM_WORLD: 0..(np-1).
 *  - getSize() — загальна кількість процесів (np).
 *  - IntBuffer через MPI.newIntBuffer(n) — «прямий» буфер, який зручно передавати в нативний рівень (менше копій).
 *  - tag (тут 3000) — довільний ідентифікатор повідомлення; має СПІВПАДАТИ у відправника та одержувача.
 *
 * Про друк:
 *  - System.out НЕ синхронізується між процесами; порядок рядків може бути довільним.
 */
public class Lab2_TestISendAndIRecv_Shulakova {
    public static void main(String[] args) throws MPIException {

        // 1) ІНІЦІАЛІЗАЦІЯ MPI.
        //    Після цього доступні всі MPI-виклики та видимий комунікатор MPI.COMM_WORLD.
        MPI.Init(args);

        // 2) РАНГ ПОТОЧНОГО ПРОЦЕСУ в COMM_WORLD (0 — «майстер», решта — «робітники» умовно).
        int myrank = MPI.COMM_WORLD.getRank();

        // 3) КІЛЬКІСТЬ ПРОЦЕСІВ у COMM_WORLD (np >= 1).
        int np = MPI.COMM_WORLD.getSize();

        // 4) РОЗМІР БУФЕРА: скільки цілих зберігаємо та передаємо.
        int n = 5;

        // 5) СТВОРЕННЯ ПРЯМОГО IntBuffer РОЗМІРУ n.
        //    «Прямий» (direct) буфер розміщується у пам’яті, придатній для нативних викликів, що зменшує накладні витрати.
        //    ВАЖЛИВО: у цьому API використовується count = b.capacity(), позиція буфера не береться до уваги.
        IntBuffer b = MPI.newIntBuffer(n);

        if (myrank == 0) {
            // === ГІЛКА ВІДПРАВНИКА (РАНГ 0) ===

            // 6) ЗАПОВНЕННЯ БУФЕРА ВИПАДКОВИМИ ЦІЛИМИ 0..9.
            //    new Random().nextInt(10) — генерація числа у межах [0; 9].
            //    Зауваження: Random без фіксованого зерна (seed) — значення щоразу інші.
            for (int i = 0; i < n; i++) {
                b.put(new Random().nextInt(10));
            }

            // 7) НЕБЛОКУВАЛЬНА РОЗСИЛКА ОДНОГО І ТОГО Ж БУФЕРА ВСІМ ІНШИМ РАНГАМ (1..np-1).
            //    Форма: iSend(buffer, count, datatype, destRank, tag).
            //    Тут count = b.capacity(), datatype = MPI.INT, tag = 3000 (довільний, але має збігатися з recv/iRecv).
            //    Повернення з iSend НЕ означає, що дані вже передано одержувачу — лише те, що передавання ініційовано.
            //    У реальних задачах буфер НЕ МОЖНА змінювати, доки відправлення не завершилось (потрібен wait/test).
            for (int i = 1; i < np; i++) {
                MPI.COMM_WORLD.iSend(b, b.capacity(), MPI.INT, i, 3000);
            }

            // 8) СТАНДАРТНИЙ ІНФОРМАЦІЙНИЙ ВИВІД (ЛИШЕ ФАКТ).
            System.out.println("proc num = " + myrank + " array sent");

        } else {
            // === ГІЛКА ОДЕРЖУВАЧА (РАНГИ 1..np-1) ===

            // 9) НЕБЛОКУВАЛЬНЕ ПРИЙМАННЯ ВІД РАНГУ 0 з тим самим тегом 3000.
            //    Форма: iRecv(buffer, count, datatype, sourceRank, tag).
            //    Аналогічно до iSend — повернення одразу після ініціалізації. Факт отримання даних без wait/test не гарантовано.
            MPI.COMM_WORLD.iRecv(b, b.capacity(), MPI.INT, 0, 3000);

            // 10) ІНФОРМАЦІЙНИЙ ВИВІД ПРО ПРИЙОМ (в оригіналі зміст буфера не друкується).
            System.out.println("proc num = " + myrank + " array received");
        }

        // 11) ЗАВЕРШЕННЯ
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab2_TestISendAndIRecv_Shulakova
 */

/*
Вивід:
proc num = 2 array received
proc num = 0 array sent
proc num = 1 array received
proc num = 3 array received
 */