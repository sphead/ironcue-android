from brand import *
from PIL import Image
A = "/home/claude/RepWise-iOS/App/Resources/Assets.xcassets"
render(tile_svg(1024, rx=0), "/tmp/ic.png")
Image.open("/tmp/ic.png").convert("RGB").save(f"{A}/AppIcon.appiconset/AppIcon-1024.png")
for k, sc in [(1, 0.9), (2, 1.8), (3, 2.7)]:
    sv, W, H = lockup_svg(sc, True); render(sv, f"{A}/LaunchLogo.imageset/LaunchLogo@{k}x.png")
print(W*0.9, H*0.9)
