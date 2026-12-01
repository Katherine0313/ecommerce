-- 秒杀预扣库存（原子）
-- KEYS[1] = seckill:stock:{couponId}
-- KEYS[2] = seckill:users:{couponId}
-- ARGV[1] = userId
-- 返回：1 预扣成功；-1 活动库存未预热；-2 库存不足；-3 重复购买
local stock = redis.call('GET', KEYS[1])
if not stock then
    return -1
end
if tonumber(stock) <= 0 then
    return -2
end
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    return -3
end
redis.call('DECR', KEYS[1])
redis.call('SADD', KEYS[2], ARGV[1])
return 1
