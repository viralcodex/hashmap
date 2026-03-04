import java.util.Arrays;
import java.util.Random;

public class RobinHoodShowcaseBenchmark {
    private static final int INITIAL_CAPACITY = 1 << 20; // 1,048,576
    private static final double[] OCCUPANCY_LEVELS = { 0.60, 0.70, 0.74, 0.85 };
    private static final String[] WORKLOADS = { "Get-Hit", "Get-Miss", "Miss-Heavy(70% miss)" };

    private static final int LOOKUP_OPS = 1_000_000;
    private static final int WARMUP_ROUNDS = 4;
    private static final int MEASURED_RUNS = 15;
    private static final int FULL_SUITES = 10;

    private static final long KEY_SEED = 42L;
    private static final long QUERY_SEED = 99L;

    private static volatile long sink;

    public static void main(String[] args) {
        System.out.println("Robin Hood Showcase Benchmark");
        System.out.println("(lookup-heavy, near-threshold occupancy, no-delete workloads)");

        int[] universeKeys = buildShuffledKeys(INITIAL_CAPACITY * 2, KEY_SEED);

        for (double occupancy : OCCUPANCY_LEVELS) {
            int size = Math.max(1, (int) (INITIAL_CAPACITY * occupancy));
            int[] insertedKeys = Arrays.copyOf(universeKeys, size);

            int[] hitQueries = buildHitQueries(insertedKeys, LOOKUP_OPS, QUERY_SEED + 1);
            int[] missQueries = buildMissQueries(size, LOOKUP_OPS, QUERY_SEED + 2);
            int[] missHeavyQueries = buildMissHeavyQueries(insertedKeys, LOOKUP_OPS, 0.70, QUERY_SEED + 3);

            runOccupancyStabilitySuite(occupancy, insertedKeys, hitQueries, missQueries, missHeavyQueries);
        }
    }

    private static void runOccupancyStabilitySuite(double occupancy,
            int[] insertedKeys,
            int[] hitQueries,
            int[] missQueries,
            int[] missHeavyQueries) {
        System.out.printf("%n=== Occupancy %.2f (size=%d) ===%n", occupancy, insertedKeys.length);

        double[][] stdP50ByWorkload = new double[WORKLOADS.length][FULL_SUITES];
        double[][] rhP50ByWorkload = new double[WORKLOADS.length][FULL_SUITES];

        for (int suite = 0; suite < FULL_SUITES; suite++) {
            SuiteResult suiteResult = runOccupancySuite(insertedKeys, hitQueries, missQueries, missHeavyQueries);

            for (int workloadIndex = 0; workloadIndex < WORKLOADS.length; workloadIndex++) {
                stdP50ByWorkload[workloadIndex][suite] = suiteResult.standard[workloadIndex].p50;
                rhP50ByWorkload[workloadIndex][suite] = suiteResult.robin[workloadIndex].p50;
            }
        }

        printAggregateStabilityTable(stdP50ByWorkload, rhP50ByWorkload);
    }

    private static SuiteResult runOccupancySuite(
            int[] insertedKeys,
            int[] hitQueries,
            int[] missQueries,
            int[] missHeavyQueries) {

        BenchmarkStats stdHit = benchmarkGetHitStandard(insertedKeys, hitQueries);
        BenchmarkStats rhHit = benchmarkGetHitRobin(insertedKeys, hitQueries);

        BenchmarkStats stdMiss = benchmarkGetMissStandard(insertedKeys, missQueries);
        BenchmarkStats rhMiss = benchmarkGetMissRobin(insertedKeys, missQueries);

        BenchmarkStats stdMissHeavy = benchmarkMissHeavyStandard(insertedKeys, missHeavyQueries);
        BenchmarkStats rhMissHeavy = benchmarkMissHeavyRobin(insertedKeys, missHeavyQueries);

        return new SuiteResult(
            new BenchmarkStats[] { stdHit, stdMiss, stdMissHeavy },
            new BenchmarkStats[] { rhHit, rhMiss, rhMissHeavy });
    }

    private static BenchmarkStats benchmarkGetHitStandard(int[] insertedKeys, int[] queries) {
        warmupStandard(insertedKeys, queries);
        return measureStandard(insertedKeys, queries);
    }

