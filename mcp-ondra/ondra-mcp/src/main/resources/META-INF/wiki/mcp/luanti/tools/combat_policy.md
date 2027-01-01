# combat_policy

Called as `luantibot_combat_policy`.

Sets the standing combat policy. The avatar then carries it out by itself, within a fraction of a second and without a model turn: when a mob qualifies, it takes the body away from whatever it is doing (a `goto`, a dig job... ends as cancelled), fights or runs until the mobs are dead or gone, and lets go. You can change the policy at any time; the running fight or flight changes at once. No arguments: shows the current policy.

## Policies

After connecting, the policy is `ATTACK_APPROACHING` with distance 5 until you set another. Unarmed (no sword or axe), you run from anything but a lone zombie or spider, and from three or more hostiles, whatever the policy (except `ATTACK_ON_SPOT`). A runner still punches a melee mob that keeps up with it (zombies do: running from them alone does not work), then runs on.

- `ATTACK_ON_SPOT` (`distance` N, default 4): attack any mob within N nodes, even animals and villagers, never players. Use it to hunt, or when everything around you is meant to die.
- `ATTACK_ENEMIES` (N, default 16): attack every hostile mob that can hurt you within N nodes, chasing it.
- `ATTACK_APPROACHING` (N, default 5): fight back only against a hostile mob that comes closer and is within N nodes. Good while working: it does not chase.
- `RUN_AWAY` (N, default 8): never fight; run from hostile mobs that approach within N nodes until they are out of range.
- `DEFAULT`: the built-in reflexes (punch a weak lone mob next to you, otherwise run).

## What counts as a threat

A mob behind a wall is no threat. A melee mob (zombie, spider) needs a walkable route to you. A creeper needs a route and a line of sight, and is never fought by the fighting policies (except ATTACK_ON_SPOT): you run from it. A skeleton, stray or witch needs a line of sight within bow range (20 nodes); against it a fighting policy runs to melee range. Four or more hostiles at once with no weapon: you run.

## Arguments

- `policy`: one of the above (upper or lower case).
- `distance` (number, 1 to 40): N, see above.
- `retreat_hp` (integer, default 6, 0 = never): the fighting policies switch to running at this health or lower.

## Result

The current `policy`, `distance`, `retreat_hp` and the last reflex log lines (what the avatar did by itself: "engaged", "finished: 5 punches, hp 20 -> 17"). `status` also shows `combat_policy` and `reflex_log`.

## When to change it

- Working underground or building: `ATTACK_APPROACHING` with 5 to 6.
- Teammate asks for help, or is being attacked nearby: `ATTACK_ENEMIES` and go to them; back to `ATTACK_APPROACHING` afterwards.
- No weapon, low health, night in the open: `RUN_AWAY` with 10, then build shelter.
- Meat or wool needed: `ATTACK_ON_SPOT`, but set it back, it also hits the friendly animals you keep.
