ALTER TABLE orders
    DROP CHECK chk_orders_status;

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_status CHECK (order_status IN (
        'PENDING_PAYMENT',
        'PENDING',
        'PLACED',
        'ACCEPTED',
        'REJECTED',
        'PROCESSING',
        'PREPARING',
        'READY_FOR_PICKUP',
        'READY',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'CANCELLED',
        'REFUND_PENDING',
        'REFUNDED'
    ));
