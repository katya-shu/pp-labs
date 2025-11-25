package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

/**
 * EXAM_3.
 * Загальний випадок алгоритму Bareiss + track у MPI.
 *
 * Розподіл:
 *  - матриця A (n x n) розбивається по рядках між процесами;
 *  - кожен процес зберігає тільки свої локальні рядки;
 *  - на кожному кроці обирається глобальний ведучий елемент і
 *    виконується оновлення Bareiss у паралелі по рядках.
 *
 * Без перестановок рядків/стовпців:
 *  - track[0][s] = номер рядка ведучого елемента на кроці s;
 *  - track[1][s] = номер стовпця ведучого елемента на кроці s;
 *  - використані рядки/стовпці позначаються у usedRow/usedCol
 *    і більше не беруть участі в пошуку/оновленні.
 */
public class EXAM_DetGeneralMPI_Shulakova {

    private static final double EPS = 1e-12;

    /**
     * Допоміжний: випадкова матриця n x n з цілими у [min; max].
     */
    private static double[][] randomMatrix(int n, int min, int max) {
        java.util.Random rnd = new java.util.Random();
        double[][] a = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                a[i][j] = rnd.nextInt(max - min + 1) + min;
            }
        }
        return a;
    }

    /**
     * Послідовний загальний Bareiss + track для повної матриці (на root)
     * — для перевірки коректності розпаралеленого варіанту.
     */
    private static double detAndTrackGeneralSequential(double[][] M, int[][] trackOut) {
        int n = M.length;
        if (n == 0) {
            trackOut[0] = new int[0];
            trackOut[1] = new int[0];
            return 0.0;
        }
        if (M[0].length != n) {
            throw new IllegalArgumentException("Матриця має бути квадратною");
        }

        boolean[] usedRow = new boolean[n];
        boolean[] usedCol = new boolean[n];
        int[] tmpR = new int[n];
        int[] tmpC = new int[n];

        double den = 1.0;
        int rank = 0;

        for (int step = 0; step < n; step++) {
            int pRow = -1, pCol = -1;
            outer:
            for (int i = 0; i < n; i++) {
                if (usedRow[i]) continue;
                for (int j = 0; j < n; j++) {
                    if (usedCol[j]) continue;
                    if (Math.abs(M[i][j]) > EPS) {
                        pRow = i;
                        pCol = j;
                        break outer;
                    }
                }
            }
            if (pRow == -1) break;

            double pivot = M[pRow][pCol];
            if (rank == 0) {
                den = 1.0;
            }

            for (int i = 0; i < n; i++) {
                if (usedRow[i] || i == pRow) continue;
                double Mik = M[i][pCol];
                for (int j = 0; j < n; j++) {
                    if (usedCol[j] || j == pCol) continue;
                    double p = pivot * M[i][j] - Mik * M[pRow][j];
                    M[i][j] = p / den;
                }
            }

            usedRow[pRow] = true;
            usedCol[pCol] = true;
            tmpR[rank] = pRow;
            tmpC[rank] = pCol;
            den = pivot;
            rank++;
        }

        int[] trR = new int[rank];
        int[] trC = new int[rank];
        System.arraycopy(tmpR, 0, trR, 0, rank);
        System.arraycopy(tmpC, 0, trC, 0, rank);
        trackOut[0] = trR;
        trackOut[1] = trC;

        if (rank == 0) return 0.0;
        int lastRow = trR[rank - 1];
        int lastCol = trC[rank - 1];
        return M[lastRow][lastCol];
    }

    /**
     * Обчислення Bareiss + track у MPI з розподілом по рядках.
     *
     * @param localM      локальні рядки (localRows x n)
     * @param n           розмір повної матриці
     * @param trackRows   масив довжини n (на root заповнюється першими rank елементами)
     * @param trackCols   масив довжини n (на root заповнюється першими rank елементами)
     * @param comm        комунікатор
     * @param root        ранг процесу root
     * @return значення підвизначника rank x rank (останній pivot) на root,
     *         на інших процесах можна повертати 0.0
     */
    private static double detAndTrackGeneralDistributed(
            double[][] localM,
            int n,
            int[] trackRows,
            int[] trackCols,
            Intracomm comm,
            int root
    ) throws MPIException {

        int rank = comm.getRank();
        int size = comm.getSize();

        // Розрахунок розподілу рядків: base + "хвіст"
        int base = n / size;
        int rem = n % size;
        int localRows = (rank < rem) ? (base + 1) : base;
        int startRow = rank * base + Math.min(rank, rem);

        // Масиви використаних рядків/стовпців (спільні, синхронізуються через root)
        int[] usedRow = new int[n]; // 0/1
        int[] usedCol = new int[n]; // 0/1

        double den = 1.0;
        double lastPivot = 0.0;
        int rankDetected = 0;

        int maxSteps = n;
        for (int step = 0; step < maxSteps; step++) {

            // 1. Локальний пошук кандидата на ведучий елемент
            int localBestRow = -1;
            int localBestCol = -1;
            outer:
            for (int li = 0; li < localRows; li++) {
                int gRow = startRow + li;
                if (gRow >= n) break;
                if (usedRow[gRow] == 1) continue;
                for (int j = 0; j < n; j++) {
                    if (usedCol[j] == 1) continue;
                    double val = localM[li][j];
                    if (Math.abs(val) > EPS) {
                        localBestRow = gRow;
                        localBestCol = j;
                        break outer; // перший підходящий у локальному порядку
                    }
                }
            }

            // 2. Збираємо кандидатів на root
            int[] sendCand = new int[]{localBestRow, localBestCol};
            int[] allCands = null;
            if (rank == root) {
                allCands = new int[2 * size];
            }
            comm.gather(sendCand, 2, MPI.INT,
                    allCands, 2, MPI.INT, root);

            int pivotRow = -1;
            int pivotCol = -1;
            int pivotOwner = -1;

            if (rank == root) {
                for (int p = 0; p < size; p++) {
                    int rRow = allCands[2 * p];
                    int rCol = allCands[2 * p + 1];
                    if (rRow < 0) continue;
                    if (pivotRow == -1 ||
                            rRow < pivotRow ||
                            (rRow == pivotRow && rCol < pivotCol)) {
                        pivotRow = rRow;
                        pivotCol = rCol;
                        pivotOwner = p;
                    }
                }
                if (pivotRow == -1) {
                    // Немає більше ведучих — ранг менший за n
                    rankDetected = step;
                } else {
                    rankDetected = step + 1;
                }
            }

            // 3. Розсилаємо pivotRow, pivotCol, pivotOwner, rankDetected
            int[] pivotInfo = new int[4]; // [pivotRow, pivotCol, pivotOwner, rankDetected]
            if (rank == root) {
                pivotInfo[0] = pivotRow;
                pivotInfo[1] = pivotCol;
                pivotInfo[2] = pivotOwner;
                pivotInfo[3] = rankDetected;
            }
            comm.bcast(pivotInfo, 4, MPI.INT, root);

            pivotRow = pivotInfo[0];
            pivotCol = pivotInfo[1];
            pivotOwner = pivotInfo[2];
            rankDetected = pivotInfo[3];

            if (pivotRow == -1) {
                // Немає глобального ведучого — алгоритм завершено
                break;
            }

            // 4. PivotOwner розсилає значення pivot та увесь pivot-рядок
            double[] pivotValBuf = new double[1];
            double[] pivotRowData = new double[n];

            if (rank == pivotOwner) {
                int localIdx = pivotRow - startRow;
                if (localIdx < 0 || localIdx >= localRows) {
                    throw new IllegalStateException("Pivot row mapping помилковий на процесі " + rank);
                }
                pivotValBuf[0] = localM[localIdx][pivotCol];
                System.arraycopy(localM[localIdx], 0, pivotRowData, 0, n);
            }

            comm.bcast(pivotValBuf, 1, MPI.DOUBLE, pivotOwner);
            comm.bcast(pivotRowData, n, MPI.DOUBLE, pivotOwner);
            double pivotVal = pivotValBuf[0];

            // 5. Оновлення локальних рядків за формулою Bareiss
            for (int li = 0; li < localRows; li++) {
                int gRow = startRow + li;
                if (gRow >= n) break;
                if (usedRow[gRow] == 1 || gRow == pivotRow) continue;

                double Mik = localM[li][pivotCol];
                for (int j = 0; j < n; j++) {
                    if (usedCol[j] == 1 || j == pivotCol) continue;
                    double p = pivotVal * localM[li][j] - Mik * pivotRowData[j];
                    localM[li][j] = p / den;
                }
            }

            // 6. Оновлюємо den (тепер це поточний pivot)
            den = pivotVal;
            lastPivot = pivotVal;

            // 7. Root оновлює track та usedRow/usedCol і розсилає їх
            if (rank == root) {
                trackRows[rankDetected - 1] = pivotRow;
                trackCols[rankDetected - 1] = pivotCol;
                usedRow[pivotRow] = 1;
                usedCol[pivotCol] = 1;
            }

            comm.bcast(usedRow, n, MPI.INT, root);
            comm.bcast(usedCol, n, MPI.INT, root);
        }

        // Повертаємо значення підвизначника rankDetected x rankDetected (останній pivot)
        if (rank == root) {
            if (rankDetected == 0) return 0.0;
            return lastPivot;
        } else {
            return 0.0;
        }
    }

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;
        int rank = comm.getRank();
        int size = comm.getSize();
        int root = 0;

        // Розмір матриці
        int n = 8; // просто приклад; код працює і для n != size

        // Розрахунок розподілу рядків
        int base = n / size;
        int rem = n % size;
        int localRows = (rank < rem) ? (base + 1) : base;
        int startRow = rank * base + Math.min(rank, rem);

        double[][] localM = new double[localRows][n];
        double[][] Afull = null;

        if (rank == root) {
            System.out.println("=== EXAM_3: Загальний випадок Bareiss + track + MPI (розподіл по рядках) ===");
            System.out.println("Процесів (size) = " + size + ", n = " + n);
            if (size != 16) {
                System.out.println("Умова говорить про 16 процесорів, але код працює і для size = " + size);
            }

            // 1. Генеруємо повну матрицю
            Afull = randomMatrix(n, -5, 5);

            System.out.println("Повна матриця A:");
            printMatrix(Afull);

            // 2. Розсилаємо рядки кожному процесу
            for (int p = 0; p < size; p++) {
                int pBase = n / size;
                int pRem = n % size;
                int pRows = (p < pRem) ? (pBase + 1) : pBase;
                int pStart = p * pBase + Math.min(p, pRem);

                if (p == root) {
                    for (int li = 0; li < pRows; li++) {
                        System.arraycopy(Afull[pStart + li], 0, localM[li], 0, n);
                    }
                } else {
                    for (int li = 0; li < pRows; li++) {
                        double[] rowBuf = Afull[pStart + li];
                        comm.send(rowBuf, n, MPI.DOUBLE, p, 100 + p);
                    }
                }
            }
        } else {
            // Нерутові процеси отримують свої рядки
            for (int li = 0; li < localRows; li++) {
                double[] rowBuf = new double[n];
                comm.recv(rowBuf, n, MPI.DOUBLE, root, 100 + rank);
                System.arraycopy(rowBuf, 0, localM[li], 0, n);
            }
        }

        // ===== 3. Паралельний Bareiss + track =====
        int[] trackRows = new int[n];
        int[] trackCols = new int[n];
        double detSubMPI = detAndTrackGeneralDistributed(
                localM, n, trackRows, trackCols, comm, root
        );

        if (rank == root) {
            // ===== 4. Для контролю — послідовний Bareiss + track на Afull =====
            double[][] Aseq = new double[n][n];
            for (int i = 0; i < n; i++) {
                System.arraycopy(Afull[i], 0, Aseq[i], 0, n);
            }
            int[][] trackSeq = new int[2][];
            double detSubSeq = detAndTrackGeneralSequential(Aseq, trackSeq);

            System.out.println("Послідовний підвизначник rank x rank (останній pivot) = " + detSubSeq);
            System.out.println("MPI підвизначник rank x rank (останній pivot)        = " + detSubMPI);

            System.out.println("track (MPI) рядки:");
            printArrayPrefix(trackRows, trackSeq[0].length);
            System.out.println("track (MPI) стовпці:");
            printArrayPrefix(trackCols, trackSeq[1].length);

            System.out.println("track (Seq) рядки:");
            printArray(trackSeq[0]);
            System.out.println("track (Seq) стовпці:");
            printArray(trackSeq[1]);
        }

        MPI.Finalize();
    }

    private static void printMatrix(double[][] M) {
        for (double[] row : M) {
            for (double v : row) {
                System.out.printf("%6.1f ", v);
            }
            System.out.println();
        }
        System.out.println();
    }

    private static void printArray(int[] a) {
        System.out.print("[");
        for (int i = 0; i < a.length; i++) {
            if (i > 0) System.out.print(", ");
            System.out.print(a[i]);
        }
        System.out.println("]");
    }

    private static void printArrayPrefix(int[] a, int len) {
        System.out.print("[");
        for (int i = 0; i < len; i++) {
            if (i > 0) System.out.print(", ");
            System.out.print(a[i]);
        }
        System.out.println("]");
    }
}