    private static BenchmarkStats benchmarkGetHitRobin(int[] insertedKeys, int[] queries) {
        warmupRobin(insertedKeys, queries);
        return measureRobin(insertedKeys, queries);
    }

    private static BenchmarkStats benchmarkGetMissStandard(int[] insertedKeys, int[] queries) {
        warmupStandard(insertedKeys, queries);
        return measureStandard(insertedKeys, queries);
    }

    private static BenchmarkStats benchmarkGetMissRobin(int[] insertedKeys, int[] queries) {
        warmupRobin(insertedKeys, queries);
        return measureRobin(insertedKeys, queries);
    }

    private static BenchmarkStats benchmarkMissHeavyStandard(int[] insertedKeys, int[] queries) {
        warmupStandard(insertedKeys, queries);
        return measureStandard(insertedKeys, queries);
    }

    private static BenchmarkStats benchmarkMissHeavyRobin(int[] insertedKeys, int[] queries) {
        warmupRobin(insertedKeys, queries);
        return measureRobin(insertedKeys, queries);
    }

    private static void warmupStandard(int[] insertedKeys, int[] queries) {
        for (int i = 0; i < WARMUP_ROUNDS; i++) {
            StandardHashMap<Integer, Integer> map = new StandardHashMap<>(INITIAL_CAPACITY);
            prefillStandard(map, insertedKeys);
            consumeGetsStandard(map, queries);
        }
    }

    private static void warmupRobin(int[] insertedKeys, int[] queries) {
        for (int i = 0; i < WARMUP_ROUNDS; i++) {
            RobinHoodHashMap<Integer, Integer> map = new RobinHoodHashMap<>(INITIAL_CAPACITY);
            prefillRobin(map, insertedKeys);
            consumeGetsRobin(map, queries);
        }
    }

    private static BenchmarkStats measureStandard(int[] insertedKeys, int[] queries) {
        double[] nsPerOp = new double[MEASURED_RUNS];
        for (int run = 0; run < MEASURED_RUNS; run++) {
            StandardHashMap<Integer, Integer> map = new StandardHashMap<>(INITIAL_CAPACITY);
            prefillStandard(map, insertedKeys);

            long start = System.nanoTime();
            consumeGetsStandard(map, queries);
            long end = System.nanoTime();

            nsPerOp[run] = (end - start) / (double) queries.length;
        }
        return summarize(nsPerOp);
    }

    private static BenchmarkStats measureRobin(int[] insertedKeys, int[] queries) {
        double[] nsPerOp = new double[MEASURED_RUNS];
        for (int run = 0; run < MEASURED_RUNS; run++) {
            RobinHoodHashMap<Integer, Integer> map = new RobinHoodHashMap<>(INITIAL_CAPACITY);
            prefillRobin(map, insertedKeys);

            long start = System.nanoTime();
            consumeGetsRobin(map, queries);
            long end = System.nanoTime();

            nsPerOp[run] = (end - start) / (double) queries.length;
        }
        return summarize(nsPerOp);
    }

    private static void prefillStandard(StandardHashMap<Integer, Integer> map, int[] keys) {
        for (int key : keys) {
            map.put(key, key);
        }
    }

    private static void prefillRobin(RobinHoodHashMap<Integer, Integer> map, int[] keys) {
        for (int key : keys) {
            map.put(key, key);
        }
    }

    private static void consumeGetsStandard(StandardHashMap<Integer, Integer> map, int[] queries) {
        for (int key : queries) {
            Integer value = map.get(key);
            if (value != null) {
                sink += value;
            }
        }
    }

    private static void consumeGetsRobin(RobinHoodHashMap<Integer, Integer> map, int[] queries) {
        for (int key : queries) {
            Integer value = map.get(key);
            if (value != null) {
                sink += value;
            }
        }
    }

    private static int[] buildShuffledKeys(int size, long seed) {
        int[] keys = new int[size];
        for (int i = 0; i < size; i++) {
            keys[i] = i;
        }
        shuffle(keys, seed);
        return keys;
    }

    private static int[] buildHitQueries(int[] insertedKeys, int queryCount, long seed) {
        int[] queries = new int[queryCount];
        Random random = new Random(seed);
        for (int i = 0; i < queryCount; i++) {
            queries[i] = insertedKeys[random.nextInt(insertedKeys.length)];
        }
        return queries;
    }

