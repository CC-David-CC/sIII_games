# Harbor rendering on the SPH-L710

Both APKs use the same GLES 2.0 scene. The screen is a native portrait
720 × 1280 depth-tested SurfaceView plus a native Android control overlay.
The scene keeps metric world positions through projection. The street survey
and the car narrow phase provide the positions used by the inspection modes.
No model files, streamed city or pretrained splat dataset are required.

## Geometry and light

Each cell of the static 90 m grid has an axis-aligned bound computed from
actual vertices. Horizontal clip tests reject a batch only when even the
nearest bound lies outside one side of the camera. The clipping test includes
the tallest tank and stage scenery. A long road can extend beyond the cell
that owns it. Its full bounds remain in the test. The 530 m far plane is
well beyond the stopping distances. The GL thread creates immutable vertex,
triangle and edge buffers at context creation. The same indexed quads draw
the contact shape in Road test and supply explicit outlines for Wireframe.
Wireframe performs an offset depth prepass before the edge pass. X-ray
disables depth only for the edges.

[Pose.java](../app/src/main/java/com/ksu/phonegames/game42/Pose.java)
blends the last and current fixed steps, including the shortest yaw arc.
Wheel locations follow suspension travel. Nearby cars use rotating wheels,
lamp panels and glass details. Distant traffic keeps the body and lamp
silhouette. The contact patch follows the sampled wheel planes. The swept
display connects last and current corners. A separate, translucent ghost
batch never writes depth. Diagnostic tint, normals and candidate outlines
use the actual active objects. Some cosmetic elements, including antennae,
lamp flares, raised gantry arms and the top of the water tower, have no
collision volume. Ground-level supports come from World.

[Halo.kt](../app/src/main/java/com/ksu/phonegames/game42/Halo.kt)
adds bounded, depth-tested elliptical Gaussian kernels. Each has a world
center and two radii. The fragment shader evaluates exp(−4.5 r²) across
a pair of triangles, bounded to three standard deviations on each axis.
Brake, running and head lights follow the car. Two kernels mark the active
gate. Small dust puffs depend on wheel slip, ground and speed. The bounded
buffer supports 96 kernels. Additive blending avoids a depth-sorting pass.
Wireframe, Road test and Collision keep the transparent effects off.

This is a selective use of Gaussian splats. The road and car surfaces remain
opaque meshes. A full scene trained from calibrated views would require a
different asset pipeline, many overlapping kernels and visibility sorting.
We have no full-scene splat throughput measurement for this phone.

## Reproduction

Use [DRIVER.md](DRIVER.md) and [README.md](README.md). The named development
profiles live under [evidence/render](../evidence/render/). Each trace has its
own APK hash, build revision and dirty flag. The short profiles use a five
second lead-in and the same first minute of the workload with all eight
drivers. These cover the initial tower drive. The full qualification clock
instead starts two minutes later at the waterfront. Menus and development
screenshots are excluded from throughput measurements.

| Profile | Surface | Change | Display FPS | p95 / p99 ms | Longest ms |
| --- | --- | --- | ---: | ---: | ---: |
| [Static buffers](../evidence/render/vbo/summary.json) | 720 × 1280 | Early High Road | 30.23 | 49.75 / 66.23 | 68.82 |
| [Fill test](../evidence/render/small/summary.json) | 432 × 768 | 47 s, system SurfaceView scaling, native HUD | 30.23 | 49.72 / 66.08 | 66.60 |
| [Geometry](../evidence/render/geometry/perf/summary.json) | 720 × 1280 | Cutaway bridge, tinted buildings, silhouettes and haze | 30.20 | 49.69 / 65.62 | 66.29 |
| [Light](../evidence/render/light/perf/summary.json) | 720 × 1280 | Warm sky, signs, selective splats | 30.22 | 49.66 / 50.05 | 66.38 |
| [Trim](../evidence/render/trim/perf/summary.json) | 720 × 1280 | Vehicle trim, projected shadows, 42 ms presentation offset | 30.20 | 49.69 / 49.87 | 66.11 |

