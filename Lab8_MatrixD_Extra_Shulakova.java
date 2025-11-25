package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab7_TransportObjs_Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

import java.io.IOException;
import java.io.Serializable;
import java.util.Random;

/**
 * MatrixD + додаткове завдання до лабораторної 8.
 *
 * Реалізовано:
 *  - щільну матрицю на double[][];
 *  - роботу з блоками (divideToBlocks, matrixFromBlocks);
 *  - локальну блочну формулу:
 *        M = naa*A*A + nab*A*B + nba*B*A + nbb*B*B;
 *  - MPI-версію цієї формули з використанням
 *        Lab7_TransportObjs_Shulakova.scatter / allGather / gather.
 */
public class Lab8_MatrixD_Extra_Shulakova {

    /**
     * Проста щільна матриця на double[][].
     */
    public static class MatrixD implements Serializable {
        private final int rows;
        private final int cols;
        private final double[][] data;

        public MatrixD(int rows, int cols) {
            this.rows = rows;
            this.cols = cols;
            this.data = new double[rows][cols];
        }

        public MatrixD(double[][] src) {
            this.rows = src.length;
            this.cols = src.length == 0 ? 0 : src[0].length;
            this.data = new double[rows][cols];
            for (int i = 0; i < rows; i++) {
                System.arraycopy(src[i], 0, this.data[i], 0, cols);
            }
        }

        public int getRowCount() {
            return rows;
        }

        public int getColCount() {
            return cols;
        }

        public double[][] getData() {
            return data;
        }

