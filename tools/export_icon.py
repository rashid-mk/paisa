"""Export the simple filled paths of Paisa's launcher vector for Fastlane."""
from pathlib import Path
import xml.etree.ElementTree as ET
import gi
gi.require_version('GdkPixbuf', '2.0')
from gi.repository import GdkPixbuf

root = Path(__file__).resolve().parents[1]
vector = ET.parse(root / 'app/src/main/res/drawable/wallet_front.xml').getroot()
ns = '{http://schemas.android.com/apk/res/android}'
svg = ET.Element('svg', xmlns='http://www.w3.org/2000/svg', width='512', height='512',
                 viewBox="18 18 72 72")
colour = ET.parse(root / 'app/src/main/res/values/colors.xml').find("color[@name='launcher_lime']").text
ET.SubElement(svg, 'rect', x='18', y='18', width='72', height='72', fill=colour)
for path in vector:
    assert path.tag == 'path'
    ET.SubElement(svg, 'path', d=path.attrib[ns+'pathData'], fill=path.attrib[ns+'fillColor'])
loader = GdkPixbuf.PixbufLoader.new_with_type('svg')
loader.write(ET.tostring(svg))
loader.close()
loader.get_pixbuf().savev(str(root / 'fastlane/metadata/android/en-US/images/icon.png'), 'png', [], [])