    private static int[] buildMissQueries(int insertedSize, int queryCount, long seed) {
        int[] queries = new int[queryCount];
        Random random = new Random(seed);
        int base = insertedSize * 10;
        for (int i = 0; i < queryCount; i++) {
            queries[i] = base + random.nextInt(insertedSize * 4);
        }
        return queries;
    }

    private static int[] buildMissHeavyQueries(int[] insertedKeys, int queryCount, double missRatio, long seed) {
        int[] queries = new int[queryCount];
        Random random = new Random(seed);
        int missBase = insertedKeys.length * 10;
        for (int i = 0; i < queryCount; i++) {
            boolean miss = random.nextDouble() < missRatio;
            if (miss) {
                queries[i] = missBase + random.nextInt(insertedKeys.length * 4);
            } else {
                queries[i] = insertedKeys[random.nextInt(insertedKeys.length)];
            }
        }
        return queries;
    }

    private static void shuffle(int[] arr, long seed) {
        Random random = new Random(seed);
        for (int i = arr.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = arr[i];
            arr[i] = arr[j];
            arr[j] = tmp;
        }
    }

    private static BenchmarkStats summarize(double[] values) {
        double[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        return new BenchmarkStats(
                percentile(sorted, 0.50),
                percentile(sorted, 0.95),
                percentile(sorted, 0.99));
    }

    private static double percentile(double[] sorted, double p) {
        if (sorted.length == 1) {
            return sorted[0];
        }
        double index = p * (sorted.length - 1);
        int lo = (int) Math.floor(index);
        int hi = (int) Math.ceil(index);
        if (lo == hi) {
            return sorted[lo];
        }
        double w = index - lo;
        return sorted[lo] * (1.0 - w) + sorted[hi] * w;
    }

    private static void printAggregateStabilityTable(double[][] standardP50, double[][] robinP50) {
        System.out.println(
                "+----------------------+-----------------------+------------------------+-----------+-------------+");
        System.out.println(
                "| Workload             | Standard p50 mean±std | RobinHood p50 mean±std |   Winner  | RH vs Std % |");
        System.out.println(
                "+----------------------+-----------------------+------------------------+-----------+-------------+");

        for (int i = 0; i < WORKLOADS.length; i++) {
            double stdMean = mean(standardP50[i]);
            double stdStdDev = stddev(standardP50[i], stdMean);
            double rhMean = mean(robinP50[i]);
            double rhStdDev = stddev(robinP50[i], rhMean);

            String winner = stdMean <= rhMean ? "Standard" : "RobinHood";
            double rhVsStdPct = ((stdMean - rhMean) / stdMean) * 100.0;

            String stdText = String.format("%7.2f ± %5.2f", stdMean, stdStdDev);
            String rhText = String.format("%7.2f ± %5.2f", rhMean, rhStdDev);

            System.out.printf("| %-20s | %-20s | %-20s | %-9s | %11.2f |%n", WORKLOADS[i], stdText, rhText, winner,
                    rhVsStdPct);
        }

        System.out.println(
                "+----------------------+----------------------+----------------------+-----------+-------------+");
    }

    private static double mean(double[] values) {
        double total = 0.0;
        for (double value : values) {
            total += value;
        }
        return total / values.length;
    }

    private static double stddev(double[] values, double mean) {
        if (values.length <= 1) {
            return 0.0;
        }
        double sumSquared = 0.0;
        for (double value : values) {
            double delta = value - mean;
            sumSquared += delta * delta;
        }
        return Math.sqrt(sumSquared / (values.length - 1));
    }

    private static final class BenchmarkStats {
        final double p50;
        final double p95;
        final double p99;

        BenchmarkStats(double p50, double p95, double p99) {
            this.p50 = p50;
            this.p95 = p95;
            this.p99 = p99;
        }
    }

    private static final class SuiteResult {
        final BenchmarkStats[] standard;
        final BenchmarkStats[] robin;

        SuiteResult(BenchmarkStats[] standard, BenchmarkStats[] robin) {
            this.standard = standard;
            this.robin = robin;
        }
    }
}
