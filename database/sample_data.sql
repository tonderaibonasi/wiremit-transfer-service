BEGIN;

SET LOCAL TIME ZONE 'UTC';

INSERT INTO customers (name) VALUES
    ('Tariro Moyo'),
    ('Simba Dube'),
    ('Rudo Ncube');

INSERT INTO recipients (customer_id, name) VALUES
    (1, 'Nyasha Moyo'),
    (1, 'Tendai Moyo'),
    (2, 'Chipo Dube'),
    (3, 'Farai Ncube');

INSERT INTO transfers (customer_id, recipient_id, amount, fee, total, status, created_at) VALUES
    (1, 1, 10.00, 2.00, 12.00, 'PENDING', CURRENT_TIMESTAMP - INTERVAL '2 hours'),
    (1, 2, 50.00, 2.00, 52.00, 'PENDING', CURRENT_TIMESTAMP - INTERVAL '30 minutes'),
    (1, 1, 66.67, 2.00, 68.67, 'PAID', CURRENT_TIMESTAMP),
    (1, 2, 100.00, 3.00, 103.00, 'PAID', CURRENT_TIMESTAMP - INTERVAL '1 day'),
    (1, 1, 250.00, 7.50, 257.50, 'FAILED', CURRENT_TIMESTAMP - INTERVAL '7 days'),
    (1, 2, 1000.00, 30.00, 1030.00, 'CANCELLED',
        DATE_TRUNC('month', CURRENT_TIMESTAMP) - INTERVAL '1 day'),
    (2, 3, 200.00, 6.00, 206.00, 'PENDING', CURRENT_TIMESTAMP - INTERVAL '3 hours'),
    (2, 3, 500.00, 15.00, 515.00, 'PAID', CURRENT_TIMESTAMP),
    (2, 3, 75.00, 2.25, 77.25, 'FAILED', CURRENT_TIMESTAMP - INTERVAL '2 days'),
    (2, 3, 150.00, 4.50, 154.50, 'CANCELLED',
        DATE_TRUNC('month', CURRENT_TIMESTAMP) - INTERVAL '2 days');

COMMIT;
