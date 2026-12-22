# 生成图6-1：关键测试结果汇总（无内嵌图题，图题由论文正文/Word 图注提供）
from pathlib import Path
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch

OUT = Path(__file__).resolve().parent
plt.rcParams["font.sans-serif"] = ["Microsoft YaHei", "SimHei", "Noto Sans CJK SC"]
plt.rcParams["axes.unicode_minus"] = False

NAVY = "#23364D"
BLUE = "#EAF2FB"
GREEN = "#EAF7F0"
ORANGE = "#FFF3E2"
MID = "#64748B"

CARDS = [
    ("用例 008 · 扫码开锁", BLUE, [
        ("接口调用", "POST /api/orders/start → 开锁成功（orderId=36）"),
        ("数据库变化", "bike.status 1→2（使用中）；station.current_count -1；ride_order 新增 1 条（status=0）"),
    ]),
    ("用例 023 · 提交故障报修", ORANGE, [
        ("接口调用", "POST /api/repairs → 创建工单（repairId=10）"),
        ("数据库变化", "bike.status 1→0（故障）；repair_order 新增待处理工单"),
    ]),
    ("用例 025 · 修复办结", GREEN, [
        ("接口调用", "PUT /api/repairs/10/finish → 工单已处理（fixed=true）"),
        ("数据库变化", "bike.status 0→1（可用）；repair_order.status → 2（已修复）"),
    ]),
    ("用例 026 · 完成调度任务", BLUE, [
        ("接口调用", "POST /api/dispatch/tasks → 生成任务（taskId=12）"),
        ("数据库变化", "station#1 26→25；station#8 1→2；bike.station_id 1→8"),
    ]),
]


def card(ax, x, y, w, h, title, fc, rows):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle="round,pad=0.02,rounding_size=1.0",
                                linewidth=1.2, edgecolor=NAVY, facecolor=fc, zorder=1))
    ax.add_patch(FancyBboxPatch((x, y + h - 2.6), w, 2.6, boxstyle="round,pad=0.02,rounding_size=1.0",
                                linewidth=0, edgecolor=NAVY, facecolor="#DCE9F7", zorder=2))
    ax.text(x + w / 2, y + h - 1.3, title, ha="center", va="center", fontsize=12.5,
            color=NAVY, fontweight="bold", zorder=3)
    ty = y + h - 4.2
    for label, text in rows:
        ax.text(x + 1.2, ty, label + "：", ha="left", va="top", fontsize=10,
                color=NAVY, fontweight="bold", zorder=3)
        ax.text(x + 1.2 + 6.0, ty, text, ha="left", va="top", fontsize=9.5,
                color="#40536A", zorder=3, linespacing=1.5)
        ty -= 3.0


fig = plt.figure(figsize=(13, 6.6), facecolor="white")
ax = fig.add_axes([0, 0, 1, 1])
ax.set_xlim(0, 100)
ax.set_ylim(0, 52)
ax.axis("off")

# 2x2 卡片布局
card(ax, 2, 26, 47, 22, CARDS[0][0], CARDS[0][1], CARDS[0][2])
card(ax, 51, 26, 47, 22, CARDS[1][0], CARDS[1][1], CARDS[1][2])
card(ax, 2, 2, 47, 22, CARDS[2][0], CARDS[2][1], CARDS[2][2])
card(ax, 51, 2, 47, 22, CARDS[3][0], CARDS[3][1], CARDS[3][2])

fig.savefig(OUT / "图6-1_测试证据.png", dpi=220, facecolor="white")
plt.close(fig)
print("已生成：图6-1_测试证据.png")
