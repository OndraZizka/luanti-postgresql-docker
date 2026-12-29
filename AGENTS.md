# Safety rules

- Every `rm` (or other deletion) must use a hard-coded, literal absolute path prefix written out in the command,
  e.g. `rm -r -- "/home/o/.m2/repository/ch/zizka/luanti/$rel"`. Never `rm "$VAR/$X"` where the whole prefix comes
  from variables, as an empty variable could resolve to `/` or `~`. Also guard variables with `${rel:?}`,
  and never use `rm` on paths from a list without first checking each entry.

# Coding preferences

- In `if`/`else` (and `when`), put the shorter branch first (see `main` in `luanti-mavenizer/mavenizer-tool/src/main/kotlin/ch/zizka/luanti/mavenizer/Main.kt`).
  Prefer early returns / guard clauses where that makes the first branch the short one.
