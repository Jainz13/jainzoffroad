# Jainz Offroad 0.7

An open-world off-road game for Android: 8 x 8 km island, nine 4x4s from two invented makers, a workshop, hauling, towing and rescue jobs.

The same game is also written in the Blood language, in the folder [blood](blood/README.md). That version (0.8-blood-3) has everything 0.7 has and installs beside it as its own app.

## Install
Copy `JainzOffroad-0.7.apk` to the phone and open it. Allow installs from that app when Android asks. Needs Android 8 or newer.
A later version installs over an older one only if it is signed with the same key. The key is private and is not in the GitHub repository, so an app built there is for testing.

If the game ever stops by itself, the next start shows the error with a Copy report button and a Safe start.

## Changes
- **0.6, your own car**: the Yamaneko, a long white seven-seater that comes first in the garage. Every vehicle remembers its own paint. Tap the number plate in the garage to change its text (8 letters and digits).
  Its driving numbers are public figures for a 2016 3.8 petrol SUV of this size: power, pull, weight, measures, tank, tyres, 0 to 100 km/h and top speed from auto-data.net, gear ratios from australiancar.reviews. Its shape is our own.
- **0.7**: 12 new settlements, 64 places in all: Bridge town with a main street and a square, a village on stilts in the marsh, one below the pass, one by a well in the dunes, an orchard village, a sawyers' hamlet, two farms, a fuel stop, a winter inn, a campsite and a quay. 29 new buildings with porches, chimneys, signs and lit windows, and yards with benches, hedges, wells and washing lines. New pictures for earth, mud, rock, sand, grass, tarmac and gravel, twelve kinds of walls and roofs, bark and leaves. Auto drive no longer takes a way up a bank and stops at the edge of a tight hairpin.
- **0.6.1**: grass stands up to 158 m ahead and grows in from nothing, no longer all at once 30 m in front of the car. Trees, rocks, poles and buildings fade by size too. Four wheels beside the speed show which tyres are driven, grip, slip, spin, lock or hang in the air (Menu, Driving, Wheel display). Fixed: the game stopped when it had to draw Highway fuel, Drill site or South fuel.
- **0.6**: Yamaneko, a long seven-seat Jitsubishi of our own design, tuned to the public figures of a 2016 3.8 petrol SUV. 150 km of roads with a highway, street lights, power lines and guard rails, 52 places, 17 more kinds of plants. 14 heavy missions up to 4.5 t. PS5 and Xbox controllers with vibration and an experimental link for stiff triggers over Bluetooth. Start and respawn points, 30, 60 or 120 frames a second, 16:9 and external screens, new light and dust.
- **0.5.1**: much more grip on every surface, with help that keeps wheels from locking and spinning (menu, on from the start). Steep slopes ask for low range. Brake and reverse share one pedal. Trailers ride heavy and calm. Snow and dry mud come off the car.
- **0.5**: two invented car makers, Joyota and Jitsubishi, each with a badge, a slogan and its own way of driving. New texts in the garage, workshop and jobs. Older saves keep their vehicles, parts and money.
- **0.4**: more vehicles to buy, windows you can see through with seats inside, a workshop with parts to buy, easier towing, steadier speed, a mini map with a waypoint, tilt steering, cruise control and auto drive.
- **0.3**: weather (clear, mist, storm, or changing by itself), rain and wet ground with puddles, storm sky with lightning and thunder, valley mist, snowstorms in the snow regions, fuller woods with young trees and bushes, bark relief, worn paint and rust. Rain takes some grip away.
- **0.2**: fixes the crash at opening in 0.1. The library's Java lambdas were packed in a form Android can't run; `tools/Desugar.java` now converts them. Adds an error screen, a start-up log, a safe start, and effects that switch themselves off if a phone refuses them.
- **0.1**: first version. It stopped at opening.

