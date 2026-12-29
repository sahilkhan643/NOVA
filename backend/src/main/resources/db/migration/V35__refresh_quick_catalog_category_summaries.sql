UPDATE products AS product
SET feature_summary = category.name || ' | demo catalogue item | sample price only'
FROM categories AS category
WHERE category.slug = product.category_slug
  AND product.demo_record = TRUE
  AND product.slug IN (
      'farm-fresh-bananas', 'sona-masoori-rice', 'creamy-dairy-milk', 'daily-wheat-bread',
      'groundnut-cooking-oil', 'crunchy-almond-granola', 'farm-eggs-six-pack', 'fragrant-garam-masala',
      'garden-fresh-spinach', 'ruby-red-tomatoes', 'classic-salted-chips', 'choco-chip-cookies',
      'sparkling-lemon-drink', 'mango-fruit-juice', 'roasted-arabica-coffee', 'masala-instant-noodles',
      'smooth-milk-chocolate', 'multigrain-crackers', 'salted-popcorn', 'vanilla-ice-cream-tub',
      'fresh-linen-laundry-liquid', 'citrus-surface-cleaner', 'soft-facial-tissues', 'clear-storage-box',
      'warm-led-bulb', 'ruled-notebook-set', 'gentle-dishwashing-liquid', 'kitchen-paper-towels',
      'jasmine-floor-cleaner', 'closet-hanger-pack', 'everyday-cotton-tshirt', 'casual-canvas-sneakers',
      'commuter-backpack', 'plush-bear-toy', 'training-football', 'adult-dog-food',
      'steel-water-bottle', 'classic-slim-wallet', 'soft-cotton-towel-set', 'travel-neck-pillow',
      'mini-bluetooth-speaker', 'ergonomic-wireless-mouse', 'fast-wall-charger', 'braided-usb-c-cable',
      'hd-webcam', 'compact-usb-c-hub', 'pocket-ssd-drive', 'clip-on-desk-light',
      'quiet-wireless-keyboard', 'magnetic-phone-stand'
  );
