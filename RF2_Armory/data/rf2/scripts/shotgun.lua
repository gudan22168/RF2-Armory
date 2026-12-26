local M = {}

-- TaCZ owns the live magazine. Stow only its count on the held item, so
-- swapping slots, reloads and unloading never borrow from the other load.
local function selectLoad(api)
    local tag = api:getNbt()
    local fire = tag:getString("GunId") == "rf2:shotgun_fire"
    local requested = api:getFireMode() == SEMI
    if fire == requested then return false end
    if api:getReloadStateType() ~= NOT_RELOADING then
        tag:putString("GunFireMode", fire and "SEMI" or "AUTO")
        return true
    end
    local store = fire and "RF2FireShells" or "RF2Buck"
    local load = requested and "RF2FireShells" or "RF2Buck"
    tag:putInt(store, api:getAmmoCountInMagazine())
    local capacity = api:getScriptParams().rf2_other_mag or (8)
    tag:putInt("GunCurrentAmmoCount", math.min(capacity, math.max(0, tag:getInt(load))))
    tag:putInt(load, 0)
    tag:putString("GunId", requested and "rf2:shotgun_fire" or "rf2:shotgun")
    return true
end

function M.tick_heat(api)
    selectLoad(api)
end

function M.shoot(api)
    if not selectLoad(api) then
        api:shootOnce(api:isShootingNeedConsumeAmmo())
    end
end

return M

