"""Build small, original documents used to verify InkFolio's offline parsers.

Run with the workspace's bundled Python (Pillow, python-docx and pypdf are required).
The files are samples, not application assets: nothing here is installed unless pushed to a
device or imported explicitly.
"""
from __future__ import annotations

import io
import shutil
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from docx import Document
from docx.shared import Pt

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "tools" / "reading-samples"
ART = ROOT / "app" / "src" / "main" / "assets" / "demo" / "sea_of_ink"
FONT = Path(r"C:\Windows\Fonts\msyh.ttc")


def font(size: int):
    return ImageFont.truetype(str(FONT), size) if FONT.exists() else ImageFont.load_default()


def make_epub(path: Path) -> None:
    container = """<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>"""
    opf = """<?xml version="1.0" encoding="utf-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">urn:inkfolio:sample:star-notes</dc:identifier>
    <dc:title>星海手记</dc:title><dc:creator>沈观澜</dc:creator><dc:language>zh-CN</dc:language>
  </metadata>
  <manifest>
    <item id="c1" href="text/chapter1.xhtml" media-type="application/xhtml+xml"/>
    <item id="c2" href="text/chapter2.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine><itemref idref="c1"/><itemref idref="c2"/></spine>
</package>"""
    c1 = """<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>观测站</title></head><body>
<h1>第一章 云上观测站</h1>
<p>天文台建在山脊最高处，白色圆顶像一枚遗落在松林上的月亮。每年初冬，第一批观测员会带着热茶和星图，沿着木栈道走上来。</p>
<p>“今晚的风很干净。”值夜的老人把目镜擦了三遍，又把记录簿翻到新的一页。他总说，星星不会催促任何人，所以人也不必急着读懂它。</p>
<p>我在最靠窗的桌前坐下。玻璃外，银河正沿着山脊缓缓升起，像一条没有人知道终点的河流。</p>
<h2>一、第一束光</h2>
<p>零点十七分，仪器捕捉到一束微弱而规律的脉冲。它不像任何已知的灯塔，也没有留下发信人的名字。</p>
</body></html>"""
    c2 = """<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>回信</title></head><body>
<h1>第二章 寄往远方</h1>
<p>我们用同一个频率回复了三遍，内容只有一句话：这里是云上观测站，今夜有雪，灯还亮着。</p>
<p>黎明前，山间的雾漫过栏杆。记录纸上的曲线安静地延伸，直到被第一缕晨光染成淡金色。</p>
<p>我想，无论有没有回信，我们都已经在这片星空里留下了自己的坐标。</p>
</body></html>"""
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("mimetype", "application/epub+zip", compress_type=zipfile.ZIP_STORED)
        z.writestr("META-INF/container.xml", container)
        z.writestr("OEBPS/content.opf", opf)
        z.writestr("OEBPS/text/chapter1.xhtml", c1)
        z.writestr("OEBPS/text/chapter2.xhtml", c2)


def make_docx(path: Path) -> None:
    doc = Document()
    doc.core_properties.title = "林中书信"
    doc.core_properties.author = "周野"
    doc.add_heading("第一章 林中小屋", level=1)
    for para in [
        "雨停以后，松针上的水珠一颗颗落在屋檐上。我把行李放在门边，听见屋里有人拨动了炉火。",
        "“远道而来的客人，先烤烤手吧。”说话的人递来一只旧瓷杯，杯沿画着一片很淡的绿叶。",
        "我们围着火炉读完各自的旅途：有人从海边来，有人穿过草原，也有人只是为了躲一场雨，才推开了这扇门。",
    ]:
        doc.add_paragraph(para)
    doc.add_heading("第二章 清晨的邮差", level=1)
    for para in [
        "清晨，一位背着帆布包的邮差敲响木窗。他送来一封没有邮票的信，信封上只画着一棵银杏。",
        "信里写着：“如果你在森林里遇见一盏为你亮着的灯，请替我向它道谢。”",
        "炉火噼啪作响，窗外的山路渐渐明亮起来。",
    ]:
        doc.add_paragraph(para)
    doc.save(path)


