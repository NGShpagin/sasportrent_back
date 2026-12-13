-- New orders take the next value of this sequence and are shown as P-00001.

CREATE SEQUENCE orders_number_seq START WITH 1 INCREMENT BY 1;

CREATE UNIQUE INDEX orders_order_number_uq ON orders (order_number);
