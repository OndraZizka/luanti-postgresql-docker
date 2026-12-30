

### To build and push:

```shell
docker build -f ./Dockerfile -t ondrejzizka/luanti-mineclonia-mods:latest .
docker push ondrejzizka/luanti-mineclonia-mods:latest
````
May also need: `docker login -u ondrejzizka` (needs a password for personal token from Dockerhub)


Run it:
```shell
docker run -it --rm -e "CLI_ARGS=--gameid mineclonia" --name luanti-mineclonia-mods ondrejzizka/luanti-mineclonia-mods
```

Shell within the container:
```shell
docker exec -it luanti-mineclonia-mods sh
# ls -la config/.minetest/games/
```

##  Kill it:
```shell
docker container kill luanti-mineclonia-mods
```



## Local mod sources

For a mod that is not available on ContentDB (or for a locally patched build),
put its source directly under `local-mods/<mod_name>/`. The directory must
contain `mod.conf` or `init.lua` at its root. Both the Dockerfile and Maven
build install these directories after ContentDB downloads; a local mod replaces
any installed mod with the same name. The usual generated `world.mt` mod list
then enables it automatically. Git metadata in local mod checkouts is excluded.

`local-mods/obsidian_extra/` is vendored from upstream GitLab commit
[`6462196f7fb1989a3e72300b0fb14b6febed581f`](https://gitlab.com/bgstack15/obsidian_extra/-/commit/6462196f7fb1989a3e72300b0fb14b6febed581f),
which includes the `depends = mcl_core` fix. ContentDB release `31577` remains
commented out because it lacks that dependency and crashes at startup.

### Structure of the Luanti dir

```shell
~/uw/luanti$ tree -d -L 3 /home/o/snap/minetest/
/home/o/snap/minetest/
├── 1934
│   ├── client
│   │   └── serverlist
│   ├── games
│   │   └── mineclonia
│   ├── mod_data
│   ├── mods
│   │   ├── animalia
│   │   ├── animalworld
│   │   ├── bonemeal
│   │   ├── creatura
│   │   ├── dfcaverns
│   │   ├── everness
│   │   ├── handle_schematics
│   │   ├── illumination
│   │   ├── leads
│   │   ├── mapgen_rivers
│   │   ├── mg_villages
│   │   ├── mobs
│   │   ├── mobs_animal
│   │   ├── moreblocks
│   │   ├── moretrees
│   │   ├── protector
│   │   ├── simple_woodcutter
│   │   └── xcompat
│   └── worlds
│       └── (empty, to be filled)
├── common
└── current -> 1934
```

