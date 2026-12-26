local M = {}

-- TaCZ queries the pellet count inside shootOnce, before consuming its
-- normal one round. Keep one recoil, sound and animation per volley.
local function count(api)
    if not api:isShootingNeedConsumeAmmo() then return 5 end
    return math.min(5, api:getAmmoCountInMagazine())
end

function M.modify_property(api, key, value)
    if key == "bullet_amount" then return math.max(1, count(api)) end
    return value
end

function M.shoot(api)
    local n = count(api)
    if n < 1 then return end
    local consume = api:isShootingNeedConsumeAmmo()
    api:shootOnce(consume)
    if consume and n > 1 then api:removeAmmoFromMagazine(n - 1) end
end

return M
