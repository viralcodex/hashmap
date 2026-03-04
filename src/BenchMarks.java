import java.util.Arrays;
import java.util.Random;

public class BenchMarks {
    private static final int ITERATIONS = 1_000_000;
    private static final int WARMUP_ITERATIONS = 100_000;
    private static final int WARMUP_ROUNDS = 10;
    private static final int RUNS = 10;

    private static volatile long warmupSink;

    private static long putNsOpStd[] = new long[RUNS];
    private static long getHitNsOpStd[] = new long[RUNS];
    private static long getMissNsOpStd[] = new long[RUNS];
    private static long removeNsOpStd[] = new long[RUNS];
    private static long putPlusGetNsOpStd[] = new long[RUNS];

    private static long putNsOpRobin[] = new long[RUNS];
    private static long getHitNsOpRobin[] = new long[RUNS];
    private static long getMissNsOpRobin[] = new long[RUNS];
    private static long removeNsOpRobin[] = new long[RUNS];
    private static long putPlusGetNsOpRobin[] = new long[RUNS];

    private enum DatasetType {
        SEQUENTIAL,
        RANDOM_PERMUTED,
        COLLISION_HEAVY
    }

    public static void main(String[] args) {
        runDatasetBenchmark(DatasetType.SEQUENTIAL);
        runDatasetBenchmark(DatasetType.RANDOM_PERMUTED);
        runDatasetBenchmark(DatasetType.COLLISION_HEAVY);
    }

    private static void runDatasetBenchmark(DatasetType datasetType) {
        int[] hitKeys = createHitKeys(ITERATIONS, datasetType);
        int[] missKeys = createMissKeys(ITERATIONS, datasetType);

        resetTimingArrays();
        runWarmupPhase(hitKeys, missKeys);

        System.out.printf("Benchmarking dataset: %s (alternating run order)...%n", datasetType);
        runBenchmarksAlternating(hitKeys, missKeys);

        double putStd = getMedianTimingPerPhase(putNsOpStd) / (double) ITERATIONS;
        double getHitStd = getMedianTimingPerPhase(getHitNsOpStd) / (double) ITERATIONS;
        double getMissStd = getMedianTimingPerPhase(getMissNsOpStd) / (double) ITERATIONS;
        double removeStd = getMedianTimingPerPhase(removeNsOpStd) / (double) ITERATIONS;
        double putGetStd = getMedianTimingPerPhase(putPlusGetNsOpStd) / (double) ITERATIONS;

        double putRobin = getMedianTimingPerPhase(putNsOpRobin) / (double) ITERATIONS;
        double getHitRobin = getMedianTimingPerPhase(getHitNsOpRobin) / (double) ITERATIONS;
        double getMissRobin = getMedianTimingPerPhase(getMissNsOpRobin) / (double) ITERATIONS;
        double removeRobin = getMedianTimingPerPhase(removeNsOpRobin) / (double) ITERATIONS;
        double putGetRobin = getMedianTimingPerPhase(putPlusGetNsOpRobin) / (double) ITERATIONS;

        printDatasetTable(datasetType, putStd, putRobin, getHitStd, getHitRobin, getMissStd, getMissRobin, removeStd,
            removeRobin, putGetStd, putGetRobin);
        printDatasetMeaning(datasetType, putStd, putRobin, getHitStd, getHitRobin, getMissStd, getMissRobin, removeStd,
            removeRobin, putGetStd, putGetRobin);
    }

    private static void runBenchmarksAlternating(int[] hitKeys, int[] missKeys) {
        for (int i = 0; i < RUNS; i++) {
            if (i % 2 == 0) {
                System.out.printf("Run %d order: Standard -> RobinHood%n", i + 1);
                runStandardBenchmarkIteration(i, hitKeys, missKeys);
                runRobinBenchmarkIteration(i, hitKeys, missKeys);
            } else {
                System.out.printf("Run %d order: RobinHood -> Standard%n", i + 1);
                runRobinBenchmarkIteration(i, hitKeys, missKeys);
                runStandardBenchmarkIteration(i, hitKeys, missKeys);
            }
        }
    }

