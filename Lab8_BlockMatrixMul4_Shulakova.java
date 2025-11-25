package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Intracomm;

/**
 * Лабораторна 8, розділ 4.1.
 * Блокове множення двох квадратних матриць на чотирьох процесах.
 *
 * Схема блоків (2x2):
 *   A = |A00 A01|,  B = |B00 B01|
 *       |A10 A11|      |B10 B11|
 *
 *   C = A * B, блоки:
 *   C00 = A00*B00 + A01*B10
 *   C01 = A00*B01 + A01*B11
 *   C10 = A10*B00 + A11*B10
 *   C11 = A10*B01 + A11*B11
 *
 * Розподіл між процесами:
 *   rank 0: C00  -> (A00, A01, B00, B10)
 *   rank 1: C01  -> (A00, A01, B01, B11)
 *   rank 2: C10  -> (A10, A11, B00, B10)
 *   rank 3: C11  -> (A10, A11, B01, B11)
 */
public class Lab8_BlockMatrixMul4_Shulakova {

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;

        int rank = comm.getRank();
        int size = comm.getSize();

        if (size != 4) {
            if (rank == 0) {
                System.out.println("Ця програма розрахована на 4 процеси. size = " + size);
            }
            MPI.Finalize();
            return;
        }

        // Розмір повної матриці: n x n, n кратне 2 (для 2x2 блоків)
        int n = 4; // за потреби можна збільшити
        int blockSize = n / 2;

        double[][] A = null;
        double[][] B = null;

        if (rank == 0) {
            // 1. Генерація вхідних матриць на корені
            A = generateRandomMatrix(n, n);
            B = generateRandomMatrix(n, n);

            System.out.println("Матриця A:");
            printMatrix(A);
            System.out.println("Матриця B:");
            printMatrix(B);

            // 2. Послідовне множення для перевірки
            double[][] Cseq = multiplyFull(A, B);
            System.out.println("C = A * B (послідовно):");
            printMatrix(Cseq);

            // 3. Розбиття A і B на блоки 2x2
            double[][] A00 = extractBlock(A, 0, 0, blockSize);
            double[][] A01 = extractBlock(A, 0, blockSize, blockSize);
            double[][] A10 = extractBlock(A, blockSize, 0, blockSize);
            double[][] A11 = extractBlock(A, blockSize, blockSize, blockSize);

            double[][] B00 = extractBlock(B, 0, 0, blockSize);
            double[][] B01 = extractBlock(B, 0, blockSize, blockSize);
            double[][] B10 = extractBlock(B, blockSize, 0, blockSize);
            double[][] B11 = extractBlock(B, blockSize, blockSize, blockSize);

            // 4. Відправляємо потрібні блоки іншим процесам
            // rank 1 -> C01
            sendBlock(comm, 1, A00);
            sendBlock(comm, 1, A01);
            sendBlock(comm, 1, B01);
            sendBlock(comm, 1, B11);

            // rank 2 -> C10
            sendBlock(comm, 2, A10);
            sendBlock(comm, 2, A11);
            sendBlock(comm, 2, B00);
            sendBlock(comm, 2, B10);

            // rank 3 -> C11
            sendBlock(comm, 3, A10);
            sendBlock(comm, 3, A11);
            sendBlock(comm, 3, B01);
            sendBlock(comm, 3, B11);

            // 5. Локальний розрахунок блоку C00 на rank 0
            double[][] C00_part1 = multiplyFull(A00, B00);
            double[][] C00_part2 = multiplyFull(A01, B10);
            double[][] C00 = addMatrices(C00_part1, C00_part2);

            // 6. Збір усіх блоків у повну матрицю C
            double[][] C = new double[n][n];
            insertBlock(C, C00, 0, 0);                 // C00 від rank 0
            recvAndInsertBlock(comm, C, 1, 0, blockSize);      // C01 від rank 1
            recvAndInsertBlock(comm, C, 2, blockSize, 0);      // C10 від rank 2
            recvAndInsertBlock(comm, C, 3, blockSize, blockSize); // C11 від rank 3

            System.out.println("C = A * B (паралельно, 4 процеси):");
            printMatrix(C);
        } else {
            // Нерутові процеси отримують свої блоки A і B, обчислюють Cij і відправляють назад

            // Для кожного рангу ми читаємо 4 блоки в тому порядку, у якому корінь їх відправляв
            double[][] A_left  = recvBlock(comm, 0);
            double[][] A_right = recvBlock(comm, 0);
            double[][] B_top   = recvBlock(comm, 0);
            double[][] B_bottom= recvBlock(comm, 0);

            double[][] part1 = multiplyFull(A_left,  B_top);
            double[][] part2 = multiplyFull(A_right, B_bottom);
            double[][] Cblock = addMatrices(part1, part2);

            sendBlock(comm, 0, Cblock);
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

    // Надіслати один блок (спочатку розміри, потім самі елементи)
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

    // Отримати блок від src і вставити його в матрицю C на позицію (row0, col0)
    private static void recvAndInsertBlock(Intracomm comm, double[][] C,
                                           int src, int row0, int col0) throws MPIException {
        double[][] block = recvBlock(comm, src);
        insertBlock(C, block, row0, col0);
    }
}

/*
Запуск:
mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab8_BlockMatrixMul4_Shulakova

    Вивід:
Матриця A:
   4,0    0,0    5,0    3,0
   4,0    5,0   -1,0   -2,0
   5,0    2,0   -1,0    5,0
  -2,0    1,0    2,0    4,0

Матриця B:
  -3,0    2,0    5,0    3,0
  -4,0    0,0   -1,0    4,0
  -3,0   -3,0    4,0   -1,0
   1,0   -5,0    0,0   -3,0

C = A * B (послідовно):
 -24,0  -22,0   40,0   -2,0
 -31,0   21,0   11,0   39,0
 -15,0  -12,0   19,0    9,0
   0,0  -30,0   -3,0  -16,0

C = A * B (паралельно, 4 процеси):
 -24,0  -22,0   40,0   -2,0
 -31,0   21,0   11,0   39,0
 -15,0  -12,0   19,0    9,0
   0,0  -30,0   -3,0  -16,0
 */