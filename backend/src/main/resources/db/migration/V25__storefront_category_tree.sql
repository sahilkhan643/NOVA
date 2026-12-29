INSERT INTO categories (slug, name, parent_id) VALUES
    ('grocery-kitchen', 'Grocery & Kitchen', NULL),
    ('snacks-drinks', 'Snacks & Drinks', NULL),
    ('beauty-personal-care', 'Beauty & Personal Care', NULL),
    ('household-essentials', 'Household Essentials', NULL),
    ('other-categories', 'Other Categories', NULL),
    ('electronics-technology', 'Electronics & Technology', NULL)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (slug, name, parent_id)
SELECT items.slug, items.name, roots.id
FROM (VALUES
    ('vegetables-fruits', 'Vegetables & Fruits', 'grocery-kitchen'),
    ('atta-rice-dal', 'Atta, Rice & Dal', 'grocery-kitchen'),
    ('oil-ghee-masala', 'Oil, Ghee & Masala', 'grocery-kitchen'),
    ('dairy-bread-eggs', 'Dairy, Bread & Eggs', 'grocery-kitchen'),
    ('bakery-biscuits', 'Bakery & Biscuits', 'grocery-kitchen'),
    ('dry-fruits-cereals', 'Dry Fruits & Cereals', 'grocery-kitchen'),
    ('chicken-meat-fish', 'Chicken, Meat & Fish', 'grocery-kitchen'),
    ('kitchenware', 'Kitchenware', 'grocery-kitchen'),
    ('chips-namkeen', 'Chips & Namkeen', 'snacks-drinks'),
    ('sweets-chocolates', 'Sweets & Chocolates', 'snacks-drinks'),
    ('drinks-juices', 'Drinks & Juices', 'snacks-drinks'),
    ('tea-coffee-health-drinks', 'Tea, Coffee & Health Drinks', 'snacks-drinks'),
    ('instant-food', 'Instant Food', 'snacks-drinks'),
    ('sauces-spreads', 'Sauces & Spreads', 'snacks-drinks'),
    ('frozen-food', 'Frozen Food', 'snacks-drinks'),
    ('ice-cream', 'Ice Cream', 'snacks-drinks'),
    ('bath-body', 'Bath & Body', 'beauty-personal-care'),
    ('hair-care', 'Hair Care', 'beauty-personal-care'),
    ('skin-face', 'Skin & Face', 'beauty-personal-care'),
    ('beauty-cosmetics', 'Beauty & Cosmetics', 'beauty-personal-care'),
    ('feminine-hygiene', 'Feminine Hygiene', 'beauty-personal-care'),
    ('baby-care', 'Baby Care', 'beauty-personal-care'),
    ('health-pharma', 'Health & Pharma', 'beauty-personal-care'),
    ('sexual-wellness', 'Sexual Wellness', 'beauty-personal-care'),
    ('home-lifestyle', 'Home & Lifestyle', 'household-essentials'),
    ('cleaners-supplies', 'Cleaners & Supplies', 'household-essentials'),
    ('electronics', 'Electronics', 'household-essentials'),
    ('stationery-games', 'Stationery & Games', 'household-essentials'),
    ('fashion', 'Fashion', 'other-categories'),
    ('footwear', 'Footwear', 'other-categories'),
    ('accessories', 'Accessories', 'other-categories'),
    ('toys', 'Toys', 'other-categories'),
    ('sports', 'Sports', 'other-categories'),
    ('pet-supplies', 'Pet Supplies', 'other-categories'),
    ('automotive', 'Automotive', 'other-categories'),
    ('audio', 'Audio', 'electronics-technology'),
    ('workspace', 'Workspace', 'electronics-technology'),
    ('home', 'Reusable home goods', 'electronics-technology'),
    ('wearables', 'Wearables', 'electronics-technology'),
    ('everyday', 'Everyday tech', 'electronics-technology')
) AS items(slug, name, parent_slug)
JOIN categories AS roots ON roots.slug = items.parent_slug
ON CONFLICT (slug) DO NOTHING;

UPDATE categories AS child
SET parent_id = roots.id
FROM categories AS roots
WHERE roots.slug = 'electronics-technology'
  AND child.slug IN ('audio', 'workspace', 'home', 'wearables', 'everyday')
  AND child.parent_id IS NULL;
