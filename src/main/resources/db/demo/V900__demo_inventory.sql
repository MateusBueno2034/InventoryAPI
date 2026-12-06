INSERT INTO categories (name, description) VALUES
    ('Papelaria', 'Materiais fictícios de escritório'),
    ('Informática', 'Acessórios fictícios de informática')
ON CONFLICT (name) DO NOTHING;

WITH inserted AS (
    INSERT INTO products (sku, name, description, category_id, cost_price, sale_price,
                          quantity, minimum_quantity, active, created_at, updated_at)
    SELECT demo.sku, demo.name, demo.description, c.id, demo.cost, demo.price,
           demo.stock, demo.minimum, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    FROM (VALUES
        ('CAD-A5', 'Caderno A5', 'Capa azul', 'Papelaria', 9.50, 18.90, 40, 10),
        ('CAN-PRETA', 'Caneta preta', 'Ponta fina', 'Papelaria', 1.10, 3.50, 4, 10),
        ('MOU-USB', 'Mouse USB', 'Mouse óptico', 'Informática', 29.00, 54.90, 12, 5)
    ) AS demo(sku, name, description, category, cost, price, stock, minimum)
    JOIN categories c ON c.name = demo.category
    ON CONFLICT (sku) DO NOTHING
    RETURNING id, quantity, created_at
)
INSERT INTO stock_movements (product_id, type, quantity, previous_balance, new_balance, note, occurred_at)
SELECT id, 'ADJUSTMENT', quantity, 0, quantity, 'Saldo inicial da demonstração', created_at
FROM inserted;
