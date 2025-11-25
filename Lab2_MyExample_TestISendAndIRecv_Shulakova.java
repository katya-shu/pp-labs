package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Request;
import mpi.Status;

import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.Random;

/**
 * Лабораторна 2 — мій покращений приклад iSend/iRecv з КОРЕКТНИМ очікуванням завершення.
 *
 * Ідеї:
 *  1) Неблокувальні виклики завжди завершуються через waitStatus()/waitAll() перед доступом до буфера.
 *  2) Перед кожним iSend/iRecv перемотуємо буфер (rewind), щоб позиція була на початку.
 *  3) Додаємо прозорий друк даних для звірки відправленого/отриманого.
 */
public class Lab2_MyExample_TestISendAndIRecv_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Старт MPI
        MPI.Init(args);

        int rank = MPI.COMM_WORLD.getRank();  // мій ранг
        int np   = MPI.COMM_WORLD.getSize();  // кількість процесів

        final int n = 5;                      // розмір повідомлення
        IntBuffer buf = MPI.newIntBuffer(n);  // прямий буфер (оптимальний для JNI-рівня)

        if (rank == 0) {
            // === ВІДПРАВНИК ===
            Random rnd = new Random();

            // 1) Заповнюємо буфер випадковими числами 0..9
            for (int i = 0; i < n; i++) buf.put(rnd.nextInt(10));

            // 2) Друк знімка даних, які підуть усім іншим
            int[] snapshot = new int[n];
            buf.rewind();
            for (int i = 0; i < n; i++) snapshot[i] = buf.get();
            System.out.println("rank " + rank + " SEND data = " + Arrays.toString(snapshot));

            // 3) Неблокувальні відправлення кожному рангу 1..np-1
            Request[] sendReqs = new Request[Math.max(0, np - 1)];
            int k = 0;
            for (int dest = 1; dest < np; dest++) {
                buf.rewind(); // ОБОВ'ЯЗКОВО перед кожним iSend
                sendReqs[k++] = MPI.COMM_WORLD.iSend(buf, buf.capacity(), MPI.INT, dest, 3000);
            }

            // 4) Чекаємо завершення усіх відправлень
            if (sendReqs.length > 0) Request.waitAll(sendReqs);
            System.out.println("rank " + rank + " SEND completed for all receivers");

        } else {
            // === ОДЕРЖУВАЧ ===
            // 1) Постимо неблокувальний прийом
            Request recvReq = MPI.COMM_WORLD.iRecv(buf, buf.capacity(), MPI.INT, 0, 3000);

            // 2) Чекаємо завершення прийому (узгоджено з твоїм mpi.jar)
            Status st = recvReq.waitStatus();

            // 3) Друк отриманих даних
            int[] got = new int[n];
            buf.rewind();
            for (int i = 0; i < n; i++) got[i] = buf.get();
            System.out.println("rank " + rank + " RECV data = " + Arrays.toString(got));
        }

        // 2) Завершення MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab2_MyExample_TestISendAndIRecv_Shulakova
 */
/* Вивід:
rank 0 SEND data = [6, 4, 7, 1, 6]
rank 0 SEND completed for all receivers
rank 1 RECV data = [6, 4, 7, 1, 6]
rank 2 RECV data = [6, 4, 7, 1, 6]
rank 3 RECV data = [6, 4, 7, 1, 6]

 */