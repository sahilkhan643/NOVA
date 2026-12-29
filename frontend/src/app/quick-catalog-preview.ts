import { Product } from './product.model';

// Visual previews from the existing V31/V33 sample catalogue. These do not
// create database records and cannot be ordered.
type PreviewSpec = readonly [slug: string, name: string, root: string, category: string, price: number, tone: string];
const SPECS: readonly PreviewSpec[] = [
  ["farm-fresh-bananas", "Farm Fresh Bananas", "grocery-kitchen", "vegetables-fruits", 42, "gold"],
  ["sona-masoori-rice", "Sona Masoori Rice 1 kg", "grocery-kitchen", "atta-rice-dal", 89, "green"],
  ["creamy-dairy-milk", "Creamy Dairy Milk 500 ml", "grocery-kitchen", "dairy-bread-eggs", 34, "blue"],
  ["daily-wheat-bread", "Daily Wheat Bread", "grocery-kitchen", "bakery-biscuits", 45, "amber"],
  ["groundnut-cooking-oil", "Groundnut Cooking Oil 1 L", "grocery-kitchen", "oil-ghee-masala", 189, "orange"],
  ["crunchy-almond-granola", "Crunchy Almond Granola", "grocery-kitchen", "dry-fruits-cereals", 149, "plum"],
  ["farm-eggs-six-pack", "Farm Eggs 6 Pack", "grocery-kitchen", "dairy-bread-eggs", 62, "cream"],
  ["fragrant-garam-masala", "Fragrant Garam Masala", "grocery-kitchen", "oil-ghee-masala", 79, "red"],
  ["garden-fresh-spinach", "Garden Fresh Spinach", "grocery-kitchen", "vegetables-fruits", 28, "leaf"],
  ["ruby-red-tomatoes", "Ruby Red Tomatoes 500 g", "grocery-kitchen", "vegetables-fruits", 36, "coral"],
  ["classic-salted-chips", "Classic Salted Chips", "snacks-drinks", "chips-namkeen", 20, "yellow"],
  ["choco-chip-cookies", "Choco Chip Cookies", "snacks-drinks", "sweets-chocolates", 55, "brown"],
  ["sparkling-lemon-drink", "Sparkling Lemon Drink 300 ml", "snacks-drinks", "drinks-juices", 40, "lime"],
  ["mango-fruit-juice", "Mango Fruit Juice 1 L", "snacks-drinks", "drinks-juices", 95, "orange"],
  ["roasted-arabica-coffee", "Roasted Arabica Coffee", "snacks-drinks", "tea-coffee-health-drinks", 199, "coffee"],
  ["masala-instant-noodles", "Masala Instant Noodles", "snacks-drinks", "instant-food", 28, "red"],
  ["smooth-milk-chocolate", "Smooth Milk Chocolate", "snacks-drinks", "sweets-chocolates", 50, "cocoa"],
  ["multigrain-crackers", "Multigrain Crackers", "snacks-drinks", "chips-namkeen", 45, "wheat"],
  ["salted-popcorn", "Salted Popcorn", "snacks-drinks", "chips-namkeen", 39, "cream"],
  ["vanilla-ice-cream", "Vanilla Ice Cream Tub", "snacks-drinks", "ice-cream", 120, "mint"],
  ["fresh-linen-laundry-liquid", "Fresh Linen Laundry Liquid", "household-essentials", "cleaners-supplies", 210, "blue"],
  ["citrus-surface-cleaner", "Citrus Surface Cleaner", "household-essentials", "cleaners-supplies", 115, "lime"],
  ["soft-facial-tissues", "Soft Facial Tissues", "household-essentials", "home-lifestyle", 70, "cream"],
  ["clear-storage-box", "Clear Storage Box", "household-essentials", "home-lifestyle", 249, "sky"],
  ["warm-led-bulb", "Warm LED Bulb", "household-essentials", "electronics", 99, "gold"],
  ["ruled-notebook-set", "Ruled Notebook Set", "household-essentials", "stationery-games", 120, "blue"],
  ["gentle-dishwashing-liquid", "Gentle Dishwashing Liquid", "household-essentials", "cleaners-supplies", 85, "green"],
  ["kitchen-paper-towels", "Kitchen Paper Towels", "household-essentials", "cleaners-supplies", 95, "cream"],
  ["jasmine-floor-cleaner", "Jasmine Floor Cleaner", "household-essentials", "cleaners-supplies", 149, "plum"],
  ["closet-hanger-pack", "Closet Hanger Pack", "household-essentials", "home-lifestyle", 139, "teal"],
  ["everyday-cotton-tshirt", "Everyday Cotton T-shirt", "other-categories", "fashion", 399, "sky"],
  ["casual-canvas-sneakers", "Casual Canvas Sneakers", "other-categories", "footwear", 899, "coral"],
  ["commuter-backpack", "Commuter Backpack", "other-categories", "accessories", 799, "navy"],
  ["plush-bear-toy", "Plush Bear Toy", "other-categories", "toys", 499, "cream"],
  ["training-football", "Training Football", "other-categories", "sports", 599, "blue"],
  ["adult-dog-food", "Adult Dog Food 1 kg", "other-categories", "pet-supplies", 349, "brown"],
  ["steel-water-bottle", "Steel Water Bottle", "other-categories", "sports", 299, "teal"],
  ["classic-slim-wallet", "Classic Slim Wallet", "other-categories", "accessories", 449, "cocoa"],
  ["soft-cotton-towel-set", "Soft Cotton Towel Set", "other-categories", "home-lifestyle", 299, "mint"],
  ["travel-neck-pillow", "Travel Neck Pillow", "other-categories", "accessories", 499, "plum"],
  ["mini-bluetooth-speaker", "Mini Bluetooth Speaker", "electronics-technology", "audio", 1499, "navy"],
  ["ergonomic-wireless-mouse", "Ergonomic Wireless Mouse", "electronics-technology", "workspace", 799, "sky"],
  ["fast-wall-charger", "Fast Wall Charger", "electronics-technology", "everyday", 999, "cream"],
  ["braided-usb-c-cable", "Braided USB-C Cable", "electronics-technology", "everyday", 299, "coral"],
  ["hd-webcam", "HD Webcam", "electronics-technology", "workspace", 1899, "blue"],
  ["compact-usb-c-hub", "Compact USB-C Hub", "electronics-technology", "workspace", 1299, "silver"],
  ["pocket-ssd-drive", "Pocket SSD Drive", "electronics-technology", "workspace", 4999, "plum"],
  ["clip-on-desk-light", "Clip-on Desk Light", "electronics-technology", "workspace", 699, "gold"],
  ["quiet-wireless-keyboard", "Quiet Wireless Keyboard", "electronics-technology", "workspace", 1799, "teal"],
  ["magnetic-phone-stand", "Magnetic Phone Stand", "electronics-technology", "everyday", 599, "navy"],
];

const previews: Product[] = SPECS.map(([slug, name, root, category, price, tone], index) => ({
  id: -1000 - index, slug, name, brand: 'NOVA Sample', category, price, currency: 'INR',
  description: 'Illustrative catalogue preview. Availability and price are not verified.',
  featureSummary: null, inStock: false, ratingAverage: null, reviewCount: null,
  demoRecord: true, imageTone: tone, active: true,
  imageUrl: `/assets/products/quick-catalog/original-sheets/${root}.png`,
  imageAltText: `Illustration of ${name}`, imageSourceType: 'LICENSED_ILLUSTRATIVE',
  imageSourceReference: 'Existing NOVA sample catalogue artwork',
  imageVerified: false, imageIllustrative: true, imageUsageRightsConfirmed: true,
  imageUploadedAt: null, imageStatus: 'ACTIVE',
}));

export function quickCatalogPreviews(category: string): Product[] {
  return previews.filter((_, index) => SPECS[index][2] === category || SPECS[index][3] === category);
}
