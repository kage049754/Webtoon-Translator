# IRISORA — Invariant Register and Counterexample Audit

Last updated: 2026-12-22

## Scope and proof standard

This register covers the deterministic policy layer, archive/folder import boundaries, translation text handling, resource lifetime rules, and the hottest overlay rendering path. Proofs below are code-level proof sketches with explicit preconditions, backed by deterministic generated tests. They are not machine-checked theorem proofs. Android framework, ML Kit, document-provider, and device behavior require integration or physical-device evidence and are not declared formally proven.

Generated tests use fixed seeds so a failure is reproducible. The suite intentionally avoids a new property-testing dependency in the Android app.

## Invariant register

| Area | Invariant | Preconditions | Evidence / argument | Verification |
|---|---|---|---|---|
| Image decode sampling | Sampling factor is a positive power of two; sampled width, height, and pixel count stay within configured limits; no smaller power-of-two factor would satisfy all limits. | Positive source dimensions. | The policy doubles the sample until every configured bound is satisfied; the previous power is checked by generated tests. | 4,000 generated dimension pairs in `GeneratedPolicyInvariantTest`. |
| OCR coordinate restore | Restored OCR bounds stay inside source dimensions and conservatively enclose the target rectangle projected into source coordinates. | Positive source and target dimensions. | Floor left/top and ceil right/bottom; monotonic projection plus outward rounding preserves enclosure; clamping preserves source bounds. | 3,000 generated mappings in `GeneratedPolicyInvariantTest`, plus targeted fractional-edge tests. |
| OCR tiling | Tiles are non-empty, bounded by max edge and source dimensions, cover each axis without gaps, overlap according to stride, and never allocate more than 4,096 tiles. | Positive dimensions/max edge; (0 \le overlap < maxEdge). | (stride=maxEdge-overlap>0). A next start is emitted only while remaining length exceeds maxEdge; then (0<stride\le maxEdge<remaining), so starts progress and remain below length. End is (start+min(maxEdge,length-start)\le length). The tile-count product is computed as Long and rejected before coordinate-list allocation. | 300 generated grids, explosive-overlap rejection, and near-Int.MAX_VALUE regression test. |
| Reading order | Every input item appears exactly once; clean non-overlapping rows sort top-to-bottom and each row sorts left-to-right or right-to-left as selected. | OCR boxes use ordered vertical bounds; row grouping remains a heuristic for overlapping boxes. | Sorting only permutes items; row grouping selects one existing row or creates one; flattening emits each item once. Center and overlap arithmetic now use Double/Long to avoid Int overflow. | Generated permutation and clean-row tests plus large-coordinate overflow regression. |
| Duplicate OCR selection | Selection returns one of the two original strings; target-script evidence wins over Latin noise; otherwise confidence margin and compact length determine the tie-break. | Candidate strings and confidence values are supplied by recognizers. | The policy returns only `first.text` or `second.text`; generated Latin-vs-target cases verify script preference. | 1,000 generated target-script comparisons and existing threshold/tie tests. |
| UTF-8 request chunking | Each output chunk fits the byte budget; valid Unicode code points are not split; non-whitespace content is preserved. | Valid Unicode input; maxBytes at least the largest code point's UTF-8 width. Boundary whitespace may be trimmed between chunks by contract. | Chunks are measured by code-point UTF-8 width; oversized runs split only at `codePointAt` boundaries. | 1,000 generated mixed Latin/CJK/emoji/whitespace strings plus focused tests. |
| HTTP response bound | A response of at most maxBytes is decoded; the first byte beyond maxBytes causes a bounded failure before further accumulation. | Positive maxBytes; stream obeys InputStream contract. | Before each write, the reader checks `totalBytes > maxBytes - count`; the accumulator never accepts bytes beyond the cap. | Existing exact-boundary and oversize tests; randomized expansion remains planned. |
| Overlay replacement geometry | For finite, ordered source/neighbor boxes inside a valid view and non-negative gap, a patch contains the source OCR box, stays in the view, and avoids separated neighbors, including diagonal neighbors. | Inputs are valid in-view rectangles; overlapping source/neighbor boxes cannot be separated without shrinking original OCR bounds. | Growth is clamped to the view; each neighbor constrains every side on which it is already separated from the source; final min/max preserves the source box. | 3,000 generated collision cases plus diagonal-neighbor regression. |
| Capture geometry | Crop width/height never exceed either source dimensions or the configured display geometry; invalid geometry is rejected. | Positive source dimensions and valid geometry for a meaningful crop. | Each crop dimension is the minimum of the two bounds; validity requires positive width, height, and density. | 2,000 generated geometry cases. |
| Natural folder ordering | Comparator is antisymmetric and transitive; sorting is idempotent; directories precede files. | Strings are compared using the policy's case-folded natural-number semantics. | Numeric runs compare significant digit length, digits, then run length; character runs compare case-folded characters; equal prefixes fall back to remaining length. | Generated comparator triples and repeated-sort checks. |
| Resource retirement | A resource closes exactly once, immediately if unleased or after the final active lease if retired while in use; a retired resource cannot be reacquired. | Calls obey acquire/release ownership and do not release a missing lease. | Active lease counts are identity-keyed; retirement defers closure while count > 0; final release removes the retired marker and closes once. | Existing lifecycle tests plus generated acquire/retire/release sequences. |
| Archive indexing and page reads | Every entry is counted against archive/entry/total limits; only extension+signature-matching images are indexed; selected pages are revalidated by ordinal, name, format, size, and signature. Page bytes are not extracted to disk. | The same archive bytes are supplied for indexing and reading; stream provider is readable. | Index stores page metadata only; readPage reopens the stream, drains skipped entries under the same limits, and accumulates only the selected page. | Limit, signature, duplicate-name, mutation, cancellation tests plus 40 generated page round-trips. |
| Zero-retention | Comic images, OCR text, translated text, and page metadata must not enter persistent app storage, logs, history, gallery, backup, or cloud paths by default. | Static source inspection plus runtime/provider testing. | The CI guard rejects known persistence APIs and checks reviewed settings keys. This is a regression detector, not a proof about every Android SDK/provider side effect. | CI zero-retention source guard; Android process-death, provider, and physical-device checks remain open. |

