package ru.thendont;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

public class SensorApp {

    static final int SIZE = 500_000, N = 1000;

    record Reading(int id, int value) { }

    static class Stats {

        long[] sums = new long[N];

        int[] counts = new int[N], alarms = new int[N];

        void add(int id, int value) {
            sums[id] += value;
            counts[id]++;
            if (value > 8500)
                alarms[id]++;
        }

        String result() {
            return Arrays.hashCode(sums) + ":" + Arrays.hashCode(counts) + ":" + Arrays.hashCode(alarms);
        }
    }

    static void base(Random r, Stats s) {
        var list = new ArrayList<Reading>(SIZE);

        for (int i = 0; i < SIZE; i++)
            list.add(new Reading(r.nextInt(N), r.nextInt(10000)));

        for (Reading x : list)
            s.add(x.id(), x.value());
    }

    static Stats run(String mode, int batches) {
        Random r = new Random(42);
        Stats s = new Stats();

        switch (mode) {
            case "base" -> {
                for (int b = 0; b < batches; b++)
                    base(r, s);
            }
            default -> throw new IllegalArgumentException(mode);
        }

        return s;
    }

    public static void main(String[] args) {
        String mode = args[0];

        System.out.println("WARM " + run(mode, 10).result());
        System.out.println("BEGIN");
        long start = System.nanoTime();
        Stats s = run(mode, 100);
        long ns = System.nanoTime() - start;
        System.out.println("END " + ns + " " + s.result());

        for (int i = 0; i < N; i++) {
            double mean = s.counts[i] == 0 ? Double.NaN : s.sums[i] / (100.0 * s.counts[i]);
            System.out.println(i + " " + s.sums[i] + " " + s.counts[i] + " " + s.alarms[i] + " " + mean);
        }
    }
}