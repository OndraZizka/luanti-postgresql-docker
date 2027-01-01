# set_respawn

Called as `luantibot_set_respawn`.

Sets your respawn point: finds the nearest bed in the loaded map (within 96 nodes), walks to it, right-clicks it and reports what the server said. Without a bed the server respawns you at a random place, possibly in a hole or in rock, so do this first after connecting. The spawn beds are near (0, 9, 0).

## Arguments

- `wait` (number): Seconds this call may block.

## Result

On success `respawn_set` is true with `bed` (the position clicked) and `server_said` (the chat lines, normally "New respawn position set!"). On failure the reason says whether no bed was loaded or the server did not confirm (a protected bed, a monster nearby). Try again nearer a bed.
