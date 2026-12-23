"""Add Cyrillic to Aroma's static Latin cuts with fontTools 4.68.

Run after build_fonts.py: python3 -I add_cyrillic.py <Google Fonts sources> <Latin cuts> <output dir>
Use the variable TTFs from ofl/sourceserif4 and ofl/golostext in google/fonts.
"""
from io import BytesIO
from pathlib import Path
import sys

from fontTools import subset
from fontTools.merge import Merger
from fontTools.ttLib import TTFont
from fontTools.ttLib.scaleUpem import scale_upem
from fontTools.varLib.instancer import instantiateVariableFont


def extend(filename, family, weight, size=None, italic=False):
    path = latin / (filename + ".ttf")
    base = TTFont(path)
    axes = {"wght": weight}
    source = "GolosText[wght].ttf"
    if size:
        axes["opsz"] = size
        source = "SourceSerif4" + ("-Italic" if italic else "") + "[opsz,wght].ttf"
    extra = instantiateVariableFont(TTFont(sources / source), axes)
    copyright_line = extra["name"].getDebugName(0).strip()
    cutter = subset.Subsetter(options=subset.Options(hinting=False))
    cutter.populate(unicodes=range(0x400, 0x500))
    cutter.subset(extra)
    assert not base.getBestCmap().keys() & extra.getBestCmap().keys()
    for table in ("STAT", "vhea", "vmtx"):
        if table in extra:
            del extra[table]
    scale_upem(extra, base["head"].unitsPerEm)
    stream = BytesIO()
    extra.save(stream)
    font = Merger().merge([str(path), stream])

    # Keep line spacing and style selection identical across scripts.
    for table in ("hhea", "OS/2", "post", "name"):
        font[table] = base[table]
    font["OS/2"].recalcUnicodeRanges(font)
    font["OS/2"].recalcCodePageRanges(font)
    font["OS/2"].usLastCharIndex = max(font.getBestCmap())
    font["head"].macStyle = base["head"].macStyle
    font["head"].created = font["head"].modified = base["head"].created
    font.recalcTimestamp = False
    names = font["name"]
    full = family + (" Italic" if italic else "")
    copyright_text = names.getDebugName(0).strip() + "\n" + copyright_line
    for key in (0, 1, 3, 4, 6, 18):
        names.removeNames(nameID=key)
    for key, value in [(0, copyright_text), (1, family), (3, full + "; Aroma"), (4, full), (6, full.replace(" ", ""))]:
        names.setName(value, key, 3, 1, 0x409)

    assert set(range(0x410, 0x450)) | {0x401, 0x451} <= font.getBestCmap().keys()
    for code, glyph in base.getBestCmap().items():
        assert font["hmtx"][font.getBestCmap()[code]] == base["hmtx"][glyph]
    font.save(output / path.name)


sources, latin, output = map(Path, sys.argv[1:])
extend("instrument_sans_regular", "Aroma Sans", 400)
extend("instrument_sans_medium", "Aroma Sans Medium", 500)
extend("newsreader_display", "Aroma Serif Display", 400, 34)
extend("newsreader_subhead", "Aroma Serif Subhead", 400, 22)
extend("newsreader_subhead_semibold", "Aroma Serif Subhead SemiBold", 600, 22)
extend("newsreader_text", "Aroma Serif Text", 400, 17)
extend("newsreader_text_italic", "Aroma Serif Text", 400, 17, italic=True)
