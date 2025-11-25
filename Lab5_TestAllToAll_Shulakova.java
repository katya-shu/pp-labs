package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

import java.util.Arrays;

/**
 * Lab 5 — allToAll
 * Each process sends a distinct element to EVERY other process.
 * Here we prepare an array `a` of length n (= np for a clean demo).
 * With sendcount=1, element a[j] from rank r goes to rank j.
 * Result `q` at each rank contains one value from every rank, ordered by rank.
 */
public class Lab5_TestAllToAll_Shulakova {
    public static void main(String[] args) throws MPIException {
        // 1) Initialize MPI
        MPI.Init(args);

        // 2) Rank and world size
        int rank = MPI.COMM_WORLD.getRank();
        int np   = MPI.COMM_WORLD.getSize();

        // 3) For a neat mapping, choose n == np (4 in the original example).
        int n = np;                       // keep n equal to number of processes
        int[] a = new int[n];

        // Fill local buffer: 0..(n-1) offset by rank*10 (for visual trace)
        for (int i = 0; i < n; i++) {
            a[i] = rank * 10 + i;
        }
        System.out.println("rank = " + rank + " : a = " + Arrays.toString(a));

        // 4) Receive buffer: one element from each rank
        int[] q = new int[n];

        // 5) All-to-all exchange:
        //    - sendcount=1 ⇒ send exactly a[i] to rank i
        //    - recvcount=1 ⇒ receive exactly one int from every rank
        MPI.COMM_WORLD.allToAll(a, 1, MPI.INT, q, 1, MPI.INT);

        // 6) Each rank prints what it received
        System.out.println("rank = " + rank + " : q = " + Arrays.toString(q));

        // 7) Finalize MPI
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_TestAllToAll_Shulakova

Вивід:
rank = 0 : a = [0, 1, 2, 3]
rank = 1 : a = [10, 11, 12, 13]
rank = 2 : a = [20, 21, 22, 23]
rank = 3 : a = [30, 31, 32, 33]
rank = 0 : q = [0, 10, 20, 30]
rank = 1 : q = [1, 11, 21, 31]
rank = 3 : q = [3, 13, 23, 33]
rank = 2 : q = [2, 12, 22, 32]
 */