"""
House style shared by the Nanya Établissement manuals (installation, user manual).

Same look as the previous Kapi Consult deliverables (ImmoTg / Diwa / Bonici): Helvetica,
9.5pt body, 11.5pt navy headings, borderless tables with hairline rules, shaded callouts
with a coloured left bar, 57pt margins. Helvetica is WinAnsi only: no arrows or other
non-Latin-1 glyphs in the text (write "puis", "->" is avoided too).
"""

from xml.sax.saxutils import escape

from reportlab.lib import colors
from reportlab.lib.enums import TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.platypus import (
    BaseDocTemplate, CondPageBreak, Frame, KeepTogether, PageTemplate, Paragraph, Spacer, Table, TableStyle,
)

INK = colors.HexColor("#0e0f12")
MUTED = colors.HexColor("#6b6f78")
NAVY = colors.HexColor("#16385e")
GREEN = colors.HexColor("#1c6b45")
RED = colors.HexColor("#a8321e")
SHADE = colors.HexColor("#f4f2eb")
RULE = colors.HexColor("#d8d8d8")

MARGIN = 57
PAGE_W, PAGE_H = A4
CONTENT_W = PAGE_W - 2 * MARGIN

S = {
    "h1": ParagraphStyle("h1", fontName="Helvetica-Bold", fontSize=19, leading=23, textColor=INK, spaceAfter=3),
    "sub": ParagraphStyle("sub", fontName="Helvetica", fontSize=9.5, leading=13, textColor=MUTED),
    "h2": ParagraphStyle("h2", fontName="Helvetica-Bold", fontSize=11.5, leading=14, textColor=NAVY,
                         spaceBefore=12, spaceAfter=5, keepWithNext=True),
    "h3": ParagraphStyle("h3", fontName="Helvetica-Bold", fontSize=9.5, leading=12.5, textColor=INK,
                         spaceBefore=8, spaceAfter=3, keepWithNext=True),
    "body": ParagraphStyle("body", fontName="Helvetica", fontSize=9.5, leading=13.4, textColor=INK,
                           alignment=TA_LEFT, spaceAfter=5),
    "bullet": ParagraphStyle("bullet", fontName="Helvetica", fontSize=9.5, leading=13.2, textColor=INK,
                             leftIndent=12, bulletIndent=2, spaceAfter=2.5),
    "cell": ParagraphStyle("cell", fontName="Helvetica", fontSize=8.8, leading=11.6, textColor=INK),
    "cellb": ParagraphStyle("cellb", fontName="Helvetica-Bold", fontSize=8.8, leading=11.6, textColor=INK),
    "mono": ParagraphStyle("mono", fontName="Courier", fontSize=8.4, leading=11.8, textColor=NAVY),
    "callout": ParagraphStyle("callout", fontName="Helvetica", fontSize=9, leading=13.2, textColor=INK),
    "foot": ParagraphStyle("foot", fontName="Helvetica", fontSize=8, leading=11, textColor=MUTED),
}


def fr(text):
    """French typography: guillemets never wrap away from their content."""
    return text.replace("« ", "«&nbsp;").replace(" »", "&nbsp;»")


def P(text, style="body"):
    return Paragraph(fr(text), S[style])


def C(text):
    """Inline code or setting name."""
    return f"<font face='Courier' size='8.4' color='#16385e'>{escape(text)}</font>"


def bullets(items):
    return [Paragraph(fr(i), S["bullet"], bulletText="•") for i in items]


def steps(items):
    return [Paragraph(fr(i), S["bullet"], bulletText=f"{n}.") for n, i in enumerate(items, 1)]


def table(rows, widths, header=True):
    data = [[c if not isinstance(c, str) else P(c, "cellb" if (header and r == 0) else "cell") for c in row]
            for r, row in enumerate(rows)]
    style = [
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 0),
        ("RIGHTPADDING", (0, 0), (-1, -1), 8),
        ("TOPPADDING", (0, 0), (-1, -1), 4.5),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 4.5),
    ]
    if header:
        style += [("LINEBELOW", (0, 0), (-1, 0), 0.9, INK), ("LINEBELOW", (0, 1), (-1, -2), 0.4, RULE)]
    else:
        style += [("LINEBELOW", (0, 0), (-1, -2), 0.4, RULE)]
    t = Table(data, colWidths=widths, hAlign="LEFT", repeatRows=1 if header else 0)
    t.setStyle(TableStyle(style))
    return t


def code(*lines, heading=None):
    """Commands to copy as they are: shaded, monospace, never reflowed."""
    body = "<br/>".join(escape(l).replace(" ", "&nbsp;") if l else "&nbsp;" for l in lines)
    t = Table([[Paragraph(body, S["mono"])]], colWidths=[CONTENT_W], hAlign="LEFT")
    t.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, -1), colors.HexColor("#f6f7f9")),
        ("BOX", (0, 0), (-1, -1), 0.4, RULE),
        ("LEFTPADDING", (0, 0), (-1, -1), 9), ("RIGHTPADDING", (0, 0), (-1, -1), 9),
        ("TOPPADDING", (0, 0), (-1, -1), 6), ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
    ]))
    head = [P(heading, "h3")] if heading else []
    return KeepTogether(head + [Spacer(1, 2), t, Spacer(1, 7)])


def callout(title, text, bar=RED):
    inner = P(f"<b>{title}</b><br/>{text}", "callout")
    outer = Table([[inner]], colWidths=[CONTENT_W], hAlign="LEFT")
    outer.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, -1), SHADE),
        ("LINEBEFORE", (0, 0), (0, -1), 2.4, bar),
        ("LEFTPADDING", (0, 0), (-1, -1), 12), ("RIGHTPADDING", (0, 0), (-1, -1), 12),
        ("TOPPADDING", (0, 0), (-1, -1), 8), ("BOTTOMPADDING", (0, 0), (-1, -1), 8),
    ]))
    return KeepTogether([Spacer(1, 3), outer, Spacer(1, 8)])


def tip(title, text):
    return callout(title, text, bar=GREEN)


def section(title):
    return [CondPageBreak(110), P(title, "h2")]


def cover(title, subtitle):
    return [P(title, "h1"), P(subtitle, "sub"), Spacer(1, 8),
            Table([[""]], colWidths=[CONTENT_W], rowHeights=[0.9],
                  style=TableStyle([("BACKGROUND", (0, 0), (-1, -1), INK)]), hAlign="LEFT"),
            Spacer(1, 12)]


def build(out, story, title, subject, footer):
    def chrome(canvas, doc):
        canvas.saveState()
        canvas.setFont("Helvetica", 7.5)
        canvas.setFillColor(MUTED)
        canvas.drawString(MARGIN, 30, footer)
        canvas.drawRightString(PAGE_W - MARGIN, 30, f"page {doc.page}")
        canvas.setStrokeColor(RULE)
        canvas.setLineWidth(0.4)
        canvas.line(MARGIN, 42, PAGE_W - MARGIN, 42)
        canvas.restoreState()

    doc = BaseDocTemplate(out, pagesize=A4, leftMargin=MARGIN, rightMargin=MARGIN, topMargin=MARGIN - 6,
                          bottomMargin=MARGIN, title=title, author="Kapi Consult", subject=subject)
    frame = Frame(MARGIN, MARGIN, CONTENT_W, PAGE_H - 2 * MARGIN + 6, id="main",
                  leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0)
    doc.addPageTemplates([PageTemplate(id="page", frames=[frame], onPage=chrome)])
    doc.build(story)
    print(f"written: {out}")
