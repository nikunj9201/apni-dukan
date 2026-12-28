CREATE UNIQUE INDEX uk_product_categories_parent_name_nullsafe
    ON product_categories ((COALESCE(parent_category_id, 0)), name);
