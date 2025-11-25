package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

/**
 * Лабораторна 8, розділ 4.3.
 * Паралельне множення матриці A (n x m) на вектор x (m) за допомогою MPI.
 *
 * Ідея:
 *  - процес 0 генерує матрицю A та вектор x;
 *  - розбиває матрицю A по рядках між усіма процесами
 *    (кожен процес отримує blockRows = n / size рядків);
 *  - вектор x розсилається всім процесам (broadcast);
 *  - кожен процес рахує свою частину результату y_local = A_local * x;
 *  - процес 0 збирає усі відрізки y_local у повний вектор y.
 *
 * Для перевірки коректності процес 0 додатково рахує послідовний добуток A * x.
 */
public class Lab8_MatrixTimesVector_Shulakova {

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;

        int rank = comm.getRank();
        int size = comm.getSize();

        // Розмір матриці A(n x m) та вектора x(m)
        int n = 8;   // кількість рядків
        int m = 4;   // кількість стовпців (довжина вектора)

        // Для простоти припускаємо, що n кратне числу процесів
        if (n % size != 0) {
            if (rank == 0) {
                System.out.println("n = " + n + " не кратне числу процесів size = " + size);
            }
            MPI.Finalize();
            return;
        }

        int blockRows = n / size; // кількість рядків на процес

        double[][] A = null;
        double[] x = new double[m];

        double[][] localA = new double[blockRows][m];
        double[] localY = new double[blockRows];

        if (rank == 0) {
            // 1. Генеруємо матрицю A та вектор x
            A = generateRandomMatrix(n, m);
            x = generateRandomVector(m);

            System.out.println("Матриця A:");
            printMatrix(A);
            System.out.println("Вектор x:");
            printVector(x);

            // 2. Послідовний результат для перевірки
            double[] ySeq = multiplyMatrixVectorSequential(A, x);
            System.out.println("y = A * x (послідовно):");
            printVector(ySeq);

            // 3. Розподіляємо рядки A між процесами
            //    Процес 0 копіює свою частину локально,
            //    іншим процесам надсилаємо блоки по blockRows рядків.
            copyRows(A, 0, blockRows, localA);
            for (int dest = 1; dest < size; dest++) {
                sendRowBlock(comm, dest, A, dest * blockRows, blockRows);
            }
        } else {
            // На інших процесах локальна матриця буде заповнена після recvRowBlock
        }

        // 4. Вектор x розсилається усім процесам
        comm.bcast(x, x.length, MPI.DOUBLE, 0);

        if (rank != 0) {
            // 5. Приймаємо свою частину рядків матриці
            recvRowBlock(comm, 0, localA);
        }

        // 6. Кожен процес рахує свою частину результату
        multiplyLocal(localA, x, localY);

        // 7. Збір результату на корені
        if (rank == 0) {
            double[] y = new double[n];
            // Копіюємо локальний фрагмент
            System.arraycopy(localY, 0, y, 0, blockRows);

            // Приймаємо фрагменти від інших процесів
            for (int src = 1; src < size; src++) {
                double[] buf = new double[blockRows];
                comm.recv(buf, blockRows, MPI.DOUBLE, src, 0);
                System.arraycopy(buf, 0, y, src * blockRows, blockRows);
            }

            System.out.println("y = A * x (паралельно, " + size + " процесів):");
            printVector(y);
        } else {
            // Нерутові процеси відправляють свої частини вектора localY
            comm.send(localY, blockRows, MPI.DOUBLE, 0, 0);
        }