## Counterexamples found and repaired

### 1. OCR tile coordinate integer overflow

**Counterexample:** `width = Int.MAX_VALUE`, `maxEdge = 1_500_000_000`, `overlap = 1`. The second tile starts at 1,499,999,999. Computing `start + maxEdge` in Int overflows negative. The old loop can then keep advancing through negative values and produce invalid tile bounds or fail to terminate.

**Repair:** Compare `length - start <= maxEdge` instead of adding two Int values. Compute each end as `start + min(maxEdge, length - start)`. The difference is positive and the sum is bounded by length.

### 2. Reading-order center integer overflow

**Counterexample:** a valid high-coordinate row with `top = Int.MAX_VALUE - 100` and `bottom = Int.MAX_VALUE - 50`. The old `top + bottom` overflows negative, so a row near the end of the coordinate space can sort before a row near the origin.

**Repair:** Compute the center from Double-converted operands. Overlap and height differences use Long arithmetic before conversion to a ratio.

### 3. Unbounded OCR tile-grid allocation

**Counterexample:** large dimensions with overlap one pixel smaller than maxEdge produce a stride of one and millions of coordinate objects. The first generated property run exhausted the CI runner heap in `generatedOcrTileGridsCoverEveryAxisWithoutGaps`.

**Repair:** Estimate each axis count using Long arithmetic, multiply counts as Long, and reject grids above `MAX_TILE_COUNT = 4,096` before allocating. The follow-up validation passed.

### 4. Diagonal overlay patch collision

**Counterexample:** source and neighbor OCR boxes do not overlap on either axis, but expanding the source patch independently in both dimensions can cover a diagonal neighbor.

**Repair:** Constrain all four sides for every neighbor that is already separated from the source on that side. Generated tests assert no patch/neighbor intersection for separated boxes while preserving the original OCR box.

## Measured performance changes — no fabricated 100× claim

- Overlay replacement geometry is now computed when OCR items or view dimensions change, rather than rebuilding each item's neighbor list during every Canvas frame. The draw path is linear in item count; geometry recomputation remains quadratic in item count and occurs on state/size changes. This removes repeated per-frame (O(n^2)) transient allocations, but the exact speedup requires device benchmarks.
- Whitespace normalization patterns are compiled once and reused in OCR selection and overlay text wrapping, rather than constructing a regex on every hot-path call.
- OCR tile grids are rejected before allocation when they exceed 4,096 tiles, preventing pathological overlap settings from exhausting heap.
- The overlay patch policy now handles diagonal neighbors, not only same-row/same-column collisions.

