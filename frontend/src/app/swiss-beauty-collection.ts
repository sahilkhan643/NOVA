export type SwissBeautyProduct = {
  name: string;
  imageUrl: string;
  productUrl: string;
  badge?: 'BestSeller' | 'New' | 'Trending';
  shades: number;
  benefits: string[];
  rating: number | null;
  reviews: number | null;
  price: number;
  couponPrice: number | null;
  originalPrice?: number;
  discount?: string;
  prepaidPrice?: number;
  available: boolean;
  colorTags: string[];
};

const cdn = 'https://swissbeauty.in/cdn/shop';
const productPage = (slug: string) => `https://swissbeauty.in/products/${slug}`;

// Product names, displayed prices, ratings and image URLs are taken from the
// public Swiss Beauty Foundation collection page. Prices and stock can change.
export const SWISS_BEAUTY_FOUNDATION_PRODUCTS: SwissBeautyProduct[] = [
  {
    name: 'High Performance Foundation', imageUrl: `${cdn}/files/FOP3SWATCH.jpg?v=1748634780&width=520`, productUrl: productPage('high-coverage-foundation-classic-ivory-sb-05-05'),
    badge: 'BestSeller', shades: 9, benefits: ['Buildable Coverage', 'Lightweight', 'Non Creasing', 'Water Resistant', 'Blendable', 'With Niacinamide'], rating: 4.81, reviews: 79, price: 429, couponPrice: 279, available: true, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Foundation Blender Brush', imageUrl: `${cdn}/files/Artboard1_29bab9af-83ea-4d91-a957-da5dacc3f8a4.png?v=1748634095&width=520`, productUrl: productPage('foundation-blender-brush-sb-f01-6'),
    badge: 'New', shades: 1, benefits: ['Soft Bristles', 'Durable'], rating: 4.75, reviews: 20, price: 349, couponPrice: 227, available: true, colorTags: ['Black'],
  },
  {
    name: 'Primer Mousse Foundation', imageUrl: `${cdn}/files/01_7.jpg?v=1791970304&width=520`, productUrl: productPage('primer-mousse-foundation-beige-sb-505-06'),
    badge: 'BestSeller', shades: 10, benefits: ['Primer + Foundation', 'Matte Finish'], rating: 4.88, reviews: 137, price: 499, couponPrice: 324, available: true, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Daily Wear Lightweight Foundation', imageUrl: `${cdn}/files/SB-502_FOP_01_A.png?v=1748634533&width=520`, productUrl: productPage('daily-wear-lightweight-foundation-swiss-beauty-cosmetics'),
    badge: 'BestSeller', shades: 6, benefits: ['Medium Coverage', 'With Vitamin C', 'Blendable'], rating: 4.87, reviews: 15, price: 329, couponPrice: 214, available: true, colorTags: ['Beige'],
  },
  {
    name: 'Shiny Pearl BB Foundation', imageUrl: `${cdn}/products/1_2a965d70-cdac-48b5-95bd-dbdb0e409e43.jpg?v=1748634764&width=520`, productUrl: productPage('shiny-pearl-bb-foundation-1-sb-8672-01'),
    badge: 'BestSeller', shades: 6, benefits: ['Sheer Coverage', 'Hydrating', 'With Niacinamide'], rating: 4.93, reviews: 75, price: 229, couponPrice: 149, available: false, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Select Super Radiant Skin Tint', imageUrl: `${cdn}/files/SBS-1581_01CreamyGlow_30eb01b5-ae23-4f20-8553-269ecc03df70.jpg?v=1748632676&width=520`, productUrl: productPage('select-super-radiant-skin-tint'),
    badge: 'BestSeller', shades: 4, benefits: ['Sheer Coverage', 'Dewy Finish', 'Hydrating', 'With Hyaluronic Acid'], rating: 5, reviews: 22, price: 590, couponPrice: 443, available: true, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Flawless Complexion Foundation', imageUrl: `${cdn}/products/SB-511_RoseIvory_A.jpg?v=1748634056&width=520`, productUrl: productPage('flawless-complexion-foundation'),
    badge: 'Trending', shades: 6, benefits: ['Moisturizing', 'Flawless'], rating: 5, reviews: 11, price: 229, couponPrice: 149, available: false, colorTags: ['Beige', 'Pink'],
  },
  {
    name: 'Select Game Changer Serum Foundation', imageUrl: `${cdn}/files/SB-1580_FOP_with_Swatch_01_Creamy_Vanilla.jpg?v=1770286271&width=520`, productUrl: productPage('swiss-beauty-select-game-changer-serum-foundation'),
    badge: 'New', shades: 8, benefits: ['Lightweight', 'Dewy Finish', 'Medium Coverage', 'With Humectants'], rating: 5, reviews: 41, price: 750, couponPrice: 563, available: true, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Professional Face & Eye Brush Set', imageUrl: `${cdn}/files/fopweb.jpg?v=1756900462&width=520`, productUrl: productPage('professional-face-eye-brush-set-makeup-kit'),
    shades: 1, benefits: ['Pack Of 6', 'Durable', 'Soft Bristles'], rating: 4.78, reviews: 27, price: 714, couponPrice: null, originalPrice: 1099, discount: '35% Off', prepaidPrice: 678, available: false, colorTags: ['Black'],
  },
  {
    name: 'Primer & Foundation', imageUrl: `${cdn}/products/SB-510_01D.jpg?v=1748634129&width=520`, productUrl: productPage('primer-foundation-sb-510'),
    shades: 4, benefits: ['Prime + Cover', 'Lightweight'], rating: 5, reviews: 1, price: 674, couponPrice: 438, originalPrice: 899, discount: '25% Off', available: false, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Magic Cushion Foundation', imageUrl: `${cdn}/products/SB-508_01C.jpg?v=1748634063&width=520`, productUrl: productPage('swiss-beauty-magic-cushion-foundation-01'),
    shades: 1, benefits: ['Buildable Coverage', 'Hydrating'], rating: 4.83, reviews: 12, price: 499, couponPrice: 324, available: false, colorTags: ['Beige'],
  },
  {
    name: 'Cover & Blend Foundation', imageUrl: `${cdn}/products/SB-515-a1.png?v=1748633743&width=520`, productUrl: productPage('cover-blend-foundation-stick'),
    shades: 6, benefits: ['Full Coverage', 'Matte Finish'], rating: 4.83, reviews: 12, price: 449, couponPrice: 292, available: false, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Select High On Cover Powder Foundation', imageUrl: `${cdn}/files/SB-427_01TruePorcelain.jpg?v=1748632616&width=520`, productUrl: productPage('select-high-on-cover-powder-foundation'),
    badge: 'BestSeller', shades: 6, benefits: ['Soft Matte', 'High Coverage', 'Smooth Blur'], rating: null, reviews: null, price: 650, couponPrice: 488, available: true, colorTags: ['Beige'],
  },
  {
    name: 'Studio Finish Foundation', imageUrl: `${cdn}/products/SB-506_01C_1eb3c018-950f-451f-b89f-beb087c14f42.jpg?v=1748634078&width=520`, productUrl: productPage('swiss-beauty-full-coverage-foundation-studio-finish-01'),
    badge: 'BestSeller', shades: 6, benefits: ['Dewy Finish', 'Full Coverage'], rating: 4.95, reviews: 43, price: 949, couponPrice: 617, available: false, colorTags: ['Beige', 'Pink'],
  },
  {
    name: 'Pearl Illuminator Makeup Base', imageUrl: `${cdn}/files/SB-501-01B_1.jpg?v=1770194754&width=520`, productUrl: productPage('pearl-illuminator-makeup-base-swiss-beauty-cosmetics'),
    badge: 'BestSeller', shades: 2, benefits: ['Luminous', 'Glow Moisturising', 'With Niacinamide'], rating: 4.79, reviews: 186, price: 329, couponPrice: 214, available: false, colorTags: ['Pink', 'Gold'],
  },
  {
    name: 'Matte Maxx Cover Foundation', imageUrl: `${cdn}/files/SB-1584-01-Fair-Warm.jpg?v=1748632635&width=520`, productUrl: productPage('matte-maxx-cover-foundation'),
    shades: 6, benefits: ['Max Matte', 'Oil Control', 'Blurred Base'], rating: 5, reviews: 1, price: 349, couponPrice: 227, available: false, colorTags: ['Beige'],
  },
  {
    name: 'Satin Finish Panstick Foundation', imageUrl: `${cdn}/products/sb-1513_1_01.jpg?v=1748633517&width=520`, productUrl: productPage('satin-finish-panstick-foundation'),
    badge: 'New', shades: 8, benefits: ['Full Coverage', 'Blendable', 'Dewy Finish'], rating: 4.91, reviews: 22, price: 369, couponPrice: null, available: false, colorTags: ['Beige', 'Nude'],
  },
  {
    name: 'Airbrush Foundation', imageUrl: `${cdn}/products/B.jpg?v=1748633771&width=520`, productUrl: productPage('swiss-beauty-airbrush-finish-full-coverage-foundation'),
    badge: 'BestSeller', shades: 9, benefits: ['Waterproof', 'With Hyaluronic Acid'], rating: 4.93, reviews: 161, price: 599, couponPrice: 389, available: true, colorTags: ['Beige'],
  },
  {
    name: 'Full Coverage Foundation SPF 50 PA++++', imageUrl: `${cdn}/files/1__Porcelain.jpg?v=1795505697&width=520`, productUrl: productPage('full-coverage-foundation-spf-50-pa'),
    badge: 'New', shades: 10, benefits: ['SPF50 PA++++', '16-Hour Stay', 'Lightweight'], rating: null, reviews: null, price: 399, couponPrice: 259, available: true, colorTags: ['Beige'],
  },
];

export const SWISS_BEAUTY_FILTERS = {
  coverage: ['Buildable Coverage', 'Sheer Coverage', 'Medium Coverage', 'Full Coverage', 'High Coverage'],
  finish: ['Matte Finish', 'Dewy Finish', 'Soft Matte'],
  color: ['Beige', 'Black', 'Brown', 'Coral', 'Gold', 'Golden', 'Green', 'Grey', 'Maroon', 'Multi-Color', 'Nude', 'Orange', 'Peach', 'Pink', 'Purple', 'Red', 'Silver', 'Transparent'],
} as const;

export type SwissBeautyFacet = keyof typeof SWISS_BEAUTY_FILTERS;
