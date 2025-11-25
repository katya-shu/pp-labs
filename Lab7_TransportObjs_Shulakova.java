package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.Intracomm;
import mpi.MPI;
import mpi.MPIException;
import mpi.Status;

import java.io.*;
import java.util.Arrays;

/**
 * КОЛЕКТИВНІ ОПЕРАЦІЇ ДЛЯ ОБ’ЄКТІВ У БУДЬ-ЯКОМУ КОМУНІКАТОРІ (Scatter, Gather, AllGather)
 * ==========================================================================================
 * Удосконалення:
 *  - Підтримка будь-якого комунікатора (Intracomm), а не лише MPI.COMM_WORLD.
 *  - Передача не лише чисел, а й об’єктів (Serializable).
 *  - Реалізовано аналоги Scatter, Gather, AllGather.
 *
 * Технічна суть:
 *  - Об’єкти перетворюються в масив байтів (серіалізація).
 *  - Байти пересилаються через MPI як тип BYTE.
 *  - На приймачі байти знову перетворюються в об’єкти (десеріалізація).
 *
 * Обмеження:
 *  - Кожен елемент масиву повинен реалізовувати java.io.Serializable.
 *  - Для scatter: root має масив довжини recvCount * size.
 *  - Для gather/allGather: кожен процес має масив довжини sendCount.
 */
public class Lab7_TransportObjs_Shulakova {

    private static final int TAG_SCATTER = 7100;
    private static final int TAG_GATHER  = 7200;
    private static final int TAG_ALLGATH = 7300;

    /* ---------------------- Допоміжні методи ---------------------- */

