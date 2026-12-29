#!/usr/bin/env python3
"""Extract NOVA Beauty visual assets from the user's supplied reference PNG.

Crops are pixel copies made with Pillow: no resizing, filters, or generated pixels.
"""
from __future__ import annotations
import argparse, csv, hashlib, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

CROPS = [
    ('hero-right.png','Hero',613,178,1200,620,''),
    ('spotlight-swiss.png','Spotlight',0,1550,594,2346,''),
    ('spotlight-dot-key.png','Spotlight',606,1550,1200,1884,''),
    ('spotlight-pilgrim.png','Spotlight',606,2017,1200,2351,''),
    ('tribe-makeup.png','Categories',0,2558,293,2940,''),
    ('tribe-skincare.png','Categories',304,2558,603,2940,''),
    ('tribe-haircare.png','Categories',607,2644,901,2940,'Top edge trimmed to remove viewer controls.'),
    ('tribe-fragrance.png','Categories',906,2558,1200,2940,''),
    ('luxury-flatlay.png','Luxury',18,3141,1200,3763,''),
    ('kbeauty-model-pink.png','K-Beauty',0,3971,391,4285,''),
    ('kbeauty-model-white.png','K-Beauty',403,3971,795,4285,''),
    ('kbeauty-green-tea.png','K-Beauty',808,3971,1200,4285,''),
    ('homegrown-mars.png','Homegrown',0,4350,592,4626,''),
    ('homegrown-kay.png','Homegrown',610,4350,1200,4626,'Share/save viewer overlay remains over artwork; removing it would cut into model/campaign.'),
    ('product-swiss-concealer.png','Products',33,5063,576,5582,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-dot-key-sunscreen.png','Products',618,5063,1040,5582,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-mars-lipstick.png','Products',33,5959,576,6484,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-pilgrim-serum.png','Products',618,5959,1182,6484,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-maybelline-mascara.png','Products',33,6824,576,7364,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-minimalist-serum.png','Products',618,6824,1182,7364,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-sugar-lipstick.png','Products',33,7659,576,8185,'Crop starts below the discount/wishlist row and inside the photo border.'),
    ('product-bella-vita-perfume.png','Products',618,7659,1182,8185,'Crop starts below the discount/wishlist row and inside the photo border.'),
]
R2_KEYS = {
    'hero-right.png':'beauty/hero/hero-right.png',
    'spotlight-swiss.png':'beauty/spotlight/spotlight-swiss.png',
    'spotlight-dot-key.png':'beauty/spotlight/spotlight-dot-key.png',
    'spotlight-pilgrim.png':'beauty/spotlight/spotlight-pilgrim.png',
    'tribe-makeup.png':'beauty/categories/tribe-makeup.png',
    'tribe-skincare.png':'beauty/categories/tribe-skincare.png',
    'tribe-haircare.png':'beauty/categories/tribe-haircare.png',
    'tribe-fragrance.png':'beauty/categories/tribe-fragrance.png',
    'luxury-flatlay.png':'beauty/luxury/luxury-flatlay.png',
    'kbeauty-model-pink.png':'beauty/k-beauty/kbeauty-model-pink.png',
    'kbeauty-model-white.png':'beauty/k-beauty/kbeauty-model-white.png',
    'kbeauty-green-tea.png':'beauty/k-beauty/kbeauty-green-tea.png',
    'homegrown-mars.png':'beauty/homegrown/homegrown-mars.png',
    'homegrown-kay.png':'beauty/homegrown/homegrown-kay.png',
    'product-swiss-concealer.png':'beauty/products/product-swiss-concealer.png',
    'product-dot-key-sunscreen.png':'beauty/products/product-dot-key-sunscreen.png',
    'product-mars-lipstick.png':'beauty/products/product-mars-lipstick.png',
    'product-pilgrim-serum.png':'beauty/products/product-pilgrim-serum.png',
    'product-maybelline-mascara.png':'beauty/products/product-maybelline-mascara.png',
    'product-minimalist-serum.png':'beauty/products/product-minimalist-serum.png',
    'product-sugar-lipstick.png':'beauty/products/product-sugar-lipstick.png',
    'product-bella-vita-perfume.png':'beauty/products/product-bella-vita-perfume.png',
}

def main() -> None:
    parser=argparse.ArgumentParser()
    parser.add_argument('source',type=Path)
    parser.add_argument('--assets',type=Path,default=Path('frontend/src/assets/beauty-reference'))
    parser.add_argument('--docs',type=Path,default=Path('docs/beauty-reference-assets'))
    args=parser.parse_args()
    source=args.source.resolve(); assets=args.assets; docs=args.docs
    im=Image.open(source).convert('RGB')
    if im.size != (1200,8488): raise SystemExit(f'Expected original 1200x8488 PNG; got {im.size}')
    assets.mkdir(parents=True,exist_ok=True); docs.mkdir(parents=True,exist_ok=True)
    rows=[]; thumbs=[]
    for filename,section,x1,y1,x2,y2,note in CROPS:
        crop=im.crop((x1,y1,x2,y2))
        target=assets/filename; crop.save(target,format='PNG',compress_level=6)
        digest=hashlib.sha256(target.read_bytes()).hexdigest()
        rows.append({'asset_filename':filename,'section':section,'source_reference':str(source),
          'source_width':im.width,'source_height':im.height,'crop_x1':x1,'crop_y1':y1,'crop_x2':x2,'crop_y2':y2,
          'extracted_width':crop.width,'extracted_height':crop.height,'file_size_bytes':target.stat().st_size,
          'sha256':digest,'target_r2_object_key':R2_KEYS[filename],'notes':note})
        thumbs.append((filename,crop.copy()))
    with (docs/'asset-manifest.csv').open('w',newline='',encoding='utf-8') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
    (docs/'asset-manifest.json').write_text(json.dumps(rows,indent=2,ensure_ascii=False)+'\n')
    cols=4; cw,ch=280,230; rows_n=(len(thumbs)+cols-1)//cols
    sheet=Image.new('RGB',(cols*cw,rows_n*ch),'#f7f2f4'); d=ImageDraw.Draw(sheet)
    try: font=ImageFont.truetype('/System/Library/Fonts/Supplemental/Arial.ttf',14)
    except OSError: font=ImageFont.load_default()
    for i,(name,crop) in enumerate(thumbs):
        x=(i%cols)*cw+8; y=(i//cols)*ch+8; box=(x,y,x+cw-16,y+ch-42)
        display=crop.copy(); display.thumbnail((box[2]-box[0],box[3]-box[1]),Image.Resampling.LANCZOS)
        dx=box[0]+((box[2]-box[0])-display.width)//2;dy=box[1]+((box[3]-box[1])-display.height)//2
        sheet.paste(display,(dx,dy));d.text((x,y+ch-30),name,fill='#211a1d',font=font)
    sheet.save(docs/'contact-sheet.jpg',quality=90,optimize=True)
    print(f'Extracted {len(rows)} original-pixel PNG crops from {im.width}x{im.height}.')
    print(f'Assets: {assets.resolve()}')
    print(f'Contact sheet: {(docs/"contact-sheet.jpg").resolve()}')
    print(f'Manifest: {(docs/"asset-manifest.csv").resolve()}')
    print('All crop SHA-256 digests recorded; no image filters or generated pixels used.')

if __name__=='__main__': main()
