# combat_policy

Called as `luantibot_combat_policy`.

Standing combat orders that run by themselves, without waiting for your next turn: a model call takes seconds, a zombie needs one. Set them once after connecting and they stay for the whole session (unlike `entities on_threat`, which lasts at most 600 s and needs a new call to re-arm). No arguments: shows the current orders.

## Arguments

- `strategies` (array): tried in order when a hostile mob is within `trigger_distance`; the first one possible right now (weapon, blocks, soil, space) is performed. Names: `hit_if_weapon_then_run`, `run_away`, `call_for_help`, `build_wall`, `dig_and_hide`, `build_column`.
- `trigger_distance` (number; default 6): 1 to 32 nodes.
- `low_hp_below` (integer; default 8 when `low_hp_strategies` is given): at this health (half hearts) or less, `low_hp_strategies` are used instead of `strategies`.
- `low_hp_strategies` (array): for example `["run_away", "dig_and_hide", "build_wall"]`.
- `min_hp` (integer; default 7): the default melee reflex stops fighting at this health or lower.
- `engage_distance` (number; default 4.5): how near a melee mob must be for the default reflex.
- `clear` (boolean): remove the orders and restore the defaults.

## Examples

- Fighter with a sword: `{"strategies":["hit_if_weapon_then_run"],"low_hp_strategies":["run_away","dig_and_hide"],"low_hp_below":8}`.
- Coward while unarmed, mining: `{"strategies":["build_wall","dig_and_hide","run_away"],"trigger_distance":8}`.
- Sniper-proof: skeletons and creepers are not fought by the reflex (they are ranged or explode): use `build_wall` or `run_away` first.

## Result

The current orders: `strategies`, `trigger_distance`, `low_hp_below`, `low_hp_strategies`, `min_hp`, `engage_distance`. What the reflexes did appears in `status` under `reflex_log` (for example "watch: build_wall against [zombie]"). One order acts at most every 4 seconds.
