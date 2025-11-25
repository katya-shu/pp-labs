package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;

import java.util.Random;

/*

  • У моєму mpi.jar немає класу Cartcomm, тому замість Cartcomm створюємо
    підкомунікатори рядків і стовпців через Intracomm.split():
      - rowComm = COMM_WORLD.split(color = pr, key = pc)
      - colComm = COMM_WORLD.split(color = pc, key = pr)
    Це зберігає ранги в підкомунікаторах як pc у рядку та pr у стовпці, тому bcast з root=k працює.

  ЗАДАЧА:
    Обчислити M = 3*A*A + A*B + 2*B*B для блок-розподілених матриць (SUMMA).
    Кожен процес тримає локальний блок BS×BS, усього ґратка P×P, P = N/BS, size = P^2.

  ПАРАМЕТРИ (за замовчуванням 8 і 2, можна задати через args[0], args[1]):
    N, BS; вимога: N % BS == 0 та worldSize == (N/BS)^2.

  ДРУК:
    root збирає блоки та друкує A, B, M у форматі [[...],[...],...];

  ШВИДКОДІЯ:
    Використано SUMMA з bcast по рядках/стовпцях (менше трафіку, ніж all-to-all).
*/

public class Lab5_BlockMatPolyMul_Shulakova {
    // ---- утиліти ----
    private static int idx(int r, int c, int BS){ return r * BS + c; }