No benchmark currently proves a 100× end-to-end translation improvement. Required measurements: cold/warm OCR latency, translation latency by provider, Canvas frame time, peak Java/native memory, and battery on a representative low-end physical device and Android 14 emulator.

## Deletion audit

No arbitrary 50% deletion was performed. Removing half the code by line count is not a correctness criterion. The existing project status records a prior evidence-based removal of 134 lines of unused live-scan/frame-signature code and an unused translation-result cache. Further deletion requires call-site/resource reachability evidence, build/test verification, and review of reflection/manifest/Compose/Android lifecycle entry points. Dead-code candidates will be listed with evidence before removal.

## Remaining proof obligations

- Android SAF providers may block, omit metadata, or behave differently across OEMs; coroutine cancellation and provider cancellation need physical-device checks.
- ML Kit task completion, native resource release, and recognizer close races need lifecycle instrumentation and low-memory device testing.
- Compose image decode/render leases and page-session cleanup need stress tests and physical-device memory profiling.
- Zero-retention source scanning cannot prove the behavior of framework/provider internals or online provider retention.
- OCR accuracy, text layout, accessibility/TalkBack, and translation latency require real comic fixtures and device measurements.



## Source/test inventory cross-check

At head `d39e26cb9bef6c405f866b9e2deba73e15b4f113`, the repository tree contains 67 production files (372,369 bytes) and 51 JVM/instrumentation test files (137,571 bytes). The initial policy-like inventory contains 40 entries: 37 deterministic policy/gate/reader/resource modules have a matching focused test file; the three Android-bound importers (`ComicArchiveSessionImporter`, `ImageSessionImporter`, `LocalFolderSessionImporter`) need provider/bitmap lifecycle instrumentation rather than pretending a JVM policy test proves their framework behavior.

The count is a snapshot, not a quality score. Test-file existence does not prove every branch or concurrency interleaving is covered; the remaining proof obligations above stay open.


## Overlay neighbor-index proof and allocation bound

For a source box (b), the reference scan applies four independent constraints:

- left: maximum `neighbor.right + gap` among boxes with `neighbor.right <= b.left`;
- right: minimum `neighbor.left - gap` among boxes with `neighbor.left >= b.right`;
- top: maximum `neighbor.bottom + gap` among boxes with `neighbor.bottom <= b.top`;
- bottom: minimum `neighbor.top - gap` among boxes with `neighbor.top >= b.bottom`.

Each result depends only on one extremal edge. Sorting all boxes by right, left, bottom, and top once, then binary-searching those four indexes for each source box, yields exactly the same four extrema as scanning every neighbor. The source index is excluded from a boundary candidate so degenerate rectangles retain the reference behavior. This is an exact algorithmic equivalence for finite, ordered rectangle coordinates; generated tests compare outputs directly against the retained reference scan.

- Previous recomputation: O(n²) neighbor scans plus O(n²) temporary neighbor objects per update.
- Indexed recomputation: O(n log n) sorting/search plus O(n) bounds/result objects.
- Canvas redraw remains O(n), and does not recompute geometry.
- 300 seeded generated lists verify exact equality with the reference scan; a 2,000-box case checks bounded output and source containment.

This is a complexity improvement, not a measured 100× runtime claim. Device frame-time and allocation benchmarks remain required.


## Bitmap ownership under orientation-allocation failure

The importer decodes a source bitmap before applying EXIF orientation. If `Bitmap.createBitmap` throws `OutOfMemoryError`, assignment to the oriented result never completes; the caller previously had no reference to recycle the already-decoded source bitmap. This is a native-memory leak path during the exact condition where memory pressure is highest.

The new `createBitmapWithSourceCleanupOnOutOfMemory` wrapper recycles the source bitmap and rethrows the original error. It is used by both picker-image and archive-page decode paths through the shared orientation helper. Android instrumentation injects an allocation failure and verifies the source bitmap is recycled. This proves the helper's cleanup branch; real device OOM recovery behavior remains platform-dependent.
