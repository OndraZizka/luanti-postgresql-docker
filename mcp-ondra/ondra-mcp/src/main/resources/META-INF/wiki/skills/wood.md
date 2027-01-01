# Getting wood (the first thing you need)

Logs give planks, sticks, a crafting table and every wooden tool, and the wooden pickaxe opens stone and coal. By hand a log takes about 3 seconds, so start here.

1. **Try `luantibot_chop_tree`** (radius 40; the call takes at most 10 seconds, so stand within about 15 nodes of a tree and call it again after walking closer). It finds the nearest trees, walks up, cuts the lowest log of a trunk (the whole tree falls with the falling_trees mod), and collects the drops. A trunk floating in a canopy is reached with a dirt column: dig 8 dirt first.
2. **No tree within 40 nodes?** Go on a wood trip now, in legs of about 30 nodes on the surface (`luantibot_goto`, tolerance 6). The trees near the spawn are mostly cut or in protected areas (a dig drops nothing there), so go 100 or more nodes out. Tree areas from earlier runs are listed in the server notes (west mangroves around (-66 to -73, 8 to 9, 1 to 10); (-123, 10); (32, -150); (-140, -94)).
3. **Take 8 or more logs** (4 logs = 16 planks: a table 4, sticks, a pickaxe 3, an axe 3). Cut the LOWEST log of each trunk. Dig the leaves for saplings and plant one at once on dirt or grass (never in a protected area).
4. **Craft right there:** planks, sticks, crafting table, wooden pickaxe, wooden axe (`luantibot_craft`, `wiki crafting`). Dig the table up again with the axe and carry it.
5. Next: `skills/first-torch` (light) and `skills/first-stone-pickaxe`.

Without wood nothing else works, so do not wait for logs to appear: `situations` (page "No wood / no trees") lists the fallbacks.
