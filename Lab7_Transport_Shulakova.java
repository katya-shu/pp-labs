package com.mathpar.NAUKMA.stud2025.GR01.Shulakova;

import mpi.MPI;
import mpi.MPIException;
import mpi.Status;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * УТИЛІТИ ДЛЯ ПЕРЕСИЛАННЯ ОБ’ЄКТІВ ТА ЇХ МАСИВІВ ЧЕРЕЗ MPI
 * ------------------------------------------------------------------
 * Ідея: JVM у MPI вміє напряму слати лише примітивні типи/їх масиви.
 * Щоб передати будь-який Java-об’єкт, ми робимо:
 *   (1) серіалізацію об’єкта -> byte[]
 *   (2) відправлення byte[] як MPI.BYTE
 *   (3) на приймачі: recv(byte[]), потім десеріалізація <- byte[]
 *
 * Нижче надані готові обгортки:
 *  - sendObject / recvObject        — один об’єкт
 *  - sendArrayOfObjects / recvArrayOfObjects — масив (послідовно по елементах, різні теги)
 *  - sendObjects / recvObjects      — масив «пакетом» (в один byte[], iSend + probe/recv)
 *  - bcastObject / bcastObjectArray — колективна розсилка (реалізується за потреби в тестах)
 *
 * ВАЖЛИВО:
 *  - Клас об’єкта має бути Serializable.
 *  - Теги/порядок викликів у відправника та отримувача повинні узгоджуватись.
 */
public class Lab7_Transport_Shulakova {

    /**
     * Відправляє масив об’єктів ПОЕЛЕМЕНТНО:
     * для елемента i використовується тег (tag + i).
     * Підходить, коли приймач очікує окремі об’єкти послідовно.
     */
    public static void sendArrayOfObjects(Object[] a, int proc, int tag)
            throws MPIException, IOException {
        for (int i = 0; i < a.length; i++) {
            sendObject(a[i], proc, tag + i);
        }
    }

    /**
     * Приймає рівно 4 об’єкти ПОЕЛЕМЕНТНО із тегами (tag + i).
     * Залишено «як є» за кодом викладача.
     * Якщо потрібна змінна довжина — краще використовуй recvObjects(m, ...).
     */
    public static Object[] recvArrayOfObjects(int proc, int tag)
            throws MPIException, IOException, ClassNotFoundException {
        Object[] o = new Object[4]; // фіксовані 4 елементи — як у прикладі
        for (int i = 0; i < 4; i++) {
            o[i] = recvObject(proc, tag + i);
        }
        return o;
    }

    /**
     * Відправляє ОДИН об’єкт:
     *  1) серіалізуємо в byte[]
     *  2) send(byte[]) з вказаним тегом/призначенням
     */
    public static void sendObject(Object a, int proc, int tag)
            throws MPIException, IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(bos);
        oos.writeObject(a);
        byte[] tmp = bos.toByteArray();
        MPI.COMM_WORLD.send(tmp, tmp.length, MPI.BYTE, proc, tag);
    }

    /**
     * Приймає ОДИН об’єкт:
     *  1) probe(proc, tag) — дізнатись розмір вхідного буфера в байтах
     *  2) recv(byte[]) — забрати рівно стільки байтів
     *  3) десеріалізувати назад у Object
     */
    public static Object recvObject(int proc, int tag)
            throws MPIException, IOException, ClassNotFoundException {
        Status st = MPI.COMM_WORLD.probe(proc, tag);         // блокуючий probe
        int size = st.getCount(MPI.BYTE);                    // скільки байтів прийде
        byte[] tmp = new byte[size];
        MPI.COMM_WORLD.recv(tmp, size, MPI.BYTE, proc, tag); // отримання тіла
        ByteArrayInputStream bis = new ByteArrayInputStream(tmp);
        ObjectInputStream ois = new ObjectInputStream(bis);
        return ois.readObject();                             // десеріалізація -> Object
    }

    /**
     * Відправляє МАСИВ об’єктів однією неблокуючою iSend:
     *  - весь масив спершу пишемо у ByteArrayOutputStream
     *  - переносимо в Direct ByteBuffer
     *  - iSend(Buffer) — повертає одразу, передача відбувається у фоновому режимі
     * Примітка: приймач повинен використовувати recvObjects(m, ...) з тим же tag.
     */
    public static void sendObjects(Object[] a, int proc, int tag) throws MPIException {
        ByteArrayOutputStream bos = null;
        try {
            bos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(bos);
            for (Object o : a) {
                oos.writeObject(o);
            }
            bos.toByteArray(); // ініціюємо формування масиву байтів
        } catch (Exception ex) {
            Logger.getLogger(Lab7_Transport_Shulakova.class.getName())
                    .log(Level.SEVERE, null, ex);
        }
        byte[] temp = bos.toByteArray();
        ByteBuffer buf = MPI.newByteBuffer(temp.length); // direct buffer для JNI
        buf.put(temp);
        MPI.COMM_WORLD.iSend(buf, temp.length, MPI.BYTE, proc, tag); // неблокуюча відправка
    }

    /**
     * Приймає МАСИВ із m об’єктів, надісланий як один «пакет»:
     *  1) probe(proc, tag) -> скільки байтів
     *  2) recv(arr) -> отримали весь пакунок
     *  3) послідовно читаємо m об’єктів із ObjectInputStream
     */
    public static Object[] recvObjects(int m, int proc, int tag) throws MPIException {
        Status s = MPI.COMM_WORLD.probe(proc, tag);
        int n = s.getCount(MPI.BYTE);
        byte[] arr = new byte[n];
        MPI.COMM_WORLD.recv(arr, n, MPI.BYTE, proc, tag);

        Object[] res = new Object[m];
        try {
            ByteArrayInputStream bis = new ByteArrayInputStream(arr);
            ObjectInputStream ois = new ObjectInputStream(bis);
            for (int i = 0; i < m; i++) {
                res[i] = ois.readObject();
            }
        } catch (Exception ex) {
            Logger.getLogger(Lab7_Transport_Shulakova.class.getName())
                    .log(Level.SEVERE, null, ex);
        }
        return res;
    }

}
