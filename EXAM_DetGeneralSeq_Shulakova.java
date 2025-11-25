package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

/**
 * EXAM_2.
 * Загальний послідовний алгоритм типу Bareiss без перестановок рядків/стовпців.
 *
 * Ідея:
 *  - на кожному кроці k обираємо ведучий елемент M[pivotRow][pivotCol],
 *    де рядок pivotRow та стовпець pivotCol ще не були використані
 *    і M[pivotRow][pivotCol] != 0;
 *  - ведучі записуємо в track:
 *      track[0][s] = pivotRow;
 *      track[1][s] = pivotCol;
 *    де s – номер обраного ведучого (0..rank-1);
 *  - оновлюємо підматрицю по формулі Bareiss:
 *      M[i][j] = (pivot * M[i][j] - M[i][pivotCol] * M[pivotRow][j]) / den,
 *    для всіх невикористаних i,j, крім самого ведучого рядка/стовпця;
 *  - den на кроці s – це значення ведучого з попереднього кроку (для s=0 — 1).
 *
 * Після s кроків ранг = s.
 * Значенням підвизначника s x s вважається останній ведучий елемент.
 */
public class EXAM_DetGeneralSeq_Shulakova {

    /**
     * Загальний алгоритм: повертає детермінант під-матриці розміру rank x rank
     * (останній ведучий елемент) та заповнює track тільки для перших rank позицій.
     *
     * @param M     квадратна матриця n x n (буде змінена)
     * @param track track[0] і track[1] будуть перезаписані як масиви довжини rank
     * @return значення останнього ведучого (як "det" підвизначника), або 0, якщо ранг = 0
     */
    public static double detAndTrackGeneral(double[][] M, int[][] track) {
        int n = M.length;
        if (n == 0) {
            track[0] = new int[0];
            track[1] = new int[0];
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
            // Пошук першого ненульового елемента серед ще не використаних рядків/стовпців
            int pRow = -1, pCol = -1;
            outer:
            for (int i = 0; i < n; i++) {
                if (usedRow[i]) continue;
                for (int j = 0; j < n; j++) {
                    if (usedCol[j]) continue;
                    if (Math.abs(M[i][j]) > 1e-12) {
                        pRow = i;
                        pCol = j;
                        break outer;
                    }
                }
            }

            if (pRow == -1) {
                // Немає більше ненульових елементів – ранг < n
                break;
            }

            double pivot = M[pRow][pCol];
            if (rank == 0) {
                den = 1.0;
            }

            // Оновлення підматриці Bareiss тільки по ще не використаних рядках/стовпцях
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

        // Скорочуємо track до реального рангу
        int[] trR = new int[rank];
        int[] trC = new int[rank];
        System.arraycopy(tmpR, 0, trR, 0, rank);
        System.arraycopy(tmpC, 0, trC, 0, rank);
        track[0] = trR;
        track[1] = trC;

        if (rank == 0) return 0.0;

        // Останній ведучий елемент – це значення підвизначника rank x rank
        int lastRow = trR[rank - 1];
        int lastCol = trC[rank - 1];
        return M[lastRow][lastCol];
    }

    /**
     * Невелика демонстрація.
     */
    public static void main(String[] args) {
        System.out.println("=== EXAM_2: Загальний послідовний випадок Bareiss + track ===");

        double[][] A = {
                {0, 0, 6},
                {0, 0, 2},
                {1, 1, 1}
        };

        int[][] track = new int[2][];
        // Робимо копію, бо алгоритм змінює M
        double[][] M = new double[A.length][A[0].length];
        for (int i = 0; i < A.length; i++) {
            System.arraycopy(A[i], 0, M[i], 0, A[0].length);
        }

        double detSub = detAndTrackGeneral(M, track);

        System.out.println("Матриця A:");
        printMatrix(A);
        System.out.println("Ранг = " + track[0].length);
        System.out.println("Підвизначник rank x rank (останній ведучий) = " + detSub);

        System.out.println("track[0] (рядки):");
        printArray(track[0]);
        System.out.println("track[1] (стовпці):");
        printArray(track[1]);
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
}

/*
java -cp target/classes \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.EXAM_DetGeneralSeq_Shulakova

=== EXAM_2: Загальний послідовний випадок Bareiss + track ===
Матриця A:
   0,0    0,0    6,0
   0,0    0,0    2,0
   1,0    1,0    1,0

Ранг = 2
Підвизначник rank x rank (останній ведучий) = 6.0
track[0] (рядки):
[0, 2]
track[1] (стовпці):
[2, 0]

 */