The first two development traces have incomplete warmup evidence. They
support a fill comparison only. Downscaling lost edge definition without
materially improving the tails. The actual filter selected by the compositor
was unavailable. Retained native resolution. The trim experiment isolated a
problem with the shorter presentation offset. It saw 392 intervals over 40 ms
compared with 151 on Light. The next experiment moved the presentation
request later and batched the animated geometry into contiguous writes.

[Asphalt](../evidence/render/asphalt/perf/summary.json) added mipmapped
pavement and streaming geometry with a 56 ms presentation request. On the
same route it averaged 30.20 displayed FPS with a 28-frame minimum sliding
second. The p95 CPU cost was 17.0 ms. It had 309 gaps over 40 ms, so the
default requests the 53 ms offset from Light. The van shots here deliberately
use the saved vehicle from the touch tour. Native-resolution compact
comparisons are captured separately from timing.

## Check the long trace

```sh
python3 tests/perf/analyze.py build/qualification/perf
python3 tests/perf/coverage.py build/qualification/perf > build/coverage.json
python3 tests/perf/analyze.py build/qualification/perf --seconds 300 --report build/early
python3 tests/perf/analyze.py build/qualification/perf --seconds 300 --offset 600 --report build/late
```

The independent coverage check partitions the 900 measured seconds by device
clock. It compares boundaries to the host rehearsal and checks route locations,
decks, speed and control/contact flags from the phone. The phone flags identify
peer and wall contacts. The [host telemetry](../evidence/workload-host.csv)
also records contact orientation to distinguish sideswipes. A coverage result
does not imply that presentation pacing passed. The raw timestamps and flags
are preserved in the compressed log and ring files.


## Collection pass

Both harbor games use the same static ferries and water glints, facade windows and awnings, bridge marker lamps, sky and car bodies. The compact's two roof stripes follow the tilted body frame. Driving in free mode reads the road name and material from a supported wheel. The bridge and quay beneath it use different labels. The host ShowcaseTest builds each detail and sign inside the spare chunk capacity, validates finite vertex positions and index ranges and measures both sky palettes. Old profile tables describe the earlier scene. See the collection run for the new artwork.

### Distant windows

From the garage, look along the sides of the sheds as you steer toward the bridge.
The previous version layered glass 35 mm outside the wall and added projecting
thin mullions. Grazing camera angles could reduce these to alternating bright
and dark slivers. Games 42 and 43 now draw each large wall once. A 20 m by 12 m
repeating pattern uses the three spare channels of the same 128 by 128 grain
texture. Filtered mip levels average the glass, trim and lit panes as they shrink.
Road grain still reads the red channel. Storey height and orientation are encoded
per face. The untextured road test, collision geometry and car roof remain unchanged.

Run `python3 check_models.py 42 43 -v` from the collection. ShowcaseTest rejects
exposed near-wall sheets and checks the orientation tags, wall coverage masks and
return to flat shading on the following object. Compare the same moving view
on the phone before signing off. The host test cannot measure shimmer.

### Signs and painted lines

All nine signs use a single painted layer per side. The letters and border
occupy adjacent rectangles and blend into the sign color as the five-row
lettering shrinks. The SAIL sign previously had separate planes at 60, 71
and 94 mm from the center. ShowcaseTest measures every vertex on both faces.

The finished view projects each stripe's width perpendicular to the road
direction. The fragment shader softens the two edges over a pixel and the
vertex shader fades paint below readable width. This targets distant bays,
bridge dashes and transverse lines seen almost edge-on. The 1,360 source
strips still supply the opaque diagnostic mesh. Both games use the same
static buffer layout and draw the filtered paint in a single depth-tested
pass without writing into the depth buffer. Retest the reversing bays,
the quay approach and the upper and lower roads in motion.
