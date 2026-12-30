# How the Java game is brought over to Blood

Reference: the Java version, `src/com/jainz/offroad/*.java` (0.7), with its data in `assets/`. The aim is the same game, not a new design: same numbers, same shaders, same order of steps. Port function by function and keep the Java comments that explain why.

## Files
`land` (island on file, pure), `world` (window around the player, fine layer), `spec`, `veh` (physics), `frame` (what shaders ask), `view` (picture), `flora` (plants, rocks), `ui` (letters, panels), `play` (driving, camera, controls), `app` (what the phone calls), `glx`/`gl`/`m4`/`v3`/`sys`/`env` (helpers).
The structs and `pub fn` signatures in these files are agreed: others call them. Add fields and functions freely, don't rename or remove. If one must change, say so in your report.

## Blood in short (0.0.28)
- `blood check` in `blood/game` takes 2 s and names every fault at once; run it often. `blood guide language|std|ownership|perf|ffi|traps`, `blood map --sig 'std.f32.*'`, `blood show --docs NAME`. The full reference is in the blood skill's references folder.
- `let` can be changed, no `mut`. Parameters are read-only unless `mut x: T` (call `f(mut x)`, or `x.f()` as a method). One statement per line or `;`-free; no `/* */`; no type aliases; no globals that change.
- Numbers: no mixing, no `as`: `i.to_f32()`, `f.to_i32()` (cuts, traps when out of range; `to_i32_sat` doesn't), `u.to_u64()`. Vec and array places are `u64`. `+ - *` trap on overflow: put `@overflow(wrap)` on hash functions. Java `a >>> b` is a shift on `u32`; Java `&` with negative numbers: go through `u32` or `rem_euclid`. Precedence of `&` `|` `<<` against `+`: use brackets.
- `std.num.min/max/clamp` for whole numbers, `std.f32.min/max/clamp/sin_cos/atan2/hypot/exp/pow/floor/round` for f32. `[0.0; 24]` for arrays, `Vec.filled(n, 0.0)` for big ones. Java's `Math.round(float)` is `floor(x + 0.5)`.
- Options and enums can't be changed in place through a pattern: keep a `Vec` of 0 or 1 and `for s in mut list { .. }`, or a flag beside plain fields.
- Two parts of one struct can be used at once (`f(mut a.x, a.y)`), a method on the whole `mut a` while a view of `a.x` lives can't. Copy small things out first; `std.mem.take(mut a.list)` and put back for big ones.
- Make nothing on the heap in code that runs per frame or per step: arrays on the stack, `Vec`s kept and `.clear()`ed. A string per uniform name (`"uLit[$i]"`) is fine only a few times a frame.
- `needs { gl.Gl }`, `needs { sys.C }` on functions that draw or read; pure code has none. One error type: `fail sys.Stop { what: "..." }`.
- Tests: `test "..." { assert .. }` beside the code, run with `blood test`.
- Doc comments and names in plain English, as in the files there.

## Trying it
`../build_lib.sh desk OUT.so` (about 10 s), `../tools/pack.py ../../assets PACK`, then `../tools/desk.py OUT.so PACK shot.png 1280 576 FRAMES` (picture without a screen) or a small Python script that uses its `Desk` class. Give your own fresh `MESA_SHADER_CACHE_DIR`. For checks of numbers, add `@export("Java_com_jainz_blood_Native_test...")` functions only in a file `probe.blood`.

## Not ported yet
Kept up to date in `TODO.md`.
