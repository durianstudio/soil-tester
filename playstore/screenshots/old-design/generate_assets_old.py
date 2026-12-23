from PIL import Image, ImageDraw, ImageFont
import os

os.makedirs("playstore", exist_ok=True)

# --- Play Store Icon (512x512) ---
icon = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
draw = ImageDraw.Draw(icon)

# Background circle - green gradient effect
for i in range(256, 0, -1):
    r = int(256 - i)
    g1 = min(255, 100 + r)
    g2 = min(255, 50 + r)
    color = (30 + r // 4, g1, 30 + r // 6, 255)
    draw.ellipse([256 - i, 256 - i, 256 + i, 256 + i], fill=color)

# Solid green background
draw.rounded_rectangle([20, 20, 492, 492], radius=100, fill=(46, 125, 50, 255))

# Display unit body
draw.rounded_rectangle([150, 80, 362, 240], radius=20, fill=(255, 255, 255, 255))

# Screen
draw.rounded_rectangle([165, 95, 347, 220], radius=10, fill=(30, 80, 30, 255))

# Screen reading lines
draw.line([(185, 130), (240, 130)], fill=(100, 220, 100, 255), width=3)
draw.line([(185, 150), (260, 150)], fill=(100, 220, 100, 255), width=3)
draw.line([(185, 170), (230, 170)], fill=(100, 220, 100, 255), width=3)
draw.line([(185, 190), (250, 190)], fill=(100, 220, 100, 255), width=3)

# Green indicator dot
draw.ellipse([300, 140, 330, 170], fill=(76, 175, 80, 255))

# Left probe
draw.polygon([(195, 240), (225, 240), (225, 340), (215, 380), (205, 380), (195, 340)], fill=(220, 220, 220, 255))
# Left probe tip
draw.polygon([(205, 380), (215, 380), (210, 410)], fill=(180, 180, 180, 255))
# Left sensor band
draw.rectangle([195, 290, 225, 310], fill=(76, 175, 80, 255))

# Right probe
draw.polygon([(287, 240), (317, 240), (317, 340), (307, 380), (297, 380), (287, 340)], fill=(220, 220, 220, 255))
# Right probe tip
draw.polygon([(297, 380), (307, 380), (302, 410)], fill=(180, 180, 180, 255))
# Right sensor band
draw.rectangle([287, 290, 317, 310], fill=(76, 175, 80, 255))

# Soil ground wave
soil_points = []
for x in range(60, 453):
    import math
    y = 410 + 15 * math.sin((x - 60) * math.pi / 80) + 5 * math.sin((x - 60) * math.pi / 40)
    soil_points.append((x, y))
soil_points.append((452, 470))
soil_points.append((60, 470))
draw.polygon(soil_points, fill=(139, 90, 43, 200))

icon.save("playstore/play-store-icon.png")
print("Play Store icon saved (512x512)")


# --- Feature Graphic (1024x500) ---
feat = Image.new("RGB", (1024, 500), (46, 125, 50))
fd = ImageDraw.Draw(feat)

# Gradient background
for y in range(500):
    r = int(30 + y * 0.03)
    g = int(100 + y * 0.1)
    b = int(30 + y * 0.02)
    fd.line([(0, y), (1024, y)], fill=(r, g, b))

# Soil wave at bottom
soil_pts = []
for x in range(0, 1025):
    import math
    y = 420 + 20 * math.sin(x * math.pi / 120) + 10 * math.sin(x * math.pi / 60)
    soil_pts.append((x, int(y)))
soil_pts.append((1024, 500))
soil_pts.append((0, 500))
fd.polygon(soil_pts, fill=(101, 67, 33))

# App name text
try:
    title_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 72)
    sub_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 28)
    desc_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 22)
except:
    title_font = ImageFont.load_default()
    sub_font = ImageFont.load_default()
    desc_font = ImageFont.load_default()

fd.text((80, 100), "Soil Tester", fill=(255, 255, 255), font=title_font)
fd.text((80, 185), "7-in-1 USB-C Soil Sensor Reader", fill=(200, 230, 200), font=sub_font)

# Feature bullets
features = [
    "pH · Moisture · Temperature · EC · N · P · K",
    "GPS-tagged readings with map view",
    "Export to CSV & PDF reports",
]
y_pos = 250
for f in features:
    fd.text((100, y_pos), "●  " + f, fill=(220, 255, 220), font=desc_font)
    y_pos += 38

# Mini device illustration on right side
fd.rounded_rectangle([720, 80, 920, 320], radius=15, fill=(255, 255, 255, 255))
fd.rounded_rectangle([735, 95, 905, 280], radius=8, fill=(30, 80, 30))

# Screen content lines
for i, ly in enumerate([120, 145, 170, 195, 220, 245]):
    w = [130, 110, 150, 90, 120, 100][i]
    fd.line([(755, ly), (755 + w, ly)], fill=(100, 220, 100), width=2)

# Dot
fd.ellipse([870, 160, 890, 180], fill=(76, 175, 80))

# Probes
fd.rectangle([770, 320, 790, 390], fill=(200, 200, 200))
fd.polygon([(775, 390), (785, 390), (780, 410)], fill=(160, 160, 160))
fd.rectangle([850, 320, 870, 390], fill=(200, 200, 200))
fd.polygon([(855, 390), (865, 390), (860, 410)], fill=(160, 160, 160))

# Sensor bands
fd.rectangle([770, 350, 790, 365], fill=(76, 175, 80))
fd.rectangle([850, 350, 870, 365], fill=(76, 175, 80))

# The feature graphic now comes from make_store_assets.py (Linang design); saving here would overwrite it.
# feat.save("playstore/feature-graphic.png")
print("Feature graphic skipped (see make_store_assets.py)")

print("\nAll assets generated in playstore/ directory")
