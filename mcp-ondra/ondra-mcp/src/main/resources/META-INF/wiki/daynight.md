# Day and night

`luantibot_status` reports `time_of_day` (0-23999, 0 is midnight, about 12000 is midday) and `day_phase`: night, dawn, day, dusk or unknown. Unknown means check again; do not assume daylight. Mods can change lighting, so also look at the world.

- Night: stay in the shelter or underground. Use the safe hours to mine stone and coal from the staircase instead of idling. Hostile mobs spawn in the dark.
- Dawn: climb back up the staircase.
- Day: look for trees and gather logs, craft, explore nearby. Stay near the shelter.
- Dusk: finish only a short nearby task, then return to the shelter and stair. Do not start a long trip.
- If you connect at night: build the shelter first, then go down from it. Do not wait exposed for morning.
- Time does not depend on how many tool calls you make. Re-check the phase after waits and long actions.