    private static void mulAdd(int[] C, int[] A, int[] B, int BS){
        for (int i = 0; i < BS; i++){
            for (int k = 0; k < BS; k++){
                int aik = A[idx(i, k, BS)];
                if (aik == 0) continue;
                for (int j = 0; j < BS; j++){
                    C[idx(i, j, BS)] += aik * B[idx(k, j, BS)];
                }
            }
        }
    }
    private static void zero(int[] X){ for(int i=0;i<X.length;i++) X[i]=0; }
    private static void axpby(int[] C, int alpha, int[] D, int beta){
        for (int i=0;i<C.length;i++) C[i] = alpha*C[i] + beta*D[i];
    }
    private static void placeBlock(int[][] dst, int[] src, int N, int BS, int pr, int pc){
        int r0 = pr*BS, c0 = pc*BS;
        for (int i=0;i<BS;i++)
            for (int j=0;j<BS;j++)
                dst[r0+i][c0+j] = src[idx(i,j,BS)];
    }
    private static void printMatrix(String name, int[][] M){
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" = [");
        for (int r=0;r<M.length;r++){
            if (r>0) sb.append(",");
            sb.append("[");
            for (int c=0;c<M[0].length;c++){
                if (c>0) sb.append(",");
                sb.append(M[r][c]);
            }
            sb.append("]");
        }
        sb.append("];");
        System.out.println(sb.toString());
    }

    // SUMMA: C = X*Y за допомогою широкомовлень у підкомунікаторах рядка/стовпця
    private static void summaMultiply(int[] C, int[] Xloc, int[] Yloc,
                                      Intracomm rowComm, Intracomm colComm,
                                      int P, int BS) throws MPIException {
        zero(C);
        int[] aBuf = new int[BS*BS];
        int[] bBuf = new int[BS*BS];

        int rowRank = rowComm.getRank(); // дорівнює pc (бо key=pc при split(color=pr))
        int colRank = colComm.getRank(); // дорівнює pr (бо key=pr при split(color=pc))

        for (int k=0;k<P;k++){
            if (rowRank == k) System.arraycopy(Xloc, 0, aBuf, 0, aBuf.length);
            rowComm.bcast(aBuf, aBuf.length, MPI.INT, k);

            if (colRank == k) System.arraycopy(Yloc, 0, bBuf, 0, bBuf.length);
            colComm.bcast(bBuf, bBuf.length, MPI.INT, k);

            mulAdd(C, aBuf, bBuf, BS);
        }
    }

    public static void main(String[] args) throws MPIException {
        MPI.Init(args);
        int worldRank = MPI.COMM_WORLD.getRank();
        int worldSize = MPI.COMM_WORLD.getSize();

        int N  = (args.length>=1)? Integer.parseInt(args[0]) : 8;
        int BS = (args.length>=2)? Integer.parseInt(args[1]) : 2;

        if (N % BS != 0){
            if (worldRank==0) System.err.println("Помилка: N має бути кратним BS. N="+N+" BS="+BS);
            MPI.Finalize(); return;
        }
        int P = N/BS;
        if (P*P != worldSize){
            if (worldRank==0) System.err.println("Помилка: size має дорівнювати (N/BS)^2 = "+(P*P)+", отримано "+worldSize);
            MPI.Finalize(); return;
        }

        int pr = worldRank / P; // координата рядка процеса
        int pc = worldRank % P; // координата стовпця процеса

        // Створення підкомунікаторів без Cartcomm:
        // у рядковому підкомі color=pr (фіксуємо рядок), key=pc -> локальні ранги 0..P-1 відповідають pc
        Intracomm rowComm = MPI.COMM_WORLD.split(pr, pc);
        // у стовпчиковому підкомі color=pc (фіксуємо стовпець), key=pr -> локальні ранги 0..P-1 відповідають pr
        Intracomm colComm = MPI.COMM_WORLD.split(pc, pr);

        Random rnd = new Random(1337 + worldRank);
        int blk = BS*BS;
        int[] A = new int[blk];
        int[] B = new int[blk];
        for (int i=0;i<blk;i++){ A[i]=rnd.nextInt(3); B[i]=rnd.nextInt(3); }

        int[] AA = new int[blk];
        int[] AB = new int[blk];
        int[] BB = new int[blk];

        // C=X*Y через SUMMA
        summaMultiply(AA, A, A, rowComm, colComm, P, BS);
        summaMultiply(AB, A, B, rowComm, colComm, P, BS);
        summaMultiply(BB, B, B, rowComm, colComm, P, BS);

        int[] M = new int[blk];
        for (int i=0;i<blk;i++) M[i] = 3*AA[i];
        axpby(M, 1, AB, 1);  // M = M + AB
        axpby(M, 1, BB, 2);  // M = M + 2*BB

        int root = 0;
        int[][] Aglob = null, Bglob = null, Mglob = null;

        if (worldRank == root){
            Aglob = new int[N][N];
            Bglob = new int[N][N];
            Mglob = new int[N][N];
            placeBlock(Aglob, A, N, BS, pr, pc);
            placeBlock(Bglob, B, N, BS, pr, pc);
            placeBlock(Mglob, M, N, BS, pr, pc);

            for (int r=0;r<worldSize;r++){
                if (r==root) continue;
                int otherPr = r / P;
                int otherPc = r % P;
                int[] Abuf = new int[blk];
                int[] Bbuf = new int[blk];
                int[] Mbuf = new int[blk];
                MPI.COMM_WORLD.recv(Abuf, blk, MPI.INT, r, 100);
                MPI.COMM_WORLD.recv(Bbuf, blk, MPI.INT, r, 101);
                MPI.COMM_WORLD.recv(Mbuf, blk, MPI.INT, r, 102);
                placeBlock(Aglob, Abuf, N, BS, otherPr, otherPc);
                placeBlock(Bglob, Bbuf, N, BS, otherPr, otherPc);
                placeBlock(Mglob, Mbuf, N, BS, otherPr, otherPc);
            }
            printMatrix("A", Aglob);
            printMatrix("B", Bglob);
            printMatrix("M", Mglob);
        } else {
            MPI.COMM_WORLD.send(A, blk, MPI.INT, root, 100);
            MPI.COMM_WORLD.send(B, blk, MPI.INT, root, 101);
            MPI.COMM_WORLD.send(M, blk, MPI.INT, root, 102);
        }

        MPI.Finalize();
    }
}

/*
mpirun -np 16 --oversubscribe \
  java --enable-native-access=ALL-UNNAMED \
  -cp target/classes:openmpi/lib/mpi.jar \
  com.mathpar.NAUKMA.stud2025.GR01.Shulakova.Lab5_BlockMatPolyMul_Shulakova


A = [[1,2,2,0,0,1,2,2],[0,2,1,0,0,0,2,2],[0,0,1,0,2,1,1,0],[2,2,0,2,0,2,0,2],[2,1,0,1,1,0,0,0],[0,1,0,2,0,2,2,0],[1,1,2,1,0,2,2,0],[1,0,0,0,2,0,0,2]];
B = [[0,1,2,2,1,0,0,0],[1,1,2,0,1,1,2,1],[0,1,2,1,1,2,0,1],[0,2,0,0,2,2,1,0],[2,1,2,0,1,0,0,1],[0,2,2,2,2,1,2,1],[0,1,2,2,1,0,0,0],[1,0,1,1,0,2,1,2]];
M = [[25,52,64,28,49,56,58,47],[24,41,67,35,41,39,43,45],[27,38,45,34,38,40,33,20],[40,72,60,46,42,50,64,68],[29,45,49,27,21,29,27,38],[33,69,63,56,39,69,56,39],[22,58,59,40,40,66,57,31],[31,33,38,32,39,27,22,38]];
 */