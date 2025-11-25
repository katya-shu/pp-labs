package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Intracomm;

/**
 * Лабораторна 8, розділ 4.2.
 * Блокове множення двох квадратних матриць на восьми процесах.
 *
 * Схема блоків (2x2):
 *   A = |A00 A01|,  B = |B00 B01|
 *       |A10 A11|      |B10 B11|
 *
 *   C = A * B:
 *   C00 = A00*B00 + A01*B10
 *   C01 = A00*B01 + A01*B11
 *   C10 = A10*B00 + A11*B10
 *   C11 = A10*B01 + A11*B11
 *
 * Кожен процес рахує один блоковий добуток Axy * Byz,
 * процес 0 збирає всі 8 результатів і формує повну матрицю C.
 */
public class Lab8_BlockMatrixMul8_Shulakova {

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;

        int rank = comm.getRank();
        int size = comm.getSize();

        if (size != 8) {
            if (rank == 0) {
                System.out.println("Ця програма розрахована на 8 процесів. size = " + size);
            }
            MPI.Finalize();
            return;
        }

        // Розмір повної матриці: n x n, n кратне 2 (2x2 блоки)
        int n = 4; // можна збільшити
        int blockSize = n / 2;

        double[][] A = null;
        double[][] B = null;

        if (rank == 0) {
            // 1. Генерація A і B на корені
            A = generateRandomMatrix(n, n);
            B = generateRandomMatrix(n, n);

            System.out.println("Матриця A:");
            printMatrix(A);
            System.out.println("Матриця B:");
            printMatrix(B);

            // 2. Послідовний результат для перевірки
            double[][] Cseq = multiplyFull(A, B);
            System.out.println("C = A * B (послідовно):");
            printMatrix(Cseq);

            // 3. Розбиття на блоки 2x2
            double[][] A00 = extractBlock(A, 0, 0, blockSize);
            double[][] A01 = extractBlock(A, 0, blockSize, blockSize);
            double[][] A10 = extractBlock(A, blockSize, 0, blockSize);
            double[][] A11 = extractBlock(A, blockSize, blockSize, blockSize);

            double[][] B00 = extractBlock(B, 0, 0, blockSize);
            double[][] B01 = extractBlock(B, 0, blockSize, blockSize);
            double[][] B10 = extractBlock(B, blockSize, 0, blockSize);
            double[][] B11 = extractBlock(B, blockSize, blockSize, blockSize);

            // 4. Розсилка блоків процесам (rank 0 теж рахує свій добуток)
            // rank 1: A01 * B10
            sendBlock(comm, 1, A01);
            sendBlock(comm, 1, B10);

            // rank 2: A00 * B01
            sendBlock(comm, 2, A00);
            sendBlock(comm, 2, B01);

            // rank 3: A01 * B11
            sendBlock(comm, 3, A01);
            sendBlock(comm, 3, B11);

            // rank 4: A10 * B00
            sendBlock(comm, 4, A10);
            sendBlock(comm, 4, B00);

            // rank 5: A11 * B10
            sendBlock(comm, 5, A11);
            sendBlock(comm, 5, B10);

            // rank 6: A10 * B01
            sendBlock(comm, 6, A10);
            sendBlock(comm, 6, B01);

            // rank 7: A11 * B11
            sendBlock(comm, 7, A11);
            sendBlock(comm, 7, B11);

            // 5. Локальний добуток для rank 0: A00 * B00
            double[][] P0 = multiplyFull(A00, B00);

            // 6. Збір 8 блокових добутків і формування C
            double[][] C00 = addMatrices(P0, recvBlock(comm, 1));  // rank 1: A01*B10
            double[][] C01 = addMatrices(recvBlock(comm, 2),        // rank 2: A00*B01
                    recvBlock(comm, 3));       // rank 3: A01*B11
            double[][] C10 = addMatrices(recvBlock(comm, 4),        // rank 4: A10*B00
                    recvBlock(comm, 5));       // rank 5: A11*B10
            double[][] C11 = addMatrices(recvBlock(comm, 6),        // rank 6: A10*B01
                    recvBlock(comm, 7));       // rank 7: A11*B11

            // 7. Складаємо повну матрицю C з блоків
            double[][] C = new double[n][n];
            insertBlock(C, C00, 0, 0);
            insertBlock(C, C01, 0, blockSize);
            insertBlock(C, C10, blockSize, 0);
            insertBlock(C, C11, blockSize, blockSize);

            System.out.println("C = A * B (паралельно, 8 процесів):");
            printMatrix(C);
        } else {
            // Нерутові процеси: отримали два блоки (Ablock, Bblock) -> рахуємо їх добуток -> відправляємо назад
            double[][] Ablock = recvBlock(comm, 0);
            double[][] Bblock = recvBlock(comm, 0);

            double[][] P = multiplyFull(Ablock, Bblock);

            sendBlock(comm, 0, P);
        }

