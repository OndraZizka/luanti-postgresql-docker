-- Dumps game knowledge the Luanti protocol never sends (docs/09-game-knowledge.md).
-- Run once on a throw-away server; copy <world>/ondra_dump/ out. Not meant for production servers.

local out_dir = core.get_worldpath() .. "/ondra_dump"
core.mkdir(out_dir)

local function scalar_fields(def)
    local fields = {}
    for k, v in pairs(def) do
        local t = type(v)
        if (t == "number" or t == "string" or t == "boolean") and type(k) == "string" then
            fields[k] = v
        end
    end
    return fields
end

local function write(name, data)
    local f = assert(io.open(out_dir .. "/" .. name, "w"))
    f:write(core.write_json(data))
    f:close()
end

core.register_on_mods_loaded(function()
    local recipes, fuel, items = {}, {}, {}
    local names = {}
    for name in pairs(core.registered_items) do
        if name ~= "" then names[#names + 1] = name end
    end
    table.sort(names)

    for _, name in ipairs(names) do
        local def = core.registered_items[name]
        local list = core.get_all_craft_recipes(name)
        if list then
            local out = {}
            for _, r in ipairs(list) do
                local grid = {}
                for k, v in pairs(r.items or {}) do
                    grid[#grid + 1] = { index = k, item = v }
                end
                table.sort(grid, function(a, b) return a.index < b.index end)
                out[#out + 1] = {
                    type = r.type, width = r.width, output = r.output, items = grid,
                }
            end
            if #out > 0 then recipes[name] = out end
        end

        local res = core.get_craft_result({ method = "fuel", width = 1, items = { ItemStack(name) } })
        if res and res.time and res.time > 0 then fuel[name] = res.time end

        local extra = scalar_fields(def)
        extra.groups = def.groups
        extra.type = def.type
        extra.stack_max = def.stack_max
        items[name] = extra
    end

    local mobs = {}
    for name, def in pairs(core.registered_entities) do
        if def.type or def.hp_max or def.damage then
            local m = scalar_fields(def)
            m.armor_groups = def.armor_groups
            m.collisionbox = def.collisionbox
            m.initial_properties = def.initial_properties and {
                hp_max = def.initial_properties.hp_max,
                collisionbox = def.initial_properties.collisionbox,
            } or nil
            mobs[name] = m
        end
    end

    write("recipes.json", recipes)
    write("fuel.json", fuel)
    write("items.json", items)
    write("mobs.json", mobs)
    core.log("action", "[ondra_dump] wrote " .. #names .. " items to " .. out_dir)
end)