    public static void runWarmupPhase(int[] fullHitKeys, int[] fullMissKeys) {
        int[] hitKeys = Arrays.copyOf(fullHitKeys, WARMUP_ITERATIONS);
        int[] missKeys = Arrays.copyOf(fullMissKeys, WARMUP_ITERATIONS);

        System.out.println("Warmup phase...");
        for (int round = 0; round < WARMUP_ROUNDS; round++) {
            warmupStandardHashMap(hitKeys, missKeys);
            warmupRobinHoodHashMap(hitKeys, missKeys);
        }
    }

    private static void warmupStandardHashMap(int[] hitKeys, int[] missKeys) {
        StandardHashMap<Integer, Integer> map = new StandardHashMap<>();

        // Insert hit keys
        for (int key : hitKeys) {
            map.put(key, key);
        }

        // Access hit keys
        for (int key : hitKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }

        // Access miss keys
        for (int key : missKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }

        // Remove hit keys
        for (int key : hitKeys) {
            Integer removed = map.remove(key);
            if (removed != null) {
                warmupSink += removed;
            }
        }
    }

    private static void warmupRobinHoodHashMap(int[] hitKeys, int[] missKeys) {
        RobinHoodHashMap<Integer, Integer> map = new RobinHoodHashMap<>();

        // Insert hit keys
        for (int key : hitKeys) {
            map.put(key, key);
        }

        // Access hit keys
        for (int key : hitKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }

        // Access miss keys
        for (int key : missKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }

        // Remove hit keys
        for (int key : hitKeys) {
            Integer removed = map.remove(key);
            if (removed != null) {
                warmupSink += removed;
            }
        }
    }

    public static void runStandardHashMapBenchmark(int iterations) {

        // phase wise benmarking and running each phase for 10 iterartions and giving
        // the median time taken for each phase
        for (int i = 0; i < RUNS; i++) {
            int[] hitKeys = createHitKeys(iterations, DatasetType.SEQUENTIAL);
            int[] missKeys = createMissKeys(iterations, DatasetType.SEQUENTIAL);
            runStandardBenchmarkIteration(i, hitKeys, missKeys);
        }

    }

    public static void runRobinHoodHashMapBenchmark(int iterations) {

        // phase wise benmarking and running each phase for 10 iterartions and giving
        // the median time taken for each phase

        for (int i = 0; i < RUNS; i++) {
            int[] hitKeys = createHitKeys(iterations, DatasetType.SEQUENTIAL);
            int[] missKeys = createMissKeys(iterations, DatasetType.SEQUENTIAL);
            runRobinBenchmarkIteration(i, hitKeys, missKeys);
        }
    }

    private static void runStandardBenchmarkIteration(int runIndex, int[] hitKeys, int[] missKeys) {
        putNsOpStd[runIndex] = runPutPhase(new StandardHashMap<>(), hitKeys);
        getHitNsOpStd[runIndex] = runGetHitPhase(new StandardHashMap<>(), hitKeys);
        getMissNsOpStd[runIndex] = runGetMissPhase(new StandardHashMap<>(), hitKeys, missKeys);
        removeNsOpStd[runIndex] = runRemovePhase(new StandardHashMap<>(), hitKeys);
        putPlusGetNsOpStd[runIndex] = runPutPlusGetPhase(new StandardHashMap<>(), hitKeys);
    }