    // Серіалізація об’єкта у масив байтів
    private static byte[] serialize(Object obj) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(obj);
        }
        return bos.toByteArray();
    }

    // Десеріалізація масиву байтів у об’єкт
    private static Object deserialize(byte[] arr) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(arr))) {
            return ois.readObject();
        }
    }

    // Отримання повідомлення невідомої довжини через probe
    private static byte[] recvBytesWithProbe(Intracomm comm, int src, int tag) throws MPIException {
        Status st = comm.probe(src, tag);
        int n = st.getCount(MPI.BYTE);
        byte[] buf = new byte[n];
        comm.recv(buf, n, MPI.BYTE, src, tag);
        return buf;
    }

    // Передача рядка як байтів (замість MPI.OBJECT)
    private static String bcastString(Intracomm comm, int root, String valueOrNull) throws MPIException {
        int rank = comm.getRank();
        byte[] data;
        if (rank == root) {
            try {
                data = valueOrNull.getBytes("UTF-8");
            } catch (UnsupportedEncodingException e) {
                throw new RuntimeException(e);
            }
        } else {
            data = new byte[0];
        }
        int[] len = new int[]{data.length};
        comm.bcast(len, 1, MPI.INT, root);
        if (rank != root) data = new byte[len[0]];
        if (len[0] > 0) comm.bcast(data, data.length, MPI.BYTE, root);
        try {
            return new String(data, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    /* ---------------------- SCATTER ДЛЯ ОБ’ЄКТІВ ---------------------- */

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> T[] scatter(T[] sendbuf, int recvCount, int root, Intracomm comm)
            throws MPIException, IOException, ClassNotFoundException {

        int rank = comm.getRank();
        int size = comm.getSize();

        // Узгодження типу елементів
        String componentClassName = (rank == root)
                ? sendbuf.getClass().getComponentType().getName()
                : null;
        componentClassName = bcastString(comm, root, componentClassName);

        Class<?> componentClass = Class.forName(componentClassName);
        T[] recv = (T[]) java.lang.reflect.Array.newInstance(componentClass, recvCount);

        if (rank == root) {
            // root розсилає свої частини
            for (int dest = 0; dest < size; dest++) {
                int from = dest * recvCount;
                int to   = from + recvCount;
                T[] slice = Arrays.copyOfRange(sendbuf, from, to);
                byte[] bytes = serialize(slice);
                if (dest == root) {
                    T[] self = (T[]) deserialize(bytes);
                    System.arraycopy(self, 0, recv, 0, recvCount);
                } else {
                    comm.send(bytes, bytes.length, MPI.BYTE, dest, TAG_SCATTER);
                }
            }
        } else {
            // решта процесів отримують свої частини
            byte[] bytes = recvBytesWithProbe(comm, root, TAG_SCATTER);
            T[] data = (T[]) deserialize(bytes);
            System.arraycopy(data, 0, recv, 0, recvCount);
        }
        return recv;
    }

    /* ---------------------- GATHER ДЛЯ ОБ’ЄКТІВ ---------------------- */

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> T[] gather(T[] sendbuf, int sendCount, int root, Intracomm comm)
            throws MPIException, IOException, ClassNotFoundException {

        int rank = comm.getRank();
        int size = comm.getSize();

        String componentClassName = (rank == root)
                ? sendbuf.getClass().getComponentType().getName()
                : null;
        componentClassName = bcastString(comm, root, componentClassName);

        Class<?> componentClass = Class.forName(componentClassName);
        byte[] myBytes = serialize(sendbuf);

        if (rank == root) {
            // root приймає результати від усіх
            T[] gathered = (T[]) java.lang.reflect.Array.newInstance(componentClass, sendCount * size);
            T[] self = (T[]) deserialize(myBytes);
            System.arraycopy(self, 0, gathered, 0, sendCount);
            for (int src = 0; src < size; src++) {
                if (src == root) continue;
                byte[] bytes = recvBytesWithProbe(comm, src, TAG_GATHER);
                T[] part = (T[]) deserialize(bytes);
                System.arraycopy(part, 0, gathered, src * sendCount, sendCount);
            }
            return gathered;
        } else {
            // решта процесів відправляють свої частини
            comm.send(myBytes, myBytes.length, MPI.BYTE, root, TAG_GATHER);
            return null;
        }
    }

    /* ---------------------- ALLGATHER ДЛЯ ОБ’ЄКТІВ ---------------------- */

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> T[] allGather(T[] sendbuf, int sendCount, Intracomm comm)
            throws MPIException, IOException, ClassNotFoundException {

        int rank = comm.getRank();
        int size = comm.getSize();
        int root = 0;

        String componentClassName = (rank == root)
                ? sendbuf.getClass().getComponentType().getName()
                : null;
        componentClassName = bcastString(comm, root, componentClassName);

        Class<?> componentClass = Class.forName(componentClassName);
        byte[] myBytes = serialize(sendbuf);

        if (rank == root) {
            // root отримує від усіх
            byte[][] allBytes = new byte[size][];
            allBytes[root] = myBytes;
            for (int src = 1; src < size; src++) {
                allBytes[src] = recvBytesWithProbe(comm, src, TAG_ALLGATH);
            }

            // об’єднує всі частини в один масив
            T[] all = (T[]) java.lang.reflect.Array.newInstance(componentClass, sendCount * size);
            for (int p = 0; p < size; p++) {
                T[] part = (T[]) deserialize(allBytes[p]);
                System.arraycopy(part, 0, all, p * sendCount, sendCount);
            }

            // розсилає результат усім
            byte[] blob = serialize(all);
            int[] len = new int[]{blob.length};
            comm.bcast(len, 1, MPI.INT, root);
            if (size > 1) {
                comm.bcast(blob, blob.length, MPI.BYTE, root);
            }

            T[] result = (T[]) deserialize(blob);
            return result;

        } else {
            // решта процесів надсилають свої байти root-у
            comm.send(myBytes, myBytes.length, MPI.BYTE, root, TAG_ALLGATH);
            int[] len = new int[1];
            comm.bcast(len, 1, MPI.INT, root);
            byte[] blob = new byte[len[0]];
            if (len[0] > 0) {
                comm.bcast(blob, blob.length, MPI.BYTE, root);
            }
            T[] all = (T[]) deserialize(blob);
            return all;
        }
    }
}
