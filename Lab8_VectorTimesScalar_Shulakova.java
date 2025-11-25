package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

/**
 * Лабораторна 8, розділ 4.4.
 * Паралельне множення вектора на число (скаляр) за допомогою MPI.
 *
 * Ідея:
 *  - процес 0 генерує вектор v довжини n та скаляр alpha;
 *  - вектор v розбивається на ділянки однакової довжини між усіма процесами;
 *  - скаляр alpha розсилається (broadcast) всім процесам;
 *  - кожен процес множить свій фрагмент вектора: localY = alpha * localV;
 *  - процес 0 збирає усі локальні фрагменти у повний результат y.
 *
 * Для перевірки процес 0 додатково рахує послідовний добуток.
 */
public class Lab8_VectorTimesScalar_Shulakova {

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;

        int rank = comm.getRank();
        int size = comm.getSize();

        // Довжина вектора
        int n = 8;

        if (n % size != 0) {
            if (rank == 0) {
                System.out.println("n = " + n + " не кратне числу процесів size = " + size);
            }
            MPI.Finalize();
            return;
        }

        int blockLen = n / size;

        double[] v = null;     // повний вектор на корені
        double[] localV = new double[blockLen];
        double[] localY = new double[blockLen];

        double alpha = 0.0;

        if (rank == 0) {
            // 1. Генеруємо вектор та скаляр
            v = generateRandomVector(n);
            alpha = generateRandomScalar();

            System.out.println("Вектор v:");
            printVector(v);
            System.out.println("Скаляр alpha: " + alpha);

            // 2. Послідовний результат для перевірки
            double[] ySeq = multiplySequential(v, alpha);
            System.out.println("y = alpha * v (послідовно):");
            printVector(ySeq);

            // 3. Розподіл елементів вектора між процесами
            //    Процес 0 копіює собі перші blockLen елементів,
            //    іншим процесам надсилає їхні сегменти окремими буферами.
            System.arraycopy(v, 0, localV, 0, blockLen);
            for (int dest = 1; dest < size; dest++) {
                double[] buf = new double[blockLen];
                System.arraycopy(v, dest * blockLen, buf, 0, blockLen);
                comm.send(buf, blockLen, MPI.DOUBLE, dest, 0);
            }
        }

        // 4. Розсилаємо скаляр alpha всім процесам
        double[] alphaBuf = new double[1];
        if (rank == 0) {
            alphaBuf[0] = alpha;
        }
        comm.bcast(alphaBuf, 1, MPI.DOUBLE, 0);
        alpha = alphaBuf[0];

        // 5. Нерутові процеси отримують свої сегменти вектора
        if (rank != 0) {
            comm.recv(localV, blockLen, MPI.DOUBLE, 0, 0);
        }

        // 6. Локальне множення: localY = alpha * localV
        for (int i = 0; i < blockLen; i++) {
            localY[i] = alpha * localV[i];
        }

        // 7. Збір результату на корені
        if (rank == 0) {
            double[] y = new double[n];
            // Копіюємо власний сегмент
            System.arraycopy(localY, 0, y, 0, blockLen);

            // Приймаємо сегменти від інших процесів
            for (int src = 1; src < size; src++) {
                double[] buf = new double[blockLen];
                comm.recv(buf, blockLen, MPI.DOUBLE, src, 1);
                System.arraycopy(buf, 0, y, src * blockLen, blockLen);
            }

            System.out.println("y = alpha * v (паралельно, " + size + " процесів):");
            printVector(y);
        } else {
            // Нерутові процеси відправляють свої локальні результати
            comm.send(localY, blockLen, MPI.DOUBLE, 0, 1);
        }

        MPI.Finalize();
    }

    /* ===================== Допоміжні методи ===================== */

    // Генерація випадкового вектора
    private static double[] generateRandomVector(int n) {
        double[] v = new double[n];
        java.util.Random rnd = new java.util.Random();
        for (int i = 0; i < n; i++) {
            v[i] = rnd.nextInt(11) - 5; // від -5 до 5
        }
        return v;
    }

    // Генерація випадкового скаляра
    private static double generateRandomScalar() {
        java.util.Random rnd = new java.util.Random();
        return rnd.nextInt(11) - 5; // від -5 до 5
    }

    // Послідовне множення вектора на скаляр
    private static double[] multiplySequential(double[] v, double alpha) {
        double[] y = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            y[i] = alpha * v[i];
        }
        return y;
    }

    // Друк вектора
    private static void printVector(double[] v) {
        for (double x : v) {
            System.out.printf("%6.1f ", x);
        }
        System.out.println("\n");
    }
}

/*
mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab8_VectorTimesScalar_Shulakova

Вектор v:
  -2,0   -3,0    4,0    1,0    4,0    1,0   -3,0    3,0

Скаляр alpha: -3.0
y = alpha * v (послідовно):
   6,0    9,0  -12,0   -3,0  -12,0   -3,0    9,0   -9,0

y = alpha * v (паралельно, 4 процесів):
   6,0    9,0  -12,0   -3,0  -12,0   -3,0    9,0   -9,0

 */