def make_rtf(path: Path) -> None:
    def hexed(text: str) -> str:
        return "".join(f"\\'{b:02x}" for b in text.encode("gb18030"))

    # Codepage 936 covers both Chinese GBK bytes and the ASCII RTF control syntax.
    body = hexed("第一章 山谷来信") + "\\par " + hexed(
        "傍晚的风带着松脂的香气。我在窗边展开信纸，看见墨迹被夕阳照得发亮。"
    ) + "\\par " + hexed("信里没有署名，只有一句：愿你今日平安。")
    rtf = "{\\rtf1\\ansi\\ansicpg936\\deff0{\\fonttbl{\\f0\\fnil\\fcharset134 SimSun;}}\\f0\\fs24 " + body + "}"
    path.write_text(rtf, encoding="ascii")


def make_pdf(path: Path) -> None:
    pages = []
    for i, name in enumerate(["03.png", "04.png"], start=1):
        im = Image.open(ART / name).convert("RGB")
        d = ImageDraw.Draw(im)
        d.rounded_rectangle((26, 30, 260, 90), radius=18, fill=(10, 20, 32), outline=(245, 193, 121), width=2)
        d.text((46, 43), f"A4 演示页 · 上 / {i}", font=font(24), fill=(245, 225, 185))
        pages.append(im)
    # A4-ish 840x1180 pages. The reader automatically splits each portrait PDF page into
    # upper/lower logical pages, so these two pages produce four readable pages.
    pages[0].save(path, "PDF", resolution=72.0, save_all=True, append_images=pages[1:], title="Portrait PDF sample")


def make_tall_image(path: Path) -> None:
    w, h = 720, 1920
    im = Image.new("RGB", (w, h), "#10202c")
    d = ImageDraw.Draw(im)
    for y in range(0, h, 4):
        t = y / h
        c = (int(12 + 28 * t), int(29 + 72 * t), int(55 + 78 * t))
        d.rectangle((0, y, w, y + 4), fill=c)
    # subtle moon and horizon, then clearly different upper/lower compositions
    d.ellipse((440, 126, 620, 306), fill="#f1d494")
    d.polygon([(0, 900), (125, 790), (250, 865), (380, 740), (550, 860), (720, 760), (720, 1000), (0, 1000)], fill="#18374b")
    d.rectangle((0, 960, w, 1040), fill="#0b1823")
    d.text((48, 95), "竖 页 自 动 分 屏", font=font(56), fill="#f5e6c8")
    d.text((52, 186), "上半页  ·  01 / 02", font=font(34), fill="#d9b77f")
    d.text((52, 310), "夜空与远山先入眼，", font=font(34), fill="#e8e0cd")
    d.text((52, 362), "下一页接着读下方的故事。", font=font(34), fill="#e8e0cd")
    d.rounded_rectangle((70, 1030, 650, 1710), radius=34, fill="#f3e6cb")
    d.text((106, 1080), "下半页  ·  02 / 02", font=font(34), fill="#a05a32")
    d.text((106, 1160), "一只纸船越过晨雾，", font=font(42), fill="#233b4e")
    d.text((106, 1226), "沿岸的灯塔依次亮起。", font=font(42), fill="#233b4e")
    d.line((106, 1320, 610, 1320), fill="#d6b585", width=3)
    for i, line in enumerate(["墨色正好，风从远山来。", "请把它读给晚归的人。", "故事将会在下个渡口续写。"]):
        d.text((106, 1370 + i * 70), line, font=font(36), fill="#365263")
    im.save(path)


def make_cbz(path: Path) -> None:
    with zipfile.ZipFile(path, "w", zipfile.ZIP_STORED) as z:
        for name in ["01.png", "02.png", "03.png", "04.png"]:
            z.write(ART / name, name)


def main() -> None:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    make_epub(OUT / "star-notes.epub")
    make_docx(OUT / "forest-letters.docx")
    make_rtf(OUT / "valley-letter.rtf")
    make_pdf(OUT / "portrait-pages.pdf")
    make_tall_image(OUT / "tall-vertical-art.png")
    make_cbz(OUT / "ink-archive.cbz")
    (OUT / "plain-chinese.txt").write_bytes(
        ("序章\n\n山城的清晨总从雾里开始。\n\n第一章 灯下\n\n" + "我把书翻到昨天的页码，发现夹在里面的银杏叶已经干透。\n\n" * 8).encode("gb18030")
    )
    for f in sorted(OUT.iterdir()):
        print(f"{f.name:26s} {f.stat().st_size:8d} bytes")


if __name__ == "__main__":
    main()