        MPI.Finalize();
    }

    /* ===================== Обчислення ===================== */

    // Генерація випадкової матриці з елементами в діапазоні [-5; 5]
    private static double[][] generateRandomMatrix(int rows, int cols) {
        double[][] m = new double[rows][cols];
        java.util.Random rnd = new java.util.Random();
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                m[i][j] = rnd.nextInt(11) - 5; // від -5 до 5
            }
        }
        return m;
    }

    // Генерація випадкового вектора довжини n
    private static double[] generateRandomVector(int n) {
        double[] v = new double[n];
        java.util.Random rnd = new java.util.Random();
        for (int i = 0; i < n; i++) {
            v[i] = rnd.nextInt(11) - 5;
        }
        return v;
    }

    // Послідовне множення матриці A (n x m) на вектор x(m)
    private static double[] multiplyMatrixVectorSequential(double[][] A, double[] x) {
        int n = A.length;
        int m = x.length;
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            for (int j = 0; j < m; j++) {
                sum += A[i][j] * x[j];
            }
            y[i] = sum;
        }
        return y;
    }

    // Локальне множення блоку рядків матриці localA на вектор x
    private static void multiplyLocal(double[][] localA, double[] x, double[] localY) {
        int rows = localA.length;
        int m = x.length;
        for (int i = 0; i < rows; i++) {
            double sum = 0.0;
            for (int j = 0; j < m; j++) {
                sum += localA[i][j] * x[j];
            }
            localY[i] = sum;
        }
    }

    /* ===================== Робота з блоками рядків ===================== */

    // Скопіювати blockRows рядків з матриці src, починаючи з row0, в матрицю dest
    private static void copyRows(double[][] src, int row0, int blockRows, double[][] dest) {
        int cols = src[0].length;
        for (int i = 0; i < blockRows; i++) {
            System.arraycopy(src[row0 + i], 0, dest[i], 0, cols);
        }
    }

    // Відправити блок blockRows рядків матриці A, починаючи з row0, процесу dest
    private static void sendRowBlock(Intracomm comm, int dest,
                                     double[][] A, int row0, int blockRows) throws MPIException {
        int cols = A[0].length;
        // Спочатку відправляємо метадані: blockRows і cols
        int[] meta = new int[]{blockRows, cols};
        comm.send(meta, 2, MPI.INT, dest, 0);

        // Далі відправляємо самі елементи пострічково
        double[] buf = new double[blockRows * cols];
        int p = 0;
        for (int i = 0; i < blockRows; i++) {
            for (int j = 0; j < cols; j++) {
                buf[p++] = A[row0 + i][j];
            }
        }
        comm.send(buf, buf.length, MPI.DOUBLE, dest, 1);
    }

    // Прийняти блок рядків у вже створену матрицю localA[blockRows][cols]
    private static void recvRowBlock(Intracomm comm, int src,
                                     double[][] localA) throws MPIException {
        int[] meta = new int[2];
        comm.recv(meta, 2, MPI.INT, src, 0);
        int blockRows = meta[0];
        int cols = meta[1];

        double[] buf = new double[blockRows * cols];
        comm.recv(buf, buf.length, MPI.DOUBLE, src, 1);

        int p = 0;
        for (int i = 0; i < blockRows; i++) {
            for (int j = 0; j < cols; j++) {
                localA[i][j] = buf[p++];
            }
        }
    }

    /* ===================== Друк на екран ===================== */

    private static void printMatrix(double[][] M) {
        for (double[] row : M) {
            for (double v : row) {
                System.out.printf("%6.1f ", v);
            }
            System.out.println();
        }
        System.out.println();
    }

    private static void printVector(double[] v) {
        for (double x : v) {
            System.out.printf("%6.1f ", x);
        }
        System.out.println("\n");
    }
}

/*
mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab8_MatrixTimesVector_Shulakova
Матриця A:
   4,0    2,0    1,0   -1,0
   4,0   -2,0   -2,0   -5,0
   1,0   -2,0   -4,0    5,0
  -3,0    0,0   -1,0    5,0
   1,0    5,0   -2,0    0,0
   0,0   -1,0   -5,0    2,0
  -3,0    5,0   -2,0   -3,0
  -5,0   -2,0   -5,0    4,0

Вектор x:
   1,0    2,0    1,0    5,0

y = A * x (послідовно):
   4,0  -27,0   18,0   21,0    9,0    3,0  -10,0    6,0

y = A * x (паралельно, 4 процесів):
   4,0  -27,0   18,0   21,0    9,0    3,0  -10,0    6,0
 */