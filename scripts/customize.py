from pathlib import Path
import xml.etree.ElementTree as ET
from PIL import Image
import re
root = Path('decoded')
# Update only the displayed application label in all localized string resources.
for p in (root/'res').glob('values*/strings.xml'):
    try:
        tree = ET.parse(p)
    except Exception:
        continue
    changed = False
    for e in tree.getroot().iter('string'):
        if e.attrib.get('name') in {'app_name', 'application_name'}:
            e.text = 'HICHAMTV'; changed = True
    if changed:
        tree.write(p, encoding='utf-8', xml_declaration=True)
# Replace launcher icon PNGs only; preserve dimensions and filenames.
logo = Image.open('assets/hichamtv-logo.png').convert('RGBA')
count = 0
for folder in (root/'res').glob('mipmap*'):
    if not folder.is_dir():
        continue
    for p in folder.glob('*.png'):
        if re.search(r'(ic_launcher|launcher)', p.stem, re.I):
            try:
                with Image.open(p) as old:
                    size = old.size
                logo.resize(size, Image.Resampling.LANCZOS).save(p)
                count += 1
            except Exception:
                pass
if count == 0:
    raise SystemExit('No launcher PNGs found; refusing to create a misleading build.')
print(f'Updated launcher PNGs: {count}')
