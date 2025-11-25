package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

import java.io.Serializable;
import java.util.Arrays;

/*
  Єдиний лаунчер для 7 тестів:
    1) reduce
    2) allreduce
    3) reducescatter
    4) scan
    5) scatterObjs     (колективні об’єктні операції через Lab7_TransportObjs_Shulakova)
    6) gatherObjs
    7) allGatherObjs */


public class Lab7_AllTests_Shulakova {

    /* -------------------------- Допоміжне -------------------------- */

    // Простий серіалізований клас для об’єктних тестів
    public static class Pair implements Serializable {
        public int id;
        public String val;
        public Pair(int id, String val) { this.id = id; this.val = val; }
        @Override public String toString() { return "(" + id + "," + val + ")"; }
    }

    private static void printAll(String prefix, int rank, Object data) {
        System.out.println(prefix + " rank=" + rank + " : " + data);
    }

    private static String arr(int[] a){ return Arrays.toString(a); }

    /* =========================== main() ============================ */

    public static void main(String[] args) throws Exception {
        // ініціалізація MPI
        MPI.Init(args);
        Intracomm comm = MPI.COMM_WORLD;
        int rank = comm.getRank();
        int size = comm.getSize();

        if (args.length == 0) {
            if (rank == 0) {
                System.out.println("Вкажи тест: reduce | allreduce | reducescatter | scan | scatterObjs | gatherObjs | allGatherObjs");
            }
            MPI.Finalize();
            return;
        }

        String which = args[0].toLowerCase();

        switch (which) {
            case "reduce":
                runReduce(comm);
                break;
            case "allreduce":
                runAllReduce(comm);
                break;
            case "reducescatter":
                runReduceScatter(comm);
                break;
            case "scan":
                runScan(comm);
                break;
            case "scatterobjs":
                runScatterObjs(comm);
                break;
            case "gatherobjs":
                runGatherObjs(comm);
                break;
            case "allgatherobjs":
                runAllGatherObjs(comm);
                break;
            default:
                if (rank == 0) {
                    System.out.println("Невідомий тест: " + which);
                }
        }

        // завершення паралельної частини
        MPI.Finalize();
    }

    /* ========================== ТЕСТИ (Lab 6) ========================== */

    // 1) reduce (операція суми поелементно; результат лише на root=0)
    private static void runReduce(Intracomm comm) throws MPIException {
        int rank = comm.getRank();
        int n = 5;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = rank * 10 + i;
        printAll("reduce | a", rank, arr(a));

        int[] q = new int[n];
        comm.reduce(a, q, n, MPI.INT, MPI.SUM, 0);
        if (rank == 0) {
            printAll("reduce | q(sum)@root", rank, arr(q));
        }
    }

    // 2) allreduce (поелементний добуток; результат на кожному процесі)
    private static void runAllReduce(Intracomm comm) throws MPIException {
        int rank = comm.getRank();
        int size = comm.getSize();
        int n = 5;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = rank * 10 + i;
        printAll("allreduce | a", rank, arr(a));

        int[] q = new int[n];
        comm.allReduce(a, q, n, MPI.INT, MPI.PROD);

        // впорядкований друк (щоб читалось)
        for (int j = 0; j < size; j++) {
            if (rank == j) printAll("allreduce | q(prod)", rank, arr(q));
            comm.barrier();
        }
    }

    // 3) reducescatter (сумуємо векторно та розрізаємо результат на неперетинні частини)
    //    ВАЖЛИВО: розмір групи = 4; recvcounts = {1,2,3,4}
    private static void runReduceScatter(Intracomm comm) throws MPIException {
        int rank = comm.getRank();
        int size = comm.getSize();
        if (size != 4) {
            if (rank == 0) System.out.println("reducescatter: цей приклад очікує np=4");
            return;
        }
        int n = 10; // просто як у прикладі
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = rank * 10 + i;
        printAll("reducescatter | a", rank, arr(a));

        int[] q = new int[n]; // приймальний буфер (реально значення мають сенс у своїх ділянках)
        comm.reduceScatter(a, q, new int[]{1, 2, 3, 4}, MPI.INT, MPI.SUM);
        printAll("reducescatter | q(partial sum)", rank, arr(q));
    }

