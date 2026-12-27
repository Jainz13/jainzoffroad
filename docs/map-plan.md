# Map plan

Picture: map.jpg (red is the highway, black sealed, pale gravel, orange trails and side tracks).

The island is 8 x 8 km, in 18 sections. Every section has its own work, its own look, a hard way and an easy way. A place is only there if somebody works, lives or got stuck there. Names in **bold** are new in 0.6; twelve more came in 0.7, see below. Jobs start and end at every place; "no trailers" marks the small spots that only take light loads.

| Section | What it is for, and who works there | What it looks like | Easy way | Hard way | Places |
|---|---|---|---|---|---|
| 1 West harbour | Ships come in; dockers and shopkeepers | Sealed streets, stone walls, boats on the shore, paddies behind the town | Highway from the east | Side track north from the Fish farm | Harbour, **Harbour town** |
| 2 North west cape | The light and a hunter's hut | Bare green cliffs, wind, sea on three sides | Coast gravel from Harbour | Side track over the snow foot to the Old mine | **North light**, **Hunter hut** (no trailers) |
| 3 Cedar woods | Logging | Steep woods with broken cliffs, trunks piled by the lane | Gravel down to the highway | Side track to the Pump house | **Cedar camp** |
| 4 Old mine valley | Nobody now; scrap and lost machines | Two boarded adits, a dead conveyor, snow | Trail from the high road | Side track up to High station | **Old mine** (no trailers) |
| 5 High range | Weather station and radio crew | Rock, deep snow, hairpins | Gravel from Quarry | Trails by the hut and the ridge | High station, Radio mast, **Pass hut**, **Ridge view** (no trailers) |
| 6 River valley | Water for the farms | River, weirs of stone, pump house with pipeline | Gravel from the highway | Side tracks over the river | **Pump house** |
| 7 Quarry hills | Stone for the whole island | Benches cut into the slope, heaps, a gantry crane | Gravel to Crossroads | Trail over the hill to Hay farm | Quarry, **Stone yard** |
| 8 Sawmill woods | Trees become boards | Snowy forest, clearings, log piles | Sealed road and the north highway | Side track to Pass hut | Sawmill, **Upper cutting**, **Log landing** |
| 9 Frozen lake | Ice fishing | Flat ice, tents, boats laid up for winter | Sealed road to Lakeside | Straight over the ice, or the north shore side track | Lakeside, **Ice fishers**, **North shore** |
| 10 North east plateau | Air freight and timber | Hangars on a 400 m gravel strip, dark pines | Gravel from the Hill farm road | Trail over the plateau to East port | **Airstrip**, **Pine camp** |
| 11 Terraced hills | Tea and sheep | Stepped slopes above the highway, stone folds | Gravel from the highway | Trail over the saddle to Hill farm | Hill farm, **Tea terraces**, **Sheep farm** |
| 12 Middle plain | Everybody passes through | Highway, long views, fields | Highway | Side track north from Crossroads | Crossroads, **Market town** |
| 13 Farmland | Grain, hay, vegetables, rice | Fields as patches of green, ploughed earth, stubble and paddy; barns and silos | Sealed farm roads | Side track from Barley farm to the shrine | Farm, **Barley farm**, **Hay farm**, **Greenhouses**, **Shrine wood** (no trailers) |
| 14 East port and pipe yard | Pipes and freight | Pipe stacks, pipeline, cranes, containers | Highway | Trail behind the yard into the canyon | East port, **Pipe yard**, **Highway fuel** (garage) |
| 15 Canyon | Mining, then and now | Red steps of rock, scrap piles | Gravel from East port | Trail by the Old diggings | Canyon mine, **Old diggings** (no trailers), **Scrapyard** |
| 16 Dune sea | Drilling, and those who got lost | High dunes, a dry river, wrecks half in the sand | Gravel from South bay | Straight trails over the crests | Dune camp, **Oasis**, **Drill site**, **Lost convoy**, **Dune well** (the last two: no trailers) |
| 17 South woods and bay | Logging and fishing | Broken wooded hills, a village by the sea with jetty and boats | South highway | Side tracks from the cutting | South bay, **South cutting**, **Shell cove**, **South fuel** (garage), **Beacon point** (no trailers) |
| 18 Marsh | Fish and reeds | Brown water, mud, a barge that never left | Gravel along the coast | Side tracks round the ponds, wheels under water | Marsh camp, Fishing pier, **Fish farm**, **Reed hut**, **Sunk barge** (the last two: no trailers) |

