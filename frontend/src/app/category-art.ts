const CATEGORY_GROUP_IMAGE_SLUGS = new Set([
  'grocery-kitchen',
  'snacks-drinks',
  'beauty-personal-care',
  'household-essentials',
  'other-categories',
  'electronics-technology',
]);

interface SubcategorySpriteCell {
  sheet: string;
  index: number;
}

const SUBCATEGORY_SPRITE_CELLS: Record<string, SubcategorySpriteCell> = {
  'vegetables-fruits': { sheet: 'grocery', index: 0 }, 'atta-rice-dal': { sheet: 'grocery', index: 1 },
  'oil-ghee-masala': { sheet: 'grocery', index: 2 }, 'dairy-bread-eggs': { sheet: 'grocery', index: 3 },
  'bakery-biscuits': { sheet: 'grocery', index: 4 }, 'dry-fruits-cereals': { sheet: 'grocery', index: 5 },
  'chicken-meat-fish': { sheet: 'grocery', index: 6 }, kitchenware: { sheet: 'grocery', index: 7 },
  'chips-namkeen': { sheet: 'snacks', index: 0 }, 'sweets-chocolates': { sheet: 'snacks', index: 1 },
  'drinks-juices': { sheet: 'snacks', index: 2 }, 'tea-coffee-health-drinks': { sheet: 'snacks', index: 3 },
  'instant-food': { sheet: 'snacks', index: 4 }, 'sauces-spreads': { sheet: 'snacks', index: 5 },
  'frozen-food': { sheet: 'snacks', index: 6 }, 'ice-cream': { sheet: 'snacks', index: 7 },
  'bath-body': { sheet: 'beauty', index: 0 }, 'hair-care': { sheet: 'beauty', index: 1 },
  'skin-face': { sheet: 'beauty', index: 2 }, 'beauty-cosmetics': { sheet: 'beauty', index: 3 },
  'feminine-hygiene': { sheet: 'beauty', index: 4 }, 'baby-care': { sheet: 'beauty', index: 5 },
  'health-pharma': { sheet: 'beauty', index: 6 }, 'sexual-wellness': { sheet: 'beauty', index: 7 },
  'home-lifestyle': { sheet: 'household', index: 0 }, 'cleaners-supplies': { sheet: 'household', index: 1 },
  electronics: { sheet: 'household', index: 2 }, 'stationery-games': { sheet: 'household', index: 3 },
  fashion: { sheet: 'other', index: 0 }, footwear: { sheet: 'other', index: 1 },
  accessories: { sheet: 'other', index: 2 }, toys: { sheet: 'other', index: 3 },
  sports: { sheet: 'other', index: 4 }, 'pet-supplies': { sheet: 'other', index: 5 },
  automotive: { sheet: 'other', index: 6 },
  audio: { sheet: 'electronics', index: 0 }, workspace: { sheet: 'electronics', index: 1 },
  home: { sheet: 'electronics', index: 2 }, wearables: { sheet: 'electronics', index: 3 },
  everyday: { sheet: 'electronics', index: 4 },
};

export function categoryArtwork(slug: string): { fallbackUrl: string; spriteUrl: string; spriteIndex: number } {
  const cell = SUBCATEGORY_SPRITE_CELLS[slug];
  return {
    fallbackUrl: CATEGORY_GROUP_IMAGE_SLUGS.has(slug) ? `/assets/categories/${slug}.webp` : '',
    spriteUrl: cell ? `/assets/categories/subcategory-sprites/${cell.sheet}.webp` : '',
    spriteIndex: cell?.index ?? 0,
  };
}
