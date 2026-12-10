INSERT INTO membership_point_logs (user_id, order_id, order_number, points_delta, reason)
SELECT
    o.user_id,
    o.id,
    o.order_number,
    FLOOR(o.total_amount / 10000)::INTEGER,
    'Tích điểm đơn hàng #' || o.order_number
FROM orders o
WHERE o.status IN ('AWAITING_DELIVERY', 'COMPLETED')
  AND FLOOR(o.total_amount / 10000) > 0
ON CONFLICT (order_id) DO NOTHING;

UPDATE orders o
SET points_earned = mpl.points_delta
FROM membership_point_logs mpl
WHERE mpl.order_id = o.id
  AND o.points_earned = 0;

INSERT INTO user_memberships (user_id, points, lifetime_points, tier, updated_at)
SELECT
    agg.user_id,
    agg.total_points,
    agg.total_points,
    CASE
        WHEN agg.total_points >= 2000 THEN 'PLATINUM'
        WHEN agg.total_points >= 500  THEN 'GOLD'
        WHEN agg.total_points >= 100  THEN 'SILVER'
        ELSE 'BRONZE'
    END,
    CURRENT_TIMESTAMP
FROM (
    SELECT user_id, COALESCE(SUM(points_delta), 0)::INTEGER AS total_points
    FROM membership_point_logs
    GROUP BY user_id
) agg
ON CONFLICT (user_id) DO UPDATE
SET points          = EXCLUDED.points,
    lifetime_points = EXCLUDED.lifetime_points,
    tier            = EXCLUDED.tier,
    updated_at      = CURRENT_TIMESTAMP;
