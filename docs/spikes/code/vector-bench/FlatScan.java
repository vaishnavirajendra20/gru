// Part 1.7 (T1.7.2): brute-force top-10 search, single thread. HOST-JVM numbers, not Android.
// Run: java -Xmx4g docs/spikes/code/vector-bench/FlatScan.java
import java.util.PriorityQueue;
import java.util.Random;

public class FlatScan {
    static final int DIM = 384, TOP = 10, QUERIES = 40, WARMUP = 10;

    public static void main(String[] args) {
        System.out.println("vectors,format,dim,vectorMiB,p50ms,p95ms,top10OverlapWithFloat");
        for (int n : new int[] {10_000, 100_000, 1_000_000}) run(n);
    }

    static float[] unit(Random r) {
        float[] v = new float[DIM];
        double s = 0;
        for (int i = 0; i < DIM; i++) { v[i] = (float) r.nextGaussian(); s += v[i] * v[i]; }
        for (int i = 0; i < DIM; i++) v[i] /= (float) Math.sqrt(s);
        return v;
    }

    static byte[] quantise(float[] v) {
        byte[] b = new byte[DIM];
        for (int i = 0; i < DIM; i++) b[i] = (byte) Math.max(-127, Math.min(127, Math.round(v[i] * 512)));
        return b;
    }

    static void run(int n) {
        Random r = new Random(1);
        float[] f = new float[n * DIM];
        byte[] q = new byte[n * DIM];
        for (int i = 0; i < n; i++) {
            float[] v = unit(r);
            System.arraycopy(v, 0, f, i * DIM, DIM);
            System.arraycopy(quantise(v), 0, q, i * DIM, DIM);
        }
        double[] tf = new double[QUERIES], tq = new double[QUERIES];
        double overlap = 0;
        for (int k = -WARMUP; k < QUERIES; k++) {
            float[] query = unit(r);
            byte[] bq = quantise(query);
            long a = System.nanoTime();
            var exact = searchFloat(f, query, n);
            long b = System.nanoTime();
            var approx = searchByte(q, bq, n);
            long c = System.nanoTime();
            if (k < 0) continue;
            tf[k] = (b - a) / 1e6;
            tq[k] = (c - b) / 1e6;
            approx.retainAll(exact);
            overlap += approx.size() / (double) TOP;
        }
        print(n, "float32", n * DIM * 4L, tf, 1);
        print(n, "int8", n * (long) DIM, tq, overlap / QUERIES);
    }

    static void print(int n, String format, long bytes, double[] t, double overlap) {
        java.util.Arrays.sort(t);
        System.out.printf("%d,%s,%d,%.1f,%.2f,%.2f,%.2f%n", n, format, DIM, bytes / 1048576.0,
                t[t.length / 2], t[(int) (t.length * 0.95) - 1], overlap);
    }

    static java.util.Set<Integer> searchFloat(float[] data, float[] q, int n) {
        var heap = new PriorityQueue<float[]>((x, y) -> Float.compare(x[0], y[0]));
        float floor = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float s = 0;
            for (int d = 0, o = i * DIM; d < DIM; d++) s += data[o + d] * q[d];
            if (s > floor) {
                heap.add(new float[] {s, i});
                if (heap.size() > TOP) heap.poll();
                if (heap.size() == TOP) floor = heap.peek()[0];
            }
        }
        return ids(heap);
    }

    static java.util.Set<Integer> searchByte(byte[] data, byte[] q, int n) {
        var heap = new PriorityQueue<float[]>((x, y) -> Float.compare(x[0], y[0]));
        float floor = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int s = 0;
            for (int d = 0, o = i * DIM; d < DIM; d++) s += data[o + d] * q[d];
            if (s > floor) {
                heap.add(new float[] {s, i});
                if (heap.size() > TOP) heap.poll();
                if (heap.size() == TOP) floor = heap.peek()[0];
            }
        }
        return ids(heap);
    }

    static java.util.Set<Integer> ids(PriorityQueue<float[]> heap) {
        var s = new java.util.HashSet<Integer>();
        for (float[] e : heap) s.add((int) e[1]);
        return s;
    }
}
