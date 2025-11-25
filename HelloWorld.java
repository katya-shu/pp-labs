package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.*;

public class HelloWorld {
    public static void main(String[] args) throws MPIException {
        // iнiцiалiзацiя паралельної частини
        MPI.Init(args);

        // визначення номера процесора
        int myrank = MPI.COMM_WORLD.getRank();

        // Мій варіант
        System.out.println("Процес № " + myrank + " : Привіт, світ!");

        // завершення паралельної частини
        MPI.Finalize();
    }
}

/*
mpirun -np 4 \
  java -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.HelloWorld
 */

//Вивід:
//Процес № 0 : Привіт, світ!
//Процес № 1 : Привіт, світ!
//Процес № 2 : Привіт, світ!
//Процес № 3 : Привіт, світ!
