# Cache lookup benchmark

This benchmark measures Spring's `Cache.get(Object)` backed by Caffeine. The baseline calls the provider cache
directly; the instrumented case calls the same cache through Axelix's `DefaultEnhancedCache`.

Run from the repository root:

```powershell
.\gradlew.bat :sbs:axelix-spring-boot-3-starter:jmh -PjmhArgs=CacheLookupBenchmark
```

Throughput change (%) = `(with Axelix / without Axelix - 1) × 100`.

## Results

### 1. Windows / Intel Core i7-14700F

Measured on Windows 11 x64 with Corretto OpenJDK 21.0.13. The CPU model is Intel Core i7-14700F.

| **Lookup** | **Without Axelix (ops/s)** | **With Axelix (ops/s)** | **Throughput change (%)** |
| ---------- | -------------------------: | ----------------------: | ------------------------: |
| Hit        | 27,156,712                 | 8,709,656               | -67.9%                    |
| Miss       | 336,887,983                | 16,754,715              | -95.0%                    |

### 2. Linux / AMD Ryzen 7 7730U

Measured on Linux Mint 22.3 x86_64 with BellSoft Liberica OpenJDK 27.0.1.1+5 and an AMD Ryzen 7 7730U.

```bash
./gradlew :sbs:axelix-spring-boot-3-starter:jmh -PjmhArgs=CacheLookupBenchmark
```

| Lookup | Without Axelix (ops/s) | With Axelix (ops/s) | Throughput change (%) |
| ------ | ---------------------: | ------------------: | --------------------: |
| Hit | 24,729,223 | 7,707,829 | -68.8% |
| Miss | 296,917,836 | 11,496,316 | -96.1% |

Allocation per lookup, reported by `gc.alloc.rate.norm`:

| Lookup | Without Axelix (B/op) | With Axelix (B/op) | Additional allocation (B/op) |
| ------ | --------------------: | -----------------: | ---------------------------: |
| Hit | 32.6 | 183.5 | 150.9 |
| Miss | ≈0 | 144.0 | ≈144 |

Results apply to this single-threaded `Cache.get(Object)`
workload with `SimpleMeterRegistry`, rather than overall application performance.