## What is in it
- **Map**: snowy forest and frozen lake, mountains to about 350 m, marsh, farmland, dunes and canyon, 47 km of roads (sealed, gravel, trails), 15 places. It loads in 128 m pieces around the player.
- **Scale**: real distances are halved. It is one number, `SCALE = .5` in `tools/bake_world.py`.
- **Joyota** (rice ball badge, "Dull for decades. Still running."): Kumado (long SUV), Ganseki (work wagon), Omoni (heavy flatbed), Taiju (three-row wagon). Softer, more pull at low revs, about 15% more fuel, a quarter less damage.
- **Jitsubishi** (frog badge, "Confidence fitted as standard."): Takibi (double-cab pickup), Mameko (small 4x4), Kogarashi (short three-door), Hidamari (comfortable five-door), Yamaneko (the player's own long seven-seater). Revs higher, steers faster, stiffer, stronger brakes, dents a little easier.
- **Vehicles**: Kumado, Takibi and Mameko are yours from the start. The others cost money you earn from jobs. The makers are a joke and have nothing to do with any real company; all vehicles are own designs with invented names, and everything about the makers is in `Makers.java`. The windows are see-through and there are seats inside.
- **Workshop**: open it in a garage. Better tyres, raised suspension, stronger winch, snorkel, engine, bigger fuel tank and underbody guard. Tap once to see the price, tap again to buy. The money is only the pay from jobs in the game.
- **Jobs**: haul goods (on board or on a trailer), pull stuck cars and lorries to the road, tow broken-down cars to a garage, bring in lost trailers.
- **Driving**: sinking, ruts, wheelspin, 2H/4H/4L, diff locks, winch, water, damage, fuel.
- **Towing**: the trailer has its own brakes, the wheels lose less pull in soft ground, and routes with a trailer stay off the marsh trails.
- **Mini map**: at the left of the driving screen. Tap a place on the big map to set a waypoint and follow the line to it.
- **Cruise control and auto drive**: Cruise holds your speed. Auto drives along the road to your waypoint or job. The brake ends either one, and any steering or pedal ends Auto.
- **Settings**: Low, Medium, High; weather; dusk, night, day; steering by wheel, arrows or tilting the phone.

## The 12 effects
| Effect | State |
|---|---|
| Procedural noise snow, normal-mapped tyre tracks, roughness, soft shadows, particles, headlight beams, colour grade | in, at every quality level |
| Ambient occlusion | baked under trees everywhere, extra screen effect on High |
| Evening sky lighting | in, from a sky the game computes itself, not a photographed HDRI |
| Lake mirror | in on Medium and High, frozen lake only |
| Glowing snow (subsurface scattering) | a cheaper approximation |
| Motion blur | in on Medium and High; speed lines at the screen edges |

## The six added in 0.3
| Effect | State |
|---|---|
| Fuller instanced forest | in: about twice the trees, plus undergrowth |
| Material detail | bark, mud, worn paint, rust, tyre rubber. Seats and a dashboard behind see-through windows |
| Storm sky | in, computed by the game, lights the whole scene |
| Rain and wet ground | in: drops, ripples, puddles, darker and shinier ground |
| Valley mist | in: lies low between the trees, glows in the headlights |
| Colour grade | in: a colder one for storms, beside the dusk one |

## Tested, and not
On a PC with a software renderer: every shader checked against the OpenGL ES 3 rules, all regions, all buttons, closing and reopening mid-job, and all four job types driven to the end.
`.github/workflows/android.yml` installs each build on an Android emulator, where it opens the workshop and drives one of the newer vehicles through every region by itself.
Frame rate, heat, sound and touch feel are only known once it runs on a real phone.

## Build
Ubuntu packages: openjdk-21-jdk aapt dalvik-exchange zipalign apksigner android-sdk-platform-23 dexdump.
`./build_android.sh` fetches the libraries from Maven Central and builds the APK into `dist`.
Desktop pictures: `./get_libs.sh desktop`, `./build_desk.sh`, then `./shot.sh secs=1 out=/tmp/a`. Whole jobs without graphics: `test/JobTest.java`. Speed at three fixed places: `./bench.sh q=0,1,2`. What each workshop part does: `test/UpgradeTest.java`.
Data is made by `tools/bake_world.py`, `tools/make_models.py` (needs bpy) and `tools/make_textures.py`.

## Speed
Frames are shown at an even 60 a second while driving, and fewer in menus or when the phone gets hot. When 60 can't be held, the game draws fewer pixels first. How this feels on a real phone is not measured yet.

## Parts by others
- libGDX 1.14.2, Apache License 2.0
- Barlow Condensed lettering, SIL Open Font License (`tools/Barlow-OFL.txt`)

Map, models, textures, plants and sounds are generated by the code in this folder.