## Settlements added in 0.7
Each is there for a reason and has its own way of building. All have a lane, a bay for trailers (not the two marked) and loads of their own.

| Place | Section | Why it is there | What it looks like |
|---|---|---|---|
| **Bridge town** | 6, 12 | Traffic has to cross the river here, so shops, an inn and the town hall grew at the bridge | Main street with shophouses, a square with the clock tower, market stalls, a side street down to the bath house |
| **Stilt village** | 18 | The best fishing pond of the marsh; the ground floods, so the houses stand on posts | Plank houses on stilts, boardwalks, nets, boats |
| **Pass village** | 5, 7 | Last shelter below the pass; ploughs and lorries wait out the snow here | Steep roofs, timber, wood piles, an inn and a workshop on a cut terrace |
| **Sand wells** | 16 | The only sweet water between Dune camp and Drill site | Flat roofed houses behind a mud wall, awnings, the well in the middle |
| **Orchard village** | 11, 12 | South slope without frost, half way up to Hill farm | Thatched farms, a street of cottages, fruit stalls, rows of trees and beans |
| **Sawyers hamlet** | 10 | Boards for the Airstrip are cut beside the wood, not down in the valley | Timber houses, a saw shed, trunk piles and a crane |
| **Paddy farm** | 1, 13 | Flat wet ground behind Harbour town | Two farmhouses, a barn, glass houses, flooded fields |
| **Dairy farm** | 3 | Grass where the cedar was cut | Two barns, silos, a fenced meadow |
| **West fuel** (garage) | 6, 7 | No fuel between Harbour and Crossroads until now | Covered pumps, inn, workshop, lorries resting, picnic tables |
| **Winter inn** (no trailers) | 5, 9 | The long lonely road over the north needs one lit window | One big timber inn, a cabin, a fire |
| **Bay campsite** (no trailers) | 17 | View over the south bay | Caravans, tents, washing line, fire rings |
| **East quay** | 14 | Fishermen who couldn't pay the rent in East port | Boat sheds, warehouse, two jetties, nets |

Market town and Harbour town have new streets in the same place; the farms, fuel stops, Shell cove, North shore and a few more have new houses. The old bays are as they were.

## Roads
The highway runs from port to port over the plain, with a leg south to South bay and a leg north to the Lakeside road. It is level with every road it meets, so each crossing is a junction. Sealed roads tie the towns and garages to it. Gravel serves everything that sends or takes trailers. Trails and side tracks are the shortcuts and loops; some end at a view, a wreck or a camp.

## Rules for changing the map
- Old places keep their number and spot, old roads their number and line. New ones are added at the end of `PL3` in `tools/bake_world.py`: `PL`, `HWY` and `E2` come earlier, and anything put there would move the roads laid after it.
- A place in `PL` gets a level yard and a straight lane of its own. Its layout stands in `LAY` in `Places.java`, in metres along and across that lane.
- The bay for trailers is 7.5 m to the right of the middle of the lane. Leave 17 m each way free in front of it.
- Kind 7 is a spot without trailer jobs. At most 64 places in all, since the save game keeps one bit for each. All 64 are taken now.
- Houses, fences, letter boxes and washing lines round a house come by rule from `garden()` in `Places.java`, so a layout only names the houses.
