# HashMap Benchmark: Standard vs Robin Hood

This project compares two custom Java hash map implementations built from scratch:

- `StandardHashMap` (open addressing + linear probing)
- `RobinHoodHashMap` (Robin Hood insertion, backward-shift delete, cached spread hashes)

## Goal

Measure where each strategy performs better under different workload patterns.

## Implementations

### 1) StandardHashMap

- Open addressing with linear probing
- Tombstone-based delete
- Resize on load threshold

### 2) RobinHoodHashMap

- Robin Hood insertion (swap when incoming probe distance is larger)
- Backward-shift deletion (cluster compaction after remove)
- Cached spread hashes per slot to reduce repeated hash recomputation
- Resize + rehash

## Benchmark Suites

## A) General Throughput Benchmark

File: `src/BenchMarks.java`

Workloads:

- `put`
- `get-hit`
- `get-miss`
- `remove`
- `put+get`

Datasets:

- `SEQUENTIAL`
- `RANDOM_PERMUTED`
- `COLLISION_HEAVY`

Method:

- warmup phase
- alternating run order (Standard first / Robin first)
- median `ns/op` reporting

## B) Robin Hood Showcase Benchmark

File: `src/RobinHoodShowcaseBenchmark.java`

Focus:

- lookup-heavy behavior at high occupancy
- miss-heavy query mixes
- latency percentiles and stability

Metrics:

- p50, p95, p99 (per suite)
- mean ± stddev of p50 across full-suite repeats

## Key Findings

## From general mixed workloads (`BenchMarks`)

- Standard linear probing usually wins overall throughput across mixed operation phases.
- Robin Hood can still win selected lookup phases depending on dataset.

## From lookup-heavy high-occupancy workloads (`RobinHoodShowcaseBenchmark`)

- Robin Hood consistently improves `get-miss` and miss-heavy lookup latency.
- Tail behavior (p95/p99) improves in the scenarios Robin Hood is designed for.
- `get-hit` can be mixed; Standard may still win in some occupancy bands.

## Practical Takeaway

Choose by workload:

- **Dense, read/miss-heavy lookup workloads** -> Robin Hood is typically better.
- **Broad mixed throughput workloads (put/get/remove balance)** -> Standard linear probing is often faster end-to-end.

## Run

From project root:

```bash
javac src/StandardHashMap.java src/RobinHoodHashMap.java src/BenchMarks.java src/RobinHoodShowcaseBenchmark.java
```

General benchmark:

```bash
java -cp src BenchMarks
```

Showcase benchmark:

```bash
java -cp src RobinHoodShowcaseBenchmark
```

## Notes

- Small run-to-run variation is normal for JVM microbenchmarks.
- Compare trends and percentile behavior, not single-run absolute values.
- For publication-grade benchmarking, migrate the same workloads to JMH.
