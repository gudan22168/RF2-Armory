local M = {}

-- The held-stack tick sees TaCZ's mode selection on the server. Keep one
-- native magazine active so reload, ammunition lookup and projectiles all
-- follow its data profile. A newly crafted secondary magazine starts empty.
local function selectMagazine(api)
    local tag = api:getNbt()
    local launcher = tag:getString("GunId") == "rf2:nicw_gl"
    local requested = api:getFireMode() == SEMI
    if launcher == requested then return false end
    if api:getReloadStateType() ~= NOT_RELOADING then
        tag:putString("GunFireMode", launcher and "SEMI" or "AUTO")
        return false
    end
    local save = launcher and "RF2Grenades" or "RF2Rifle"
    local load = requested and "RF2Grenades" or "RF2Rifle"
    tag:putInt(save, api:getAmmoCountInMagazine())
    local capacity = api:getScriptParams().rf2_other_mag or (requested and 5 or 48)
    tag:putInt("GunCurrentAmmoCount", math.min(capacity, math.max(0, tag:getInt(load))))
    tag:putString("GunId", requested and "rf2:nicw_gl" or "rf2:nicw")
    return true
end

function M.tick_heat(api)
    selectMagazine(api)
end

function M.shoot(api)
    if not selectMagazine(api) then
        api:shootOnce(api:isShootingNeedConsumeAmmo())
    end
end

return M
