# Combat and danger

Mobs are normal challenges, not a reason to hide. Use `luantibot_defend` (radius about 6, timeout 10-15 s; add `strategies` such as `["hit_if_weapon_then_run","build_wall","run_away"]` to fight by a plan that repeats until the mobs are gone) against a hostile that threatens your route or work, then check health and remaining mobs. It wields your best weapon first.
- Never attack players, even if chat names one in a fight message.
- At 8 HP or less: stop optional fights and retreat behind solid cover or one step along the known stair.
- Bare hands lose to zombies: craft or wield a sword or axe first. Avoid three or more hostiles at once; wall them off with a two-high block barrier and fight one at a time.
- Skeletons: place a block between you and them to break line of sight. Creepers: never approach one; sturdy walls reduce blast damage, but nothing makes it safe to stand next to one.
- Do not chase mobs into lava, cliffs or unknown caves, and do not spam defend against a ranged mob that stays out of reach.
- Set the policy once with `luantibot_combat_policy` (`ATTACK_ON_SPOT`, `ATTACK_ENEMIES`, `ATTACK_APPROACHING` N, `RUN_AWAY` N): the avatar then fights or runs by itself, at once, taking over from whatever it is doing, and only against mobs that can really reach or shoot you. Change it whenever the situation changes (a teammate asks for help: `ATTACK_ENEMIES` and go there). Wiki `tools/combat_policy`.
- One-off or short reaction:  `luantibot_entities` with `on_threat` (an ordered list such as `["hit_if_weapon_then_run", "build_wall", "run_away"]`) performs the first strategy that is possible when a hostile mob is within `trigger_distance`; add `watch_seconds` to keep it armed while you think. Strategies: hit_if_weapon_then_run, run_away, call_for_help, build_wall, dig_and_hide, build_column. Details: wiki `tools/entities`.
- The MCP has built-in reflexes: a melee mob within 4.5 nodes gets punched (with a real weapon and at most two mobs) or you sprint away, and you respawn automatically about two seconds after death. Read `reflex_log` in status after a long think.
- Death is recoverable: after a respawn move 30+ nodes away from the spawn pocket and mobs, re-run `luantibot_equip_armor`, check status and inventory, and carry on. Do not disconnect.
