-- The V31 demo listings now use NOVA-created, unbranded AI packshot artwork.
-- Keep these assets clearly classified as illustrative rather than verified product photographs.
UPDATE products
SET image_source_type = 'AI_ILLUSTRATIVE',
    image_source_reference = 'NOVA original AI-generated unbranded packshot artwork; illustrative only, not an actual product photograph.'
WHERE demo_record = TRUE
  AND category_slug IN (
      'grocery-kitchen',
      'snacks-drinks',
      'household-essentials',
      'other-categories',
      'electronics-technology'
  )
  AND image_source_reference = 'NOVA-created generic vector illustration; not a branded product photograph.';