        // Випадкова матриця з цілими значеннями в [min; max]
        public static MatrixD random(int rows, int cols, int min, int max) {
            MatrixD m = new MatrixD(rows, cols);
            Random rnd = new Random();
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    m.data[i][j] = rnd.nextInt(max - min + 1) + min;
                }
            }
            return m;
        }

        // Додавання матриць однакового розміру
        public MatrixD add(MatrixD other) {
            if (this.rows != other.rows || this.cols != other.cols) {
                throw new IllegalArgumentException("Розміри матриць не збігаються для додавання");
            }
            MatrixD res = new MatrixD(rows, cols);
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    res.data[i][j] = this.data[i][j] + other.data[i][j];
                }
            }
            return res;
        }

        // Множення матриці на скаляр
        public MatrixD multiplyScalar(double alpha) {
            MatrixD res = new MatrixD(rows, cols);
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    res.data[i][j] = alpha * this.data[i][j];
                }
            }
            return res;
        }

        // Стандартне множення this * other
        public MatrixD multiply(MatrixD other) {
            if (this.cols != other.rows) {
                throw new IllegalArgumentException("Розміри матриць не збігаються для множення");
            }
            MatrixD res = new MatrixD(this.rows, other.cols);
            for (int i = 0; i < this.rows; i++) {
                for (int j = 0; j < other.cols; j++) {
                    double sum = 0.0;
                    for (int k = 0; k < this.cols; k++) {
                        sum += this.data[i][k] * other.data[k][j];
                    }
                    res.data[i][j] = sum;
                }
            }
            return res;
        }

        // Перевірка рівності з допуском
        public boolean equalsApprox(MatrixD other, double eps) {
            if (this.rows != other.rows || this.cols != other.cols) return false;
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    if (Math.abs(this.data[i][j] - other.data[i][j]) > eps) {
                        return false;
                    }
                }
            }
            return true;
        }

        // Друк матриці
        public void print(String title) {
            System.out.println(title);
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    System.out.printf("%6.1f ", data[i][j]);
                }
                System.out.println();
            }
            System.out.println();
        }

        /**
         * 1) Склеювання матриці з блоків blRows x blCols.
         * blocks.length має дорівнювати blRows * blCols.
         */
        public static MatrixD matrixFromBlocks(MatrixD[] blocks, int blRows, int blCols) {
            if (blocks == null || blocks.length != blRows * blCols) {
                return null;
            }
            if (blocks.length == 0) {
                return new MatrixD(0, 0);
            }

            int blockRows = blocks[0].rows;
            int blockCols = blocks[0].cols;

            for (MatrixD b : blocks) {
                if (b.rows != blockRows || b.cols != blockCols) {
                    throw new IllegalArgumentException("Усі блоки мають бути однакового розміру");
                }
            }

            int totalRows = blRows * blockRows;
            int totalCols = blCols * blockCols;

            MatrixD res = new MatrixD(totalRows, totalCols);
            int idx = 0;
            for (int br = 0; br < blRows; br++) {
                for (int bc = 0; bc < blCols; bc++) {
                    MatrixD block = blocks[idx++];
                    for (int i = 0; i < blockRows; i++) {
                        System.arraycopy(block.data[i], 0,
                                res.data[br * blockRows + i],
                                bc * blockCols,
                                blockCols);
                    }
                }
            }
            return res;
        }

        /**
         * 2) Розбиття матриці на блоки blRows x blCols.
         * Якщо розміри не діляться націло – матриця доповнюється нулями.
         */
        public MatrixD[] divideToBlocks(int blRows, int blCols) {
            if (blRows <= 0 || blCols <= 0) {
                throw new IllegalArgumentException("blRows та blCols мають бути > 0");
            }

            int paddedRows = ((rows + blRows - 1) / blRows) * blRows;
            int paddedCols = ((cols + blCols - 1) / blCols) * blCols;

            int blockRows = paddedRows / blRows;
            int blockCols = paddedCols / blCols;

            MatrixD padded = new MatrixD(paddedRows, paddedCols);
            for (int i = 0; i < rows; i++) {
                System.arraycopy(this.data[i], 0, padded.data[i], 0, cols);
            }

            MatrixD[] blocks = new MatrixD[blRows * blCols];
            int idx = 0;
            for (int br = 0; br < blRows; br++) {
                for (int bc = 0; bc < blCols; bc++) {
                    MatrixD block = new MatrixD(blockRows, blockCols);
                    for (int i = 0; i < blockRows; i++) {
                        System.arraycopy(
                                padded.data[br * blockRows + i],
                                bc * blockCols,
                                block.data[i],
                                0,
                                blockCols
                        );
                    }
                    blocks[idx++] = block;
                }
            }
            return blocks;
        }

        /**
         * 3) Локальне блокове множення (один блок A * один блок B).
         * Просто перевірка квадратності числа процесів + звичайне множення.
         */
        public MatrixD MultiplyBlokedMatr(MatrixD Bblock, Intracomm com) throws MPIException {
            int size = com.getSize();
            int k = (int) Math.round(Math.sqrt(size));
            if (k * k != size) {
                return null;
            }
            return this.multiply(Bblock);
        }

        /**
         * 4) Локальна формула для блоку:
         *    M = naa*A*A + nab*A*B + nba*B*A + nbb*B*B
         * для поточного блоку A (this) та блоку Bblock.
         */
        public MatrixD squareComm_AA_AB_BA_BB(MatrixD Bblock,
                                              double naa,
                                              double nab,
                                              double nba,
                                              double nbb,
                                              Intracomm com) throws MPIException {

            int size = com.getSize();
            int k = (int) Math.round(Math.sqrt(size));
            if (k * k != size) {
                return null;
            }

            boolean saa = Math.abs(naa) < 1e-12;
            boolean sab = Math.abs(nab) < 1e-12;
            boolean sba = Math.abs(nba) < 1e-12;
            boolean sbb = Math.abs(nbb) < 1e-12;

            MatrixD result = null;

            if (!saa) {
                MatrixD AA = this.multiply(this).multiplyScalar(naa);
                result = (result == null) ? AA : result.add(AA);
            }
            if (!sab) {
                MatrixD AB = this.multiply(Bblock).multiplyScalar(nab);
                result = (result == null) ? AB : result.add(AB);
            }
            if (!sba) {
                MatrixD BA = Bblock.multiply(this).multiplyScalar(nba);
                result = (result == null) ? BA : result.add(BA);
            }
            if (!sbb) {
                MatrixD BB = Bblock.multiply(Bblock).multiplyScalar(nbb);
                result = (result == null) ? BB : result.add(BB);
            }

            if (result == null) {
                result = new MatrixD(this.rows, this.cols);
            }
            return result;
        }

        /**
         * 5а) Локальна блочна версія (без MPI):
         *     M = naa*A*A + nab*A*B + nba*B*A + nbb*B*B.
         */
        public MatrixD LinAlg_AA_AB_BA_BB_local(int k,
                                                int blSize,
                                                MatrixD B,
                                                double naa,
                                                double nab,
                                                double nba,
                                                double nbb) {

            int n = k * blSize;
            if (this.rows != n || this.cols != n ||
                    B.rows != n || B.cols != n) {
                throw new IllegalArgumentException("Матриці мають бути n x n, n = k * blSize");
            }

            MatrixD[] blocksA = this.divideToBlocks(k, k);
            MatrixD[] blocksB = B.divideToBlocks(k, k);
            MatrixD[] blocksM = new MatrixD[k * k];

            for (int bi = 0; bi < k; bi++) {
                for (int bj = 0; bj < k; bj++) {
                    blocksM[bi * k + bj] = computeBlock(blocksA, blocksB, k, blSize,
                            bi, bj, naa, nab, nba, nbb);
                }
            }

            return MatrixD.matrixFromBlocks(blocksM, k, k);
        }

        /**
         * 5б) MPI-версія LinAlg_AA_AB_BA_BB з використанням
         *     Lab7_TransportObjs_Shulakova.scatter / allGather / gather.
         */
        public MatrixD LinAlg_AA_AB_BA_BB_MPI(int k,
                                              int blSize,
                                              MatrixD B,
                                              double naa,
                                              double nab,
                                              double nba,
                                              double nbb,
                                              Intracomm com,
                                              int root)
                throws MPIException, IOException, ClassNotFoundException {

            int rank = com.getRank();
            int size = com.getSize();

            if (size != k * k) {
                if (rank == root) {
                    System.out.println("Помилка: com.size() має дорівнювати k*k. size = " + size);
                }
                return null;
            }

            int n = k * blSize;
            if (this.rows != n || this.cols != n ||
                    B.rows != n || B.cols != n) {
                if (rank == root) {
                    System.out.println("Помилка: матриці мають бути n x n, n = k * blSize.");
                }
                return null;
            }

            MatrixD[] blocksA = null;
            MatrixD[] blocksB = null;

            if (rank == root) {
                blocksA = this.divideToBlocks(k, k);
                blocksB = B.divideToBlocks(k, k);
            }

            // Розсилка блоків A
            MatrixD[] localArrA = Lab7_TransportObjs_Shulakova.scatter(
                    blocksA, 1, root, com
            );
            MatrixD localA = localArrA[0];

            // Розсилка блоків B
            MatrixD[] localArrB = Lab7_TransportObjs_Shulakova.scatter(
                    blocksB, 1, root, com
            );
            MatrixD localB = localArrB[0];

            // AllGather: кожен процес отримує всі блоки A і B
            MatrixD[] allAblocks = Lab7_TransportObjs_Shulakova.allGather(
                    new MatrixD[]{localA}, 1, com
            );
            MatrixD[] allBblocks = Lab7_TransportObjs_Shulakova.allGather(
                    new MatrixD[]{localB}, 1, com
            );

            // Координати блоку (bi, bj) для поточного rank
            int bi = rank / k;
            int bj = rank % k;

            // Локальний блок результату
            MatrixD localM = computeBlock(allAblocks, allBblocks, k, blSize,
                    bi, bj, naa, nab, nba, nbb);

            // Збираємо всі блоки результату на root
            MatrixD[] gatheredBlocks = Lab7_TransportObjs_Shulakova.gather(
                    new MatrixD[]{localM}, 1, root, com
            );

            if (rank == root) {
                return MatrixD.matrixFromBlocks(gatheredBlocks, k, k);
            } else {
                return null;
            }
        }

        /**
         * Допоміжна функція: обчислити блок M_ij для даних (bi, bj),
         * використовуючи всі блоки A та B.
         */
        private static MatrixD computeBlock(MatrixD[] allA,
                                            MatrixD[] allB,
                                            int k,
                                            int blSize,
                                            int bi,
                                            int bj,
                                            double naa,
                                            double nab,
                                            double nba,
                                            double nbb) {

            MatrixD res = null;

            // (A*A)_ij
            if (Math.abs(naa) > 1e-12) {
                MatrixD blockAA = null;
                for (int t = 0; t < k; t++) {
                    MatrixD A_it = allA[bi * k + t];
                    MatrixD A_tj = allA[t * k + bj];
                    MatrixD prod = A_it.multiply(A_tj);
                    blockAA = (blockAA == null) ? prod : blockAA.add(prod);
                }
                blockAA = blockAA.multiplyScalar(naa);
                res = (res == null) ? blockAA : res.add(blockAA);
            }

            // (A*B)_ij
            if (Math.abs(nab) > 1e-12) {
                MatrixD blockAB = null;
                for (int t = 0; t < k; t++) {
                    MatrixD A_it = allA[bi * k + t];
                    MatrixD B_tj = allB[t * k + bj];
                    MatrixD prod = A_it.multiply(B_tj);
                    blockAB = (blockAB == null) ? prod : blockAB.add(prod);
                }
                blockAB = blockAB.multiplyScalar(nab);
                res = (res == null) ? blockAB : res.add(blockAB);
            }

            // (B*A)_ij
            if (Math.abs(nba) > 1e-12) {
                MatrixD blockBA = null;
                for (int t = 0; t < k; t++) {
                    MatrixD B_it = allB[bi * k + t];
                    MatrixD A_tj = allA[t * k + bj];
                    MatrixD prod = B_it.multiply(A_tj);
                    blockBA = (blockBA == null) ? prod : blockBA.add(prod);
                }
                blockBA = blockBA.multiplyScalar(nba);
                res = (res == null) ? blockBA : res.add(blockBA);
            }

            // (B*B)_ij
            if (Math.abs(nbb) > 1e-12) {
                MatrixD blockBB = null;
                for (int t = 0; t < k; t++) {
                    MatrixD B_it = allB[bi * k + t];
                    MatrixD B_tj = allB[t * k + bj];
                    MatrixD prod = B_it.multiply(B_tj);
                    blockBB = (blockBB == null) ? prod : blockBB.add(prod);
                }
                blockBB = blockBB.multiplyScalar(nbb);
                res = (res == null) ? blockBB : res.add(blockBB);
            }

            if (res == null) {
                res = new MatrixD(blSize, blSize);
            }
            return res;
        }
    }

    /**
     * main для демо:
     *  - генерує A, B;
     *  - рахує M локально (блоками);
     *  - рахує M через MPI + TransportObjs;
     *  - порівнює результати.
     */
    public static void main(String[] args)
            throws MPIException, IOException, ClassNotFoundException {

        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;
        int rank = comm.getRank();
        int size = comm.getSize();
        int root = 0;

        int k = (int) Math.round(Math.sqrt(size));
        if (k * k != size) {
            if (rank == root) {
                System.out.println("Для цього демо потрібно k*k процесів. size = " + size);
            }
            MPI.Finalize();
            return;
        }

        int blSize = 2;
        int n = k * blSize;

        MatrixD A;
        MatrixD B;
        MatrixD Mseq = null;

        double naa = 1.0;
        double nab = 2.0;
        double nba = 3.0;
        double nbb = 4.0;

        if (rank == root) {
            System.out.println("=== ТЕСТ MatrixD + TransportObjs ===");
            System.out.println("size = " + size + ", k = " + k + ", n = " + n);

            A = MatrixD.random(n, n, -5, 5);
            B = MatrixD.random(n, n, -5, 5);

            A.print("Матриця A:");
            B.print("Матриця B:");

            Mseq = A.LinAlg_AA_AB_BA_BB_local(k, blSize, B, naa, nab, nba, nbb);
            Mseq.print("M (послідовно, блоками):");
        } else {
            // на нерутових процесах створюємо просто "заглушки" потрібного розміру
            A = new MatrixD(n, n);
            B = new MatrixD(n, n);
        }

        MatrixD Mmpi = A.LinAlg_AA_AB_BA_BB_MPI(
                k, blSize, B, naa, nab, nba, nbb, comm, root
        );

        if (rank == root) {
            if (Mmpi != null) {
                Mmpi.print("M (MPI + TransportObjs):");
                boolean ok = Mseq.equalsApprox(Mmpi, 1e-9);
                System.out.println("Результати збігаються: " + ok);
            } else {
                System.out.println("MPI-результат дорівнює null (помилка).");
            }
        }

        MPI.Finalize();
    }
}

/*
mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab8_MatrixD_Extra_Shulakova


=== ТЕСТ MatrixD + TransportObjs ===
size = 4, k = 2, n = 4
Матриця A:
  -1,0   -2,0    4,0   -3,0
   5,0   -2,0    3,0    2,0
  -3,0    4,0   -2,0    2,0
  -3,0   -5,0    0,0    3,0

Матриця B:
  -4,0    4,0   -4,0   -3,0
  -3,0   -3,0   -5,0    3,0
  -3,0   -1,0   -5,0   -5,0
  -4,0    1,0    4,0    2,0

M (послідовно, блоками):
 255,0  -84,0  -26,0  101,0
 -14,0   -3,0  197,0   59,0
 303,0  -57,0   97,0  119,0
 -56,0  -35,0    4,0   88,0

M (MPI + TransportObjs):
 255,0  -84,0  -26,0  101,0
 -14,0   -3,0  197,0   59,0
 303,0  -57,0   97,0  119,0
 -56,0  -35,0    4,0   88,0

 */