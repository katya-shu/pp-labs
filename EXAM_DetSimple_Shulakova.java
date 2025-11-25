package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

/**
 * EXAM_1.
 * Простий варіант алгоритму Bareiss для знаходження детермінанта
 * та послідовності ведучих елементів track, коли всі кутові
 * мінори ненульові і ведучі елементи розташовані на діагоналі:
 *
 * track[0][k] = k, track[1][k] = k.
 *
 * Реалізація на double[][] для демонстрації.
 */
public class EXAM_DetSimple_Shulakova {

    /**
     * Обчислює det(A) методом Bareiss для простого випадку.
     * Модифікує матрицю M in-place.
     *
     * @param M     квадратна матриця n x n (буде змінена)
     * @param track track[0] = рядки, track[1] = стовпці (довжина n)
     * @return детермінант як останній елемент M[n-1][n-1]
     */
    public static double detAndTrackSimple(double[][] M, int[][] track) {
        int n = M.length;
        if (n == 0) return 0.0;

        if (track.length != 2 || track[0].length != n || track[1].length != n) {
            throw new IllegalArgumentException("track має бути розміру [2][" + n + "]");
        }

        double den = 1.0;
        int[] trR = track[0];
        int[] trC = track[1];

        trR[0] = 0;
        trC[0] = 0;

        for (int k = 0; k < n - 1; k++) {
            double pivot = M[k][k];
            if (Math.abs(den) < 1e-12) {
                // деномінатор нульовий – алгоритм не застосовний у цьому варіанті
                return Double.NaN;
            }
            if (Math.abs(pivot) < 1e-12) {
                // у "простому" випадку такого бути не повинно
                return 0.0;
            }
            for (int i = k + 1; i < n; i++) {
                for (int j = k + 1; j < n; j++) {
                    double p = pivot * M[i][j] - M[i][k] * M[k][j];
                    M[i][j] = p / den;
                }
            }
            den = pivot;
            trR[k + 1] = k + 1;
            trC[k + 1] = k + 1;
        }

        return M[n - 1][n - 1];
    }

    /**
     * Демонстрація послідовного алгоритму + запуск у MPI-оточенні.
     * Обчислення виконуються на root-процесі, інші – просто ініціалізують MPI.
     */
    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;
        int rank = comm.getRank();
        int size = comm.getSize();

        if (rank == 0) {
            System.out.println("=== EXAM_1: Простий детермінант Bareiss + track ===");
            System.out.println("Кількість процесів (MPI): " + size);

            // Приклад з умови (3x3)
            double[][] A = {
                    {5, 3, 0},
                    {4, 1, 0},
                    {1, 1, 1}
            };

            int n = A.length;
            // Копія, щоб не псувати оригінал при обчисленнях
            double[][] M = new double[n][n];
            for (int i = 0; i < n; i++) {
                System.arraycopy(A[i], 0, M[i], 0, n);
            }

            int[][] track = new int[2][n];
            double det = detAndTrackSimple(M, track);

            System.out.println("Матриця A:");
            printMatrix(A);
            System.out.println("det = " + det);
            System.out.println("track[0] (рядки):");
            printArray(track[0]);
            System.out.println("track[1] (стовпці):");
            printArray(track[1]);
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
}

/*
mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.EXAM_DetSimple_Shulakova

=== EXAM_1: Простий детермінант Bareiss + track ===
Кількість процесів (MPI): 4
Матриця A:
   5,0    3,0    0,0
   4,0    1,0    0,0
   1,0    1,0    1,0

det = -7.0
track[0] (рядки):
[0, 1, 2]
track[1] (стовпці):
[0, 1, 2]


mpirun --oversubscribe -np 16 java -cp target/classes:openmpi/lib/mpi.jar \
    com.mathpar.NAUKMA.stud2025.GR01.Shulakova.EXAM_DetSimple_Shulakova

=== EXAM_1: Простий детермінант Bareiss + track ===
Кількість процесів (MPI): 16
Матриця A:
   5,0    3,0    0,0
   4,0    1,0    0,0
   1,0    1,0    1,0

det = -7.0
track[0] (рядки):
[0, 1, 2]
track[1] (стовпці):
[0, 1, 2]

Програма відпрацьовує коректно, детермінант і track правильні.
Попередження стосується внутрішнього механізму shared memory OpenMPI на macOS, а не помилки мого коду.
 */