    // 4) scan (префіксна сума поелементно; кожен процес отримує суму від 0..rank)
    private static void runScan(Intracomm comm) throws MPIException {
        int rank = comm.getRank();
        int size = comm.getSize();
        int n = 5;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = rank * 10 + i;
        printAll("scan | a", rank, arr(a));

        int[] q = new int[n];
        comm.scan(a, q, n, MPI.INT, MPI.SUM);

        for (int j = 0; j < size; j++) {
            if (rank == j) printAll("scan | q(prefix-sum)", rank, arr(q));
            comm.barrier();
        }
    }

    /* ====================== ТЕСТИ (Lab 7 — об’єкти) ====================== */

    // 5) scatterObjs: root розсилає об’єктний масив порціями по recvCount
    private static void runScatterObjs(Intracomm comm) throws Exception {
        int rank = comm.getRank();
        int size = comm.getSize();
        int root = 0;

        // параметр: скільки елементів отримує кожен
        int recvCount = 2;

        Pair[] recv;
        if (rank == root) {
            // загальний масив довжини size*recvCount
            Pair[] send = new Pair[size * recvCount];
            int idx = 0;
            for (int p = 0; p < size; p++) {
                for (int j = 0; j < recvCount; j++) {
                    send[idx++] = new Pair(p * 100 + j, "P" + p + "#" + j);
                }
            }
            System.out.println("scatterObjs | root has: " + Arrays.toString(send));
            recv = Lab7_TransportObjs_Shulakova.scatter(send, recvCount, root, comm);
        } else {
            recv = Lab7_TransportObjs_Shulakova.scatter(new Pair[0], recvCount, root, comm);
        }
        System.out.println("scatterObjs | rank=" + rank + " got: " + Arrays.toString(recv));
    }

    // 6) gatherObjs: кожен процес відправляє по sendCount елементів; root збирає в один масив
    private static void runGatherObjs(Intracomm comm) throws Exception {
        int rank = comm.getRank();
        int size = comm.getSize();
        int root = 0;

        int sendCount = 3;
        Pair[] local = new Pair[sendCount];
        for (int i = 0; i < sendCount; i++) {
            local[i] = new Pair(rank * 100 + i, "R" + rank + "#" + i);
        }
        System.out.println("gatherObjs | rank=" + rank + " local=" + Arrays.toString(local));

        Pair[] gathered = Lab7_TransportObjs_Shulakova.gather(local, sendCount, root, comm);
        if (rank == root) {
            System.out.println("gatherObjs | ROOT gathered: " + Arrays.toString(gathered));
        }
    }

