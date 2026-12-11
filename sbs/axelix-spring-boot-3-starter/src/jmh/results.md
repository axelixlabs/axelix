# Cache lookup benchmark

This benchmark measures Spring's `Cache.get(Object)` backed by Caffeine. The baseline calls the provider cache
directly; the instrumented case calls the same cache through Axelix's `DefaultEnhancedCache`.

Run all four measurements from the repository root:

```powershell
.\gradlew.bat :sbs:axelix-spring-boot-3-starter:jmh -PjmhArgs=CacheLookupBenchmark
```

JMH reports throughput in operations per second. The throughput change is calculated as
`(with Axelix / without Axelix - 1) × 100`; a negative value means lower throughput with instrumentation.

## Results

Measured on Windows 11 x64 with Corretto OpenJDK 21.0.13. The CPU model is Intel Core i7-14700F.

| **Lookup** | **Without Axelix (ops/s)** | **With Axelix (ops/s)** | **Throughput change (%)** |
| ---------- | -------------------------: | ----------------------: | ------------------------: |
| Hit        | 27,156,712                 | 8,709,656               | -67.9%                    |
| Miss       | 336,887,983                | 16,754,715              | -95.0%                    |
