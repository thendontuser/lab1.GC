package ru.thendont;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

public class BenchmarkRunner {

    static final String CHECK = "-1471441217:1916787297:515236723";

    static final String[] MODES = {"base", "small", "reuse", "arrays", "stream"};

    static final int[] HEAP = {256, 384, 512, 768, 1024, 1536, 2048};

    static final int[] LOW = {128, 64, 32, 16, 8};

    static final Path DIR = Path.of("runs-" + System.currentTimeMillis());

    static String parse(Path log, int exit) throws Exception {
        boolean active = false;
        int young = 0, full = 0, pauses = 0;
        double total = 0, max = 0;
        String error = "ERROR";

        for (String line : Files.readAllLines(log)) {
            if (line.contains("OutOfMemoryError"))
                error = "OOM";

            if (line.contains("initialization of VM"))
                error = "VM_INIT";

            if (line.equals("BEGIN"))
                active = true;

            if (!active)
                continue;

            if (line.contains("] GC(") && line.contains(" Pause ") && line.endsWith("ms")) {
                int pos = line.lastIndexOf(' ') + 1;
                String v = line.substring(pos, line.length() - 2);
                double ms = Double.parseDouble(v.replace(',', '.'));
                pauses++;

                if (line.contains(" Pause Young"))
                    young++;
                if (line.contains(" Pause Full"))
                    full++;

                total += ms;
                max = Math.max(max, ms);
            }

            if (line.startsWith("END ") && exit == 0) {
                String[] parts = line.split(" ");
                if (!CHECK.equals(parts[2]))
                    return "WRONG;;;;;;";

                double t = Long.parseLong(parts[1]) / 1e6;

                return String.format(Locale.ROOT, "OK;%.3f;%d;%d;%d;%.3f;%.3f", t, young, full, pauses, total, max);
            }
        }

        return error + ";;;;;;";
    }

    static void test(String mode, String gc, int mb, int rep) throws Exception {
        String key = mode + ";" + gc + ";" + mb + ";" + rep;
        Path file = DIR.resolve(key.replace(';','-') + ".log");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        int exit = new ProcessBuilder(java,
                "-Xms" + mb + "m", "-Xmx" + mb + "m",
                "-XX:+Use" + gc + "GC", "-Xlog:gc:stdout",
                "-cp", System.getProperty("java.class.path"),
                "ru.thendont.SensorApp", mode).redirectErrorStream(true)
                .redirectOutput(file.toFile()).start().waitFor();
        String row = key + ";" + parse(file, exit);
        System.out.println(row);
        Files.writeString(DIR.resolve("results.csv"), row + "\n", StandardOpenOption.APPEND);
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectory(DIR);
        System.out.println(DIR);
        Files.writeString(DIR.resolve("results.csv"), "mode;gc;mb;rep;status;ms;young;full;pauses;" + "sum_ms;max_ms\n");

        for (int rep = 1; rep <= 3; rep++) {
            switch (args[0]) {
                case "initial" -> {
                    for (int h : HEAP)
                        test("base","G1",h,rep);

                    for (String gc : List.of("Serial","Parallel"))
                        for (int h : new int[]{256,1024})
                            test("base",gc,h,rep);
                }
                case "optimized", "low" -> {
                    boolean low = args[0].equals("low");

                    for (String mode : MODES) {
                        if (!low && mode.equals("base"))
                            continue;

                        for (int h : low ? LOW : HEAP)
                            test(mode,"G1",h,rep);
                    }
                }
                case "check" -> {
                    for (String m : MODES)
                        test(m,"G1",256,rep);
                    return;
                }
                default -> throw new IllegalArgumentException();
            }
        }
    }
}