package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;

public class Lab2_HelloWorldInfo_Shulakova {
    public static void main(String[] args) throws MPIException {
        // Ініціалізація паралельної частини програми. Будь-які виклики MPI дозволені лише після MPI.Init.
        MPI.Init(args);

        // MPI.COMM_WORLD — базовий комунікатор, що містить усі процеси поточного запуску.
        // getSize() — загальна кількість процесів у COMМ_WORLD.
        int worldSize = MPI.COMM_WORLD.getSize();

        // getRank() — номер поточного процесу у діапазоні [0 .. worldSize-1].
        int myRank = MPI.COMM_WORLD.getRank();

        // УВАГА: вивід не синхронізований — порядок рядків може бути довільним.
        System.out.println("WORLD size=" + worldSize + " | my rank=" + myRank);

        // Завершення паралельної частини. Після MPI.Finalize виклики MPI заборонені.
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab2_HelloWorldInfo_Shulakova
 */

/*
Вивід:
WORLD size=4 | my rank=2
WORLD size=4 | my rank=3
WORLD size=4 | my rank=1
WORLD size=4 | my rank=0
 */