    private static void runRobinBenchmarkIteration(int runIndex, int[] hitKeys, int[] missKeys) {
        putNsOpRobin[runIndex] = runPutPhase(new RobinHoodHashMap<>(), hitKeys);
        getHitNsOpRobin[runIndex] = runGetHitPhase(new RobinHoodHashMap<>(), hitKeys);
        getMissNsOpRobin[runIndex] = runGetMissPhase(new RobinHoodHashMap<>(), hitKeys, missKeys);
        removeNsOpRobin[runIndex] = runRemovePhase(new RobinHoodHashMap<>(), hitKeys);
        putPlusGetNsOpRobin[runIndex] = runPutPlusGetPhase(new RobinHoodHashMap<>(), hitKeys);
    }

    private static long runPutPhase(StandardHashMap<Integer, Integer> map, int[] hitKeys) {
        long start = System.nanoTime();
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runPutPhase(RobinHoodHashMap<Integer, Integer> map, int[] hitKeys) {
        long start = System.nanoTime();
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runGetHitPhase(StandardHashMap<Integer, Integer> map, int[] hitKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : hitKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runGetHitPhase(RobinHoodHashMap<Integer, Integer> map, int[] hitKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : hitKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runGetMissPhase(StandardHashMap<Integer, Integer> map, int[] hitKeys, int[] missKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : missKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runGetMissPhase(RobinHoodHashMap<Integer, Integer> map, int[] hitKeys, int[] missKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : missKeys) {
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runRemovePhase(StandardHashMap<Integer, Integer> map, int[] hitKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : hitKeys) {
            Integer removed = map.remove(key);
            if (removed != null) {
                warmupSink += removed;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runRemovePhase(RobinHoodHashMap<Integer, Integer> map, int[] hitKeys) {
        for (int key : hitKeys) {
            map.put(key, key);
        }
        long start = System.nanoTime();
        for (int key : hitKeys) {
            Integer removed = map.remove(key);
            if (removed != null) {
                warmupSink += removed;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runPutPlusGetPhase(StandardHashMap<Integer, Integer> map, int[] hitKeys) {
        long start = System.nanoTime();
        for (int key : hitKeys) {
            map.put(key, key);
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long runPutPlusGetPhase(RobinHoodHashMap<Integer, Integer> map, int[] hitKeys) {
        long start = System.nanoTime();
        for (int key : hitKeys) {
            map.put(key, key);
            Integer value = map.get(key);
            if (value != null) {
                warmupSink += value;
            }
        }
        long end = System.nanoTime();
        return end - start;
    }

    private static long getMedianTimingPerPhase(long[] times) {
        if (times == null || times.length == 0) {
            throw new IllegalArgumentException("Times array must not be null or empty");
        }

        long[] sorted = Arrays.copyOf(times, times.length);
        Arrays.sort(sorted);

        int mid = sorted.length / 2;
        if (sorted.length % 2 == 0) {
            return (sorted[mid - 1] + sorted[mid]) / 2;
        }
        return sorted[mid];
    }

    private static void resetTimingArrays() {
        Arrays.fill(putNsOpStd, 0L);
        Arrays.fill(getHitNsOpStd, 0L);
        Arrays.fill(getMissNsOpStd, 0L);
        Arrays.fill(removeNsOpStd, 0L);
        Arrays.fill(putPlusGetNsOpStd, 0L);

        Arrays.fill(putNsOpRobin, 0L);
        Arrays.fill(getHitNsOpRobin, 0L);
        Arrays.fill(getMissNsOpRobin, 0L);
        Arrays.fill(removeNsOpRobin, 0L);
        Arrays.fill(putPlusGetNsOpRobin, 0L);
    }

    private static int[] createHitKeys(int size, DatasetType datasetType) {
        int[] keys = new int[size];
        switch (datasetType) {
            case SEQUENTIAL:
                for (int i = 0; i < size; i++) {
                    keys[i] = i;
                }
                break;
            case RANDOM_PERMUTED:
                for (int i = 0; i < size; i++) {
                    keys[i] = i;
                }
                shuffleWithSeed(keys, 42L);
                break;
            case COLLISION_HEAVY:
                for (int i = 0; i < size; i++) {
                    keys[i] = i << 4;
                }
                break;
            default:
                throw new IllegalArgumentException("Unsupported dataset type: " + datasetType);
        }
        return keys;
    }

    private static int[] createMissKeys(int size, DatasetType datasetType) {
        int[] keys = new int[size];
        switch (datasetType) {
            case SEQUENTIAL:
                for (int i = 0; i < size; i++) {
                    keys[i] = i + size;
                }
                break;
            case RANDOM_PERMUTED:
                for (int i = 0; i < size; i++) {
                    keys[i] = i + size;
                }
                shuffleWithSeed(keys, 99L);
                break;
            case COLLISION_HEAVY:
                for (int i = 0; i < size; i++) {
                    keys[i] = (i + size) << 4;
                }
                break;
            default:
                throw new IllegalArgumentException("Unsupported dataset type: " + datasetType);
        }
        return keys;
    }

    private static void shuffleWithSeed(int[] array, long seed) {
        Random random = new Random(seed);
        for (int i = array.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = array[i];
            array[i] = array[j];
            array[j] = tmp;
        }
    }

    private static void printDatasetTable(DatasetType datasetType, double putStd, double putRobin, double getHitStd,
            double getHitRobin, double getMissStd, double getMissRobin, double removeStd, double removeRobin,
            double putGetStd, double putGetRobin) {
        System.out.printf("%n=== %s (median ns/op, lower is better) ===%n", datasetType);
        System.out.println("+------------+-------------+-------------+-----------+---------+");
        System.out.println("| Phase      | Standard    | RobinHood   | Winner    | Delta % |");
        System.out.println("+------------+-------------+-------------+-----------+---------+");
        printRow("Put", putStd, putRobin);
        printRow("Get Hit", getHitStd, getHitRobin);
        printRow("Get Miss", getMissStd, getMissRobin);
        printRow("Remove", removeStd, removeRobin);
        printRow("Put+Get", putGetStd, putGetRobin);
        System.out.println("+------------+-------------+-------------+-----------+---------+");
    }

    private static void printRow(String phase, double standard, double robin) {
        String winner = standard <= robin ? "Standard" : "RobinHood";
        double deltaPct = Math.abs(standard - robin) / Math.max(standard, robin) * 100.0;
        System.out.printf("| %-10s | %11.2f | %11.2f | %-9s | %7.2f |%n", phase, standard, robin, winner, deltaPct);
    }

    private static void printDatasetMeaning(DatasetType datasetType, double putStd, double putRobin, double getHitStd,
            double getHitRobin, double getMissStd, double getMissRobin, double removeStd, double removeRobin,
            double putGetStd, double putGetRobin) {
        int standardWins = 0;
        int robinWins = 0;

        standardWins += putStd <= putRobin ? 1 : 0;
        robinWins += putStd > putRobin ? 1 : 0;

        standardWins += getHitStd <= getHitRobin ? 1 : 0;
        robinWins += getHitStd > getHitRobin ? 1 : 0;

        standardWins += getMissStd <= getMissRobin ? 1 : 0;
        robinWins += getMissStd > getMissRobin ? 1 : 0;

        standardWins += removeStd <= removeRobin ? 1 : 0;
        robinWins += removeStd > removeRobin ? 1 : 0;

        standardWins += putGetStd <= putGetRobin ? 1 : 0;
        robinWins += putGetStd > putGetRobin ? 1 : 0;

        if (standardWins == robinWins) {
            System.out.printf("Interpretation [%s]: balanced results (%d-%d); choose by workload profile.%n%n",
                    datasetType, standardWins, robinWins);
        } else if (standardWins > robinWins) {
            System.out.printf("Interpretation [%s]: Standard leads %d-%d phases, generally better for this dataset.%n%n",
                    datasetType, standardWins, robinWins);
        } else {
            System.out.printf("Interpretation [%s]: RobinHood leads %d-%d phases, generally better for this dataset.%n%n",
                    datasetType, robinWins, standardWins);
        }
    }
}
