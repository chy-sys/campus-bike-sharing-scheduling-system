from pathlib import Path

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Pt, RGBColor

ROOT = Path(__file__).resolve().parent.parent
BASE = ROOT / "毕业论文-基于Android与微信小程序的校园共享单车调度管理系统设计与实现_已插入用例图.docx"
OUT = ROOT / "毕业论文-基于Android与微信小程序的校园共享单车调度管理系统设计与实现_已插入全部设计图.docx"
IMG = ROOT / "图"

FIGURES = [
    ("图3-3", "图3-3_系统功能模块图", "图3-3  系统功能模块图", 1.0),
    ("图4-1", "图4-1_系统功能模块图_逻辑视图", "图4-1  系统功能模块图（逻辑视图）", 1.0),
    ("图4-2", "图4-2_系统总体架构图", "图4-2  系统总体架构图", 1.0),
    ("图4-3", "图4-3_系统部署图", "图4-3  系统部署图", 1.0),
    ("图4-4", "图4-4_骑行报修与调度状态流转图", "图4-4  骑行、报修与调度状态流转图", 1.0),
    ("图4-5", "图4-5_核心实体E-R图", "图4-5  核心实体 E-R 图", 1.0),
    ("图5-1", "图5-1_分层调用时序图", "图5-1  分层调用时序图", 1.0),
    ("图5-2", "图5-2_JWT登录鉴权时序图", "图5-2  JWT 登录鉴权时序图", 1.0),
    ("图5-4", "图5-4_地图找车与扫码开锁流程图", "图5-4  地图找车与扫码开锁流程图", 0.60),
    ("图5-6", "图5-6_还车结算业务流程图", "图5-6  还车结算业务流程图", 0.60),
    ("图5-8", "图5-8_报修闭环流程图", "图5-8  报修闭环流程图", 1.0),
    ("图5-10", "图5-10_调度任务状态与车辆同步流程图", "图5-10  调度任务状态与车辆同步流程图", 1.0),
]


def find_placeholder(doc, number):
    for p in doc.paragraphs:
        text = p.text.strip()
        if text.startswith(f"【{number}") and "待补" in text:
            return p
    return None


def set_east_asia(run, name):
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = rpr.makeelement(qn("w:rFonts"), {})
        rpr.append(rfonts)
    rfonts.set(qn("w:eastAsia"), name)


def main():
    doc = Document(str(BASE))
    section = doc.sections[0]
    content_emu = section.page_width - section.left_margin - section.right_margin

    inserted, skipped = [], []
    for number, stem, caption_text, factor in FIGURES:
        body_path = IMG / f"{stem}_正文.png"
        if not body_path.exists():
            skipped.append((number, "缺少正文图文件"))
            continue
        placeholder = find_placeholder(doc, number)
        if placeholder is None:
            skipped.append((number, "未找到占位段落"))
            continue

        width_emu = int(content_emu * factor)

        pic_p = doc.add_paragraph()
        pic_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        pf = pic_p.paragraph_format
        pf.space_before = Pt(6)
        pf.space_after = Pt(0)
        pf.line_spacing = 1.0
        pf.keep_with_next = True
        pic_p.add_run().add_picture(str(body_path), width=width_emu)

        cap_p = doc.add_paragraph()
        cap_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        cf = cap_p.paragraph_format
        cf.space_before = Pt(0)
        cf.space_after = Pt(6)
        cf.line_spacing = 1.0
        run = cap_p.add_run(caption_text)
        run.font.size = Pt(10.5)
        run.font.name = "Times New Roman"
        run.font.bold = False
        run.font.color.rgb = RGBColor(0x11, 0x18, 0x27)
        set_east_asia(run, "宋体")

        placeholder._p.addnext(pic_p._p)
        pic_p._p.addnext(cap_p._p)
        placeholder._p.getparent().remove(placeholder._p)
        inserted.append(number)

    doc.save(str(OUT))

    check = Document(str(OUT))
    remaining = []
    for number, *_ in FIGURES:
        if find_placeholder(check, number) is not None:
            remaining.append(number)
    print("插入成功：", "、".join(inserted))
    print("跳过：", skipped if skipped else "无")
    print("仍残留占位：", remaining if remaining else "无")
    print("文档内图片总数：", len(check.inline_shapes))
    print("输出：", OUT)


if __name__ == "__main__":
    main()
