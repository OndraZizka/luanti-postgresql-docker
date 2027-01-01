# Lighting and torches

**Monsters spawn in dark places, not in well lit ones.** A node with little light (caves, tunnels, night outdoors, the inside of an unlit house) can spawn zombies, skeletons, spiders and creepers; a lit node cannot. A torch lights about 12 nodes around in a tunnel (less in the open). So lighting is the cheapest defence you have: torch your work areas, your house (inside and the roof) and your paths.

**Where and how often**
- **Tunnels, caves, staircases down:** a torch every **10 to 14 blocks**. `luantibot_dig_forward` does it for you with `torch_every` (default 12) and hangs them on the right wall.
- **Work areas and the house:** one every 4 to 6 nodes keeps the area free of monsters.
- **Carry enough:** a coal lump or charcoal plus a stick make 4 torches (wiki `skills/first-torch`). Going underground with fewer than 8 torches is a gamble.

**Torches go on the right wall (looking in the direction you dig or walk away from the entrance).** Then the way back is simple and needs no map: turn around and walk with the torches on your **left** side, following them to the exit. In a branching cave or tunnel system this keeps you from losing the way, and it shows the way to a teammate who comes to help. Put the torch on the wall beside the route, not on the floor where you walk.

**When you notice a dark spot** (`luantibot_status` shows `light` with `dark: true` underground, or the screen is dark): put a torch down at once, then continue; never dig on in the dark without a torch in the inventory. If you have none, go back towards the light (the torches on your left) and craft some first.

Related: wiki `skills/mining`, `skills/first-torch`, `shelter`, `daynight`.