/*
mpirun --oversubscribe -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.EXAM_DetGeneralMPI_Shulakova

=== EXAM_3: Загальний випадок Bareiss + track + MPI (розподіл по рядках) ===
Процесів (size) = 4, n = 8
Умова говорить про 16 процесорів, але код працює і для size = 4
Повна матриця A:
  -5,0   -1,0    5,0   -2,0   -5,0    5,0   -2,0    3,0
  -2,0    5,0   -2,0   -2,0   -1,0    3,0   -2,0   -2,0
  -1,0    5,0   -3,0    5,0   -5,0   -1,0    5,0   -1,0
  -4,0    5,0    3,0    3,0   -1,0   -5,0    1,0   -4,0
   0,0    1,0   -2,0   -1,0   -3,0    2,0   -2,0    3,0
   0,0   -1,0    2,0   -3,0    1,0    3,0   -1,0   -2,0
   4,0    0,0   -1,0    4,0   -3,0   -3,0    2,0    1,0
   2,0    4,0    2,0    1,0    1,0    3,0    3,0    4,0

Послідовний підвизначник rank x rank (останній pivot) = 328174.0
MPI підвизначник rank x rank (останній pivot)        = 328174.0
track (MPI) рядки:
[0, 1, 2, 3, 4, 5, 6, 7]
track (MPI) стовпці:
[0, 1, 2, 3, 4, 5, 6, 7]
track (Seq) рядки:
[0, 1, 2, 3, 4, 5, 6, 7]
track (Seq) стовпці:
[0, 1, 2, 3, 4, 5, 6, 7]

mpirun --oversubscribe -np 16 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.EXAM_DetGeneralMPI_Shulakova

=== EXAM_3: Загальний випадок Bareiss + track + MPI (розподіл по рядках) ===
Процесів (size) = 16, n = 8
Повна матриця A:
  -3,0   -3,0    0,0   -2,0    5,0   -3,0    0,0   -5,0
  -4,0   -1,0    2,0    4,0   -5,0    5,0    3,0   -3,0
   5,0   -3,0    3,0    4,0    5,0    5,0   -1,0    4,0
  -4,0    2,0   -5,0   -2,0   -4,0   -1,0    4,0   -4,0
   1,0   -5,0    1,0    1,0   -4,0    3,0   -2,0   -4,0
  -4,0    0,0    3,0    0,0   -2,0   -2,0   -4,0   -5,0
   2,0    4,0    3,0    2,0    0,0   -3,0   -4,0    0,0
   2,0    1,0    1,0   -2,0   -1,0   -5,0   -3,0    1,0

Послідовний підвизначник rank x rank (останній pivot) = -82430.0
MPI підвизначник rank x rank (останній pivot)        = -82430.0
track (MPI) рядки:
[0, 1, 2, 3, 4, 5, 6, 7]
track (MPI) стовпці:
[0, 1, 2, 3, 4, 5, 6, 7]
track (Seq) рядки:
[0, 1, 2, 3, 4, 5, 6, 7]
track (Seq) стовпці:
[0, 1, 2, 3, 4, 5, 6, 7]

Програма відпрацьовує коректно, детермінант і track правильні.
Попередження стосується внутрішнього механізму shared memory OpenMPI на macOS, а не помилки мого коду.

 */