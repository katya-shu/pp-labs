package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/**
 * Лабораторна 3 — мій приклад.
 * Тема: створення власних комунікаторів із підгруп процесів (even/odd) та колективна передача всередині кожного.
 *
 * Ідея:
 *  - Динамічно розбиваємо COMM_WORLD на дві групи: парні ранги та непарні ранги.
 *  - Для кожної групи створюємо окремий комунікатор через Group.incl(...) → Comm.create(...).
 *  - У кожній підгрупі свій «локальний корінь» (мінімальний ранг цієї групи) формує масив і робить bcast.
 *  - Інші процеси цієї групи приймають масив і друкують, що отримали.
 *
 * Навіщо так:
 *  - Показує роботу з Group/Comm, а також що create(...) повертає COMM_NULL (null у Java) для процесів,
 *    які не входять до групи — це треба перевіряти перед викликами колективних операцій.
 */
public class Lab3_MyExample_TestCreateIntracomm_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Ініціалізація MPI
        MPI.Init(args);

        // 2) Глобальні ідентифікатори
        final int worldRank = MPI.COMM_WORLD.getRank(); // глобальний ранг у COMM_WORLD
        final int worldSize = MPI.COMM_WORLD.getSize(); // розмір COMM_WORLD

        // 3) Побудова списків рангів для двох груп: парні та непарні
        int evenCount = (worldSize + 1) / 2;        // кількість парних рангів: 0,2,4,...
        int oddCount  = worldSize / 2;              // кількість непарних рангів: 1,3,5,...

        int[] evenRanks = new int[evenCount];
        int[] oddRanks  = new int[oddCount];

        // заповнення масивів рангів для груп
        int ei = 0, oi = 0;
        for (int r = 0; r < worldSize; r++) {
            if ((r % 2) == 0) {
                evenRanks[ei++] = r;
            } else {
                oddRanks[oi++] = r;
            }
        }

        // 4) Отримуємо базову групу світу
        mpi.Group worldGroup = MPI.COMM_WORLD.getGroup();

        // 5) Створюємо групи even/odd і відповідні комунікатори
        mpi.Group evenGroup = worldGroup.incl(evenRanks); // підмножина парних
        mpi.Group oddGroup  = worldGroup.incl(oddRanks);  // підмножина непарних

        Intracomm COMM_EVEN = MPI.COMM_WORLD.create(evenGroup);
        Intracomm COMM_ODD  = MPI.COMM_WORLD.create(oddGroup);

// 6) Членство в групах знаємо з парності глобального рангу
        boolean inEven = (worldRank % 2 == 0);
        boolean inOdd  = (worldRank % 2 == 1);

        // 7) Для кожної підгрупи організуємо незалежний bcast
        //    Розмір та вміст масиву вибираємо різні для чіткої верифікації.
        if (inEven) {
            // Локальна інформація про групу парних
            int localRank = COMM_EVEN.getRank();   // локальний ранг у COMM_EVEN
            int localSize = COMM_EVEN.getSize();   // розмір підгрупи парних

            int n = 6;                             // довжина масиву для even-групи
            int[] data = new int[n];

            // Локальний корінь: мінімальний глобальний ранг цієї групи — це завжди 0 для even, якщо worldSize>0.
            int rootLocalRank = 0; // бо ранг=0 у COMM_EVEN відповідає глобальному 0 (мінімальний у evenRanks)

            if (localRank == rootLocalRank) {
                // Формуємо вміст: чітко маркуємо масив, щоб по принту було видно групу
                for (int i = 0; i < n; i++) {
                    // Значення кодуємо як 2000 + i, щоб відрізняти від odd-групи
                    data[i] = 2000 + i;
                }
                System.out.println("[EVEN root worldRank=" + worldRank + "] готую й розсилаю: " + Arrays.toString(data));
            }

            // Колективна передача в межах COMM_EVEN
            COMM_EVEN.bcast(data, data.length, MPI.INT, rootLocalRank);

            // Виводимо підтвердження прийому з локальним і глобальним рангами
            System.out.println(String.format(
                    "[EVEN worldRank=%d | localRank=%d/%d] отримав %s",
                    worldRank, localRank, localSize, Arrays.toString(data)
            ));
        }

        if (inOdd) {
            // Локальна інформація про групу непарних
            int localRank = COMM_ODD.getRank();
            int localSize = COMM_ODD.getSize();

            int n = 4;                 // довжина масиву для odd-групи (інша, ніж у even)
            int[] data = new int[n];

            // Локальний корінь odd-групи — це той учасник, що відповідає мінімальному глобальному непарному (завжди 1).
            int rootLocalRank = 0;     // у COMM_ODD глобальний 1 стає локальним 0

            if (localRank == rootLocalRank) {
                for (int i = 0; i < n; i++) {
                    // Інша мітка для odd-групи
                    data[i] = 3000 + i;
                }
                System.out.println("[ODD  root worldRank=" + worldRank + "] готую й розсилаю: " + Arrays.toString(data));
            }

            COMM_ODD.bcast(data, data.length, MPI.INT, rootLocalRank);

            System.out.println(String.format(
                    "[ODD  worldRank=%d | localRank=%d/%d] отримав %s",
                    worldRank, localRank, localSize, Arrays.toString(data)
            ));
        }

        // 8) Прибираємо за собою (звільняємо групи). Комунікатори при бажанні також можна звільнити.
        evenGroup.free();
        oddGroup.free();
        worldGroup.free();

        // 9) Завершення MPI
        MPI.Finalize();
    }
}

/*
mpijava com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab3_MyExample_TestCreateIntracomm_Shulakova

вивід
[ODD  root worldRank=1] готую й розсилаю: [3000, 3001, 3002, 3003]
[EVEN root worldRank=0] готую й розсилаю: [2000, 2001, 2002, 2003, 2004, 2005]
[EVEN worldRank=0 | localRank=0/2] отримав [2000, 2001, 2002, 2003, 2004, 2005]
[ODD  worldRank=1 | localRank=0/2] отримав [3000, 3001, 3002, 3003]
[EVEN worldRank=2 | localRank=1/2] отримав [2000, 2001, 2002, 2003, 2004, 2005]
[ODD  worldRank=3 | localRank=1/2] отримав [3000, 3001, 3002, 3003]
 */