    // 7) allGatherObjs: кожен процес відправляє по sendCount; усі отримують зібраний масив
    private static void runAllGatherObjs(Intracomm comm) throws Exception {
        int rank = comm.getRank();
        int size = comm.getSize();

        int sendCount = 2;
        Pair[] local = new Pair[sendCount];
        for (int i = 0; i < sendCount; i++) {
            local[i] = new Pair(rank * 100 + i, "A" + rank + "#" + i);
        }
        System.out.println("allGatherObjs | rank=" + rank + " local=" + Arrays.toString(local));

        Pair[] all = Lab7_TransportObjs_Shulakova.allGather(local, sendCount, comm);
        System.out.println("allGatherObjs | rank=" + rank + " all=" + Arrays.toString(all));
    }
}
/*
  # Запуск: reduce (np=4 рекомендовано)
          mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
          com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova reduce
          (Вивід:
          reduce | a rank=1 : [10, 11, 12, 13, 14]
          reduce | a rank=2 : [20, 21, 22, 23, 24]
          reduce | a rank=3 : [30, 31, 32, 33, 34]
          reduce | a rank=0 : [0, 1, 2, 3, 4]
          reduce | q(sum)@root rank=0 : [60, 64, 68, 72, 76])
        # Запуск: allreduce (np=4)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova allreduce
        (Вивід:
        allreduce | a rank=2 : [20, 21, 22, 23, 24]
        allreduce | a rank=1 : [10, 11, 12, 13, 14]
        allreduce | a rank=0 : [0, 1, 2, 3, 4]
        allreduce | a rank=3 : [30, 31, 32, 33, 34]
        allreduce | q(prod) rank=0 : [0, 7161, 16896, 29601, 45696]
        allreduce | q(prod) rank=1 : [0, 7161, 16896, 29601, 45696]
        allreduce | q(prod) rank=2 : [0, 7161, 16896, 29601, 45696]
        allreduce | q(prod) rank=3 : [0, 7161, 16896, 29601, 45696])
        # Запуск: reducescatter (NP МАЄ ДОРІВНЮВАТИ 4!)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova reducescatter
        (Вивід:
        reducescatter | a rank=0 : [0, 1, 2, 3, 4, 5, 6, 7, 8, 9]
        reducescatter | a rank=1 : [10, 11, 12, 13, 14, 15, 16, 17, 18, 19]
        reducescatter | a rank=2 : [20, 21, 22, 23, 24, 25, 26, 27, 28, 29]
        reducescatter | a rank=3 : [30, 31, 32, 33, 34, 35, 36, 37, 38, 39]
        reducescatter | q(partial sum) rank=0 : [60, 0, 0, 0, 0, 0, 0, 0, 0, 0]
        reducescatter | q(partial sum) rank=1 : [64, 68, 0, 0, 0, 0, 0, 0, 0, 0]
        reducescatter | q(partial sum) rank=2 : [72, 76, 80, 0, 0, 0, 0, 0, 0, 0]
        reducescatter | q(partial sum) rank=3 : [84, 88, 92, 96, 0, 0, 0, 0, 0, 0])
        # Запуск: scan (np=4)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova scan
        (Вивід:
        scan | a rank=3 : [30, 31, 32, 33, 34]
        scan | a rank=2 : [20, 21, 22, 23, 24]
        scan | a rank=0 : [0, 1, 2, 3, 4]
        scan | a rank=1 : [10, 11, 12, 13, 14]
        scan | q(prefix-sum) rank=0 : [0, 1, 2, 3, 4]
        scan | q(prefix-sum) rank=1 : [10, 12, 14, 16, 18]
        scan | q(prefix-sum) rank=2 : [30, 33, 36, 39, 42]
        scan | q(prefix-sum) rank=3 : [60, 64, 68, 72, 76])
        # Запуск: scatterObjs (np=4)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova scatterObjs
        (Вивід:
        scatterObjs | root has: [(0,P0#0), (1,P0#1), (100,P1#0), (101,P1#1), (200,P2#0), (201,P2#1), (300,P3#0), (301,P3#1)]
        scatterObjs | rank=0 got: [(0,P0#0), (1,P0#1)]
        scatterObjs | rank=2 got: [(200,P2#0), (201,P2#1)]
        scatterObjs | rank=3 got: [(300,P3#0), (301,P3#1)]
        scatterObjs | rank=1 got: [(100,P1#0), (101,P1#1)])
        # Запуск: gatherObjs (np=4)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova gatherObjs
        (Вивід:
        gatherObjs | rank=1 local=[(100,R1#0), (101,R1#1), (102,R1#2)]
        gatherObjs | rank=2 local=[(200,R2#0), (201,R2#1), (202,R2#2)]
        gatherObjs | rank=0 local=[(0,R0#0), (1,R0#1), (2,R0#2)]
        gatherObjs | rank=3 local=[(300,R3#0), (301,R3#1), (302,R3#2)]
        gatherObjs | ROOT gathered: [(0,R0#0), (1,R0#1), (2,R0#2), (100,R1#0), (101,R1#1), (102,R1#2), (200,R2#0), (201,R2#1), (202,R2#2), (300,R3#0), (301,R3#1), (302,R3#2)])
        # Запуск: allGatherObjs (np=4)
        mpirun -np 4 java -cp target/classes:openmpi/lib/mpi.jar \
        com/mathpar/NAUKMA/stud2025/GR01/Shulakova/Lab7_AllTests_Shulakova allGatherObjs
        (Вивід:
        allGatherObjs | rank=0 local=[(0,A0#0), (1,A0#1)]
        allGatherObjs | rank=1 local=[(100,A1#0), (101,A1#1)]
        allGatherObjs | rank=2 local=[(200,A2#0), (201,A2#1)]
        allGatherObjs | rank=3 local=[(300,A3#0), (301,A3#1)]
        allGatherObjs | rank=0 all=[(0,A0#0), (1,A0#1), (100,A1#0), (101,A1#1), (200,A2#0), (201,A2#1), (300,A3#0), (301,A3#1)]
        allGatherObjs | rank=3 all=[(0,A0#0), (1,A0#1), (100,A1#0), (101,A1#1), (200,A2#0), (201,A2#1), (300,A3#0), (301,A3#1)]
        allGatherObjs | rank=2 all=[(0,A0#0), (1,A0#1), (100,A1#0), (101,A1#1), (200,A2#0), (201,A2#1), (300,A3#0), (301,A3#1)]
        allGatherObjs | rank=1 all=[(0,A0#0), (1,A0#1), (100,A1#0), (101,A1#1), (200,A2#0), (201,A2#1), (300,A3#0), (301,A3#1)])
        */