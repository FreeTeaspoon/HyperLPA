"""Build the 60 Hz language animation atlas from Nexio Schedule's language.json."""

from pathlib import Path

from PIL import Image
from rlottie_python import LottieAnimation

HERE = Path(__file__).resolve().parent
RES = HERE.parents[1] / "app/src/main/res/drawable-nodpi"
SIZE = 210  # 70 dp at xxhdpi
animation = LottieAnimation.from_file(str(HERE / "language.json"))
atlas = Image.new("RGBA", (8 * SIZE, 7 * SIZE))
# Frames 0–12 are transparent and 68–70 hold the same final globe.
for index in range(56):
    frame = animation.render_pillow_frame(frame_num=13 + index, width=SIZE, height=SIZE)
    # rlottie returns premultiplied pixels. Use the alpha channel as a tintable mask.
    mask = Image.new("RGBA", frame.size, "white")
    mask.putalpha(frame.getchannel("A"))
    atlas.paste(mask, (SIZE * (index % 8), SIZE * (index // 8)))
atlas.save(RES / "onboarding_globe.webp", lossless=True, method=6)