        MPI.Finalize();
    }

    /* ===================== Робота з матрицями ===================== */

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

    // Звичайне послідовне множення двох матриць A (n x k) і B (k x m)
    private static double[][] multiplyFull(double[][] A, double[][] B) {
        int n = A.length;
        int kDim = B.length;
        int m = B[0].length;

        double[][] C = new double[n][m];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < m; j++) {
                double sum = 0.0;
                for (int k = 0; k < kDim; k++) {
                    sum += A[i][k] * B[k][j];
                }
                C[i][j] = sum;
            }
        }
        return C;
    }

    // Додавання двох матриць однакового розміру
    private static double[][] addMatrices(double[][] X, double[][] Y) {
        int rows = X.length;
        int cols = X[0].length;
        double[][] R = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                R[i][j] = X[i][j] + Y[i][j];
            }
        }
        return R;
    }

    // Витягти квадратний блок розміру blockSize x blockSize з матриці M, починаючи з (row0, col0)
    private static double[][] extractBlock(double[][] M, int row0, int col0, int blockSize) {
        double[][] block = new double[blockSize][blockSize];
        for (int i = 0; i < blockSize; i++) {
            System.arraycopy(M[row0 + i], col0, block[i], 0, blockSize);
        }
        return block;
    }

    // Вставити блок block у матрицю M, починаючи з (row0, col0)
    private static void insertBlock(double[][] M, double[][] block, int row0, int col0) {
        int blockSize = block.length;
        for (int i = 0; i < blockSize; i++) {
            System.arraycopy(block[i], 0, M[row0 + i], col0, blockSize);
        }
    }

    // Друк матриці на екран
    private static void printMatrix(double[][] M) {
        for (double[] row : M) {
            for (double v : row) {
                System.out.printf("%6.1f ", v);
            }
            System.out.println();
        }
        System.out.println();
    }

    /* ===================== Передача блоків через MPI ===================== */

    // Плоске подання матриці у масив double[]
    private static double[] flatten(double[][] M) {
        int rows = M.length;
        int cols = M[0].length;
        double[] buf = new double[rows * cols];
        int p = 0;
        for (double[] row : M) {
            for (double v : row) {
                buf[p++] = v;
            }
        }
        return buf;
    }

    // Відновлення матриці з плоского масиву
    private static double[][] unflatten(double[] buf, int rows, int cols) {
        double[][] M = new double[rows][cols];
        int p = 0;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                M[i][j] = buf[p++];
            }
        }
        return M;
    }

    // Надіслати один блок (спочатку розміри, потім значення)
    private static void sendBlock(Intracomm comm, int dest, double[][] block) throws MPIException {
        int rows = block.length;
        int cols = block[0].length;
        int[] meta = new int[]{rows, cols};
        comm.send(meta, 2, MPI.INT, dest, 0);

        double[] flat = flatten(block);
        comm.send(flat, flat.length, MPI.DOUBLE, dest, 1);
    }

    // Отримати один блок
    private static double[][] recvBlock(Intracomm comm, int src) throws MPIException {
        int[] meta = new int[2];
        comm.recv(meta, 2, MPI.INT, src, 0);
        int rows = meta[0];
        int cols = meta[1];

        double[] flat = new double[rows * cols];
        comm.recv(flat, flat.length, MPI.DOUBLE, src, 1);

        return unflatten(flat, rows, cols);
    }
}

/*
mpirun -np 8 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab8_BlockMatrixMul8_Shulakova

Матриця A:
  -2,0   -1,0    3,0    0,0
  -4,0    3,0    2,0   -2,0
   1,0   -4,0   -3,0   -4,0
  -4,0    3,0   -1,0   -1,0

Матриця B:
  -4,0    4,0    3,0   -4,0
  -2,0    3,0    3,0    2,0
  -4,0   -4,0   -1,0   -4,0
  -3,0    3,0   -4,0    1,0

C = A * B (послідовно):
  -2,0  -23,0  -12,0   -6,0
   8,0  -21,0    3,0   12,0
  28,0   -8,0   10,0   -4,0
  17,0   -6,0    2,0   25,0

C = A * B (паралельно, 8 процесів):
  -2,0  -23,0  -12,0   -6,0
   8,0  -21,0    3,0   12,0
  28,0   -8,0   10,0   -4,0
  17,0   -6,0    2,0   25,0
 */