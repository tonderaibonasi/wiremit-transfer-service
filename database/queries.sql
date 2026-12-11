SET TIME ZONE 'UTC';

-- (a) Pending transfers older than one hour, oldest first.
SELECT
    t.id,
    c.name AS customer_name,
    r.name AS recipient_name,
    t.amount,
    t.fee,
    t.total,
    t.status,
    t.created_at
FROM transfers AS t
JOIN customers AS c ON c.id = t.customer_id
JOIN recipients AS r ON r.id = t.recipient_id
WHERE t.status = 'PENDING'
  AND t.created_at < CURRENT_TIMESTAMP - INTERVAL '1 hour'
ORDER BY t.created_at, t.id;

-- (b) This calendar month's amounts and fees across all statuses.
SELECT
    c.id AS customer_id,
    c.name AS customer_name,
    COALESCE(SUM(t.amount), 0.00) AS total_amount,
    COALESCE(SUM(t.fee), 0.00) AS total_fees
FROM customers AS c
LEFT JOIN transfers AS t
    ON t.customer_id = c.id
    AND t.created_at >= DATE_TRUNC('month', CURRENT_TIMESTAMP)
    AND t.created_at < DATE_TRUNC('month', CURRENT_TIMESTAMP) + INTERVAL '1 month'
GROUP BY c.id, c.name
ORDER BY total_amount DESC, total_fees DESC, c.id;

-- (c) Customers with no transfer records, regardless of status.
SELECT c.id, c.name
FROM customers AS c
WHERE NOT EXISTS (
    SELECT 1
    FROM transfers AS t
    WHERE t.customer_id = c.id
)
ORDER BY c.id;
