package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Request;

import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * ЛАБОРАТОРНА 3 — waitFor()
 * Приклад очікування завершення неблокувальних iSend / iRecv.
 * ВАЖЛИВО: у Java-биндингах OpenMPI неблокувальні функції працюють із NIO-буферами (IntBuffer),
 * а не з масивами. Тому тут використовуємо IntBuffer і передаємо його разом із кількістю елементів.
 */
public class Lab3_TestWaitFor_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Ранг і розмір групи
        int rank = MPI.COMM_WORLD.getRank();
        int size = MPI.COMM_WORLD.getSize();

        // 3) Перевірка, що є принаймні 2 процеси
        if (size < 2) {
            if (rank == 0) {
                System.out.println("Цей приклад потребує щонайменше 2 процеси (-np 2).");
            }
            MPI.Finalize();
            return;
        }

        // 4) Розмір повідомлення
        int n = 6;

        if (rank == 0) {
            // 5) Створюємо прямий буфер IntBuffer і заповнюємо даними
            IntBuffer sendBuf = MPI.newIntBuffer(n); // прямий буфер (off-heap), сумісний із iSend/iRecv
            for (int i = 0; i < n; i++) sendBuf.put(1000 + i);

            // 6) Повертаємо позицію буфера на початок перед передачею
            sendBuf.rewind();

            // 7) Неблокувальне відправлення до рангу 1 і очікування завершення
            Request sendReq = MPI.COMM_WORLD.iSend(sendBuf, sendBuf.capacity(), MPI.INT, 1, 99);
            sendReq.waitFor(); // гарантує завершення передачі
            // 8) Для друку перетворимо буфер у масив (перемотати й зчитати)
            int[] printed = new int[n];
            sendBuf.rewind();
            for (int i = 0; i < n; i++) printed[i] = sendBuf.get();
            System.out.println("rank=0: iSend завершено, відправлено " + Arrays.toString(printed));
        } else if (rank == 1) {
            // 9) Готуємо буфер під прийом
            IntBuffer recvBuf = MPI.newIntBuffer(n);

            // 10) Неблокувальне отримання і очікування завершення
            Request recvReq = MPI.COMM_WORLD.iRecv(recvBuf, recvBuf.capacity(), MPI.INT, 0, 99);
            recvReq.waitFor(); // гарантує, що дані вже в буфері

            // 11) Для друку скопіюємо з буфера у масив
            int[] received = new int[n];
            recvBuf.rewind();
            for (int i = 0; i < n; i++) received[i] = recvBuf.get();
            System.out.println("rank=1: iRecv завершено, отримано " + Arrays.toString(received));
        }

        // 12) Завершення MPI
        MPI.Finalize();
    }
}
/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab3_TestWaitFor_Shulakova
 */
/*
Вивід:
rank=0: iSend завершено, відправлено [1000, 1001, 1002, 1003, 1004, 1005]
rank=1: iRecv завершено, отримано [1000, 1001, 1002, 1003, 1004, 1005]
 */
