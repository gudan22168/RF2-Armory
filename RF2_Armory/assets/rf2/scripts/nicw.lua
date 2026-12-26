local default = require("tacz_default_state_machine")
local M = setmetatable({}, {__index = default})
local counter = {}
local columns = {"rt", "ru", "gt", "gu"}

function M:initialize(context)
    default.initialize(self, context)
    self.displayDigits = {}
end

function counter.update(this, context)
    local tag = context:getNbtAccessor()
    if tag == nil then return end
    local rifle, grenade
    if tag:getString("GunId") == "rf2:nicw_gl" then
        rifle, grenade = tag:getInt("RF2Rifle"), context:getAmmoCount()
    else
        rifle, grenade = context:getAmmoCount(), tag:getInt("RF2Grenades")
    end
    local values = {math.floor(rifle / 10), rifle % 10, math.floor(grenade / 10), grenade % 10}
    for i, name in ipairs(columns) do
        if values[i] ~= this.displayDigits[i] then
            local track = context:getTrack(default.STATIC_TRACK_LINE, default.PARALLEL_TRACK_1 + i - 1)
            context:runAnimation(name .. "_" .. values[i], track, false, PLAY_ONCE_HOLD, 0)
            this.displayDigits[i] = values[i]
        end
    end
end

function M:states()
    local states = default.states(self)
    table.insert(states, counter)
    return states
end

return M
