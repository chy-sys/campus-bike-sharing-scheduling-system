from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Circle, Ellipse, FancyArrowPatch, FancyBboxPatch, Polygon, Rectangle

OUT = Path(__file__).resolve().parent
BODY = False
plt.rcParams["font.sans-serif"] = ["Microsoft YaHei", "SimHei", "Noto Sans CJK SC", "Arial Unicode MS"]
plt.rcParams["axes.unicode_minus"] = False
plt.rcParams["svg.fonttype"] = "none"

NAVY = "#23364D"
BLUE = "#EAF2FB"
BLUE2 = "#D8E9F8"
GREEN = "#EAF7F0"
ORANGE = "#FFF3E2"
RED = "#FDECEC"
GRAY = "#F4F6F8"
MID = "#64748B"
LINE = "#52657A"
PURPLE = "#F1ECFA"
WHITE = "#FFFFFF"


def canvas(figsize=(14, 9), ylim=(0, 100)):
    fig = plt.figure(figsize=figsize, facecolor="white")
    ax = fig.add_axes([0, 0, 1, 1])
    ax.set_xlim(0, 100)
    ax.set_ylim(*ylim)
    ax.axis("off")
    return fig, ax


def box(ax, x, y, w, h, text="", fc=WHITE, ec=NAVY, lw=1.25, fs=10,
        weight="normal", radius=1.0, color=NAVY, linestyle="-", zorder=3):
    patch = FancyBboxPatch(
        (x - w / 2, y - h / 2), w, h,
        boxstyle=f"round,pad=0.02,rounding_size={radius}",
        linewidth=lw, edgecolor=ec, facecolor=fc, linestyle=linestyle, zorder=zorder
    )
    ax.add_patch(patch)
    if text:
        ax.text(x, y, text, ha="center", va="center", fontsize=fs, color=color,
                fontweight=weight, linespacing=1.4, zorder=zorder + 1)
    return patch


def panel(ax, x, y, w, h, title="", fc="#FFFFFF", ec="#94A3B8", linestyle="-", fs=11):
    patch = FancyBboxPatch(
        (x - w / 2, y - h / 2), w, h,
        boxstyle="round,pad=0.02,rounding_size=1.2",
        linewidth=1.25, edgecolor=ec, facecolor=fc, linestyle=linestyle, zorder=0
    )
    ax.add_patch(patch)
    if title:
        ax.text(x - w / 2 + 1.5, y + h / 2 - 2.0, title, ha="left", va="center",
                fontsize=fs, color=NAVY, fontweight="bold", zorder=2)
    return patch


def module(ax, x, y, w, h, title, detail, fc=BLUE):
    box(ax, x, y, w, h, fc=fc)
    ax.text(x, y + h * 0.19, title, ha="center", va="center", fontsize=11,
            color=NAVY, fontweight="bold", zorder=5)
    ax.text(x, y - h * 0.20, detail, ha="center", va="center", fontsize=8.4,
            color=MID, linespacing=1.35, zorder=5)


def arrow(ax, x1, y1, x2, y2, text="", color=LINE, lw=1.25, dashed=False,
          rad=0.0, fs=8.5, text_dx=0, text_dy=1.0, zorder=2, mutation=12):
    patch = FancyArrowPatch(
        (x1, y1), (x2, y2), arrowstyle="-|>", mutation_scale=mutation,
        linewidth=lw, color=color, linestyle="--" if dashed else "-",
        connectionstyle=f"arc3,rad={rad}", shrinkA=1.5, shrinkB=1.5, zorder=zorder
    )
    ax.add_patch(patch)
    if text:
        ax.text((x1 + x2) / 2 + text_dx, (y1 + y2) / 2 + text_dy, text,
                ha="center", va="center", fontsize=fs, color=color,
                bbox=dict(facecolor="white", edgecolor="none", pad=0.6), zorder=6)
    return patch


def line(ax, x1, y1, x2, y2, color=LINE, lw=1.15, dashed=False, zorder=1):
    ax.plot([x1, x2], [y1, y2], color=color, linewidth=lw,
            linestyle="--" if dashed else "-", zorder=zorder)


def diamond(ax, x, y, w, h, text, fc=ORANGE, fs=9.2):
    pts = [(x, y + h / 2), (x + w / 2, y), (x, y - h / 2), (x - w / 2, y)]
    patch = Polygon(pts, closed=True, facecolor=fc, edgecolor=NAVY, linewidth=1.25, zorder=3)
    ax.add_patch(patch)
    ax.text(x, y, text, ha="center", va="center", fontsize=fs, color=NAVY,
            linespacing=1.35, zorder=4)
    return patch


def note(ax, x, y, w, h, text, fc=GRAY, ec="#94A3B8", fs=8.2, color=MID):
    return box(ax, x, y, w, h, text, fc=fc, ec=ec, lw=1.0, fs=fs,
               color=color, radius=0.6, linestyle="--", zorder=2)


def caption(ax, text, y=1.6):
    if BODY:
        return
    ax.text(50, y, text, ha="center", va="center", fontsize=12.5,
            color="#111827", fontweight="bold")


def save(fig, stem):
    suffix = "_正文" if BODY else ""
    fig.savefig(OUT / f"{stem}{suffix}.png", dpi=220, facecolor="white")
    if not BODY:
        fig.savefig(OUT / f"{stem}.svg", format="svg", facecolor="white")
    plt.close(fig)


def start_node(ax, x, y, r=0.9):
    ax.add_patch(Circle((x, y), r, facecolor=NAVY, edgecolor=NAVY, zorder=4))


def end_node(ax, x, y, r=1.0):
    ax.add_patch(Circle((x, y), r, facecolor=WHITE, edgecolor=NAVY, linewidth=1.3, zorder=4))
    ax.add_patch(Circle((x, y), r * 0.58, facecolor=NAVY, edgecolor=NAVY, zorder=4))


def fig_3_3():
    fig, ax = canvas((14, 10))
    ax.text(50, 97, "需求视图：三端入口、七个业务模块与跨模块支撑", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    clients = [(18, "Android 用户端\n注册登录 · 地图骑行"), (50, "微信小程序\n用户模式 · 运维工作台"),
               (82, "Web 管理后台\n后台数据维护")]
    for x, text in clients:
        box(ax, x, 90, 26, 7, text, fc=GRAY, fs=10)
        arrow(ax, x, 86.5, 50, 83, color="#7A8CA0")
    box(ax, 50, 80, 42, 6, "校园共享单车调度系统", fc=NAVY, ec=NAVY, fs=14,
        weight="bold", color=WHITE)
    panel(ax, 50, 53, 94, 46, "七个业务模块", fc="#FFFFFF", ec="#A9B7C6")
    arrow(ax, 50, 77, 50, 76, color="#7A8CA0", zorder=1)
    top = [(13, "用户与认证", "注册登录 · JWT 鉴权\n资料密码 · 角色分配"),
           (38, "车辆", "车辆状态 · 电量\n增删改查 · 状态流转"),
           (63, "站点", "站点库存 · 容量围栏\n增删改查 · 启停"),
           (88, "骑行订单", "扫码/手选开锁 · 还车\n计费快照 · 待支付补缴")]
    for x, title, detail in top:
        module(ax, x, 63, 20, 13, title, detail, BLUE)
    bottom = [(20, "故障报修", "故障提交 · 优先级时限\n受理办结 · 用户评价"),
              (50, "车辆调度", "负荷建议 · 任务执行\n车辆迁移 · 站点对账"),
              (80, "运营统计", "运营总览 · 七日趋势\n个人工作量 · 状态分布")]
    for x, title, detail in bottom:
        module(ax, x, 44, 24, 14, title, detail, GREEN)
    panel(ax, 50, 15, 94, 17, "跨模块支撑能力（不作为业务模块主干）", fc="#FCFDFE", linestyle="--")
    supports = [(9, "钱包\n订单结算与流水"), (25.5, "订单申诉\n裁决与退款"),
                (42, "计费规则\n结算快照"), (58.5, "电子围栏/禁停区\n还车位置校验"),
                (75, "文件上传\n报修图片"), (91, "消息聚合\n运维通知")]
    for x, text in supports:
        box(ax, x, 12.5, 14.5, 7.5, text, fc=PURPLE, fs=8.8)
    caption(ax, "图3-4  系统功能模块图")
    save(fig, "图3-3_系统功能模块图")


def fig_4_1():
    fig, ax = canvas((14, 10))
    ax.text(50, 97, "业务对象职责与支撑模块：七个业务模块及横切支撑能力", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    panel(ax, 50, 63.5, 96, 61, "七个业务模块")
    top = [(13, "用户", "身份 / 角色 / 资料"), (38, "车辆", "编号 / 状态 / 电量"),
           (63, "站点", "容量 / 库存 / 围栏"), (88, "统计", "只读汇总 / 趋势")]
    for x, title, detail in top:
        module(ax, x, 78, 20, 13, title, detail, BLUE if title != "统计" else GRAY)
    bottom = [(20, "订单", "骑行状态 / 计费快照\n依赖用户、车辆、站点"),
              (50, "报修", "故障工单 / 处理闭环\n依赖用户、车辆"),
              (80, "调度", "任务状态 / 车辆迁移\n依赖车辆、站点")]
    for x, title, detail in bottom:
        module(ax, x, 51, 24, 14, title, detail, GREEN)
    ax.text(20, 64.5, "驱动车辆状态\n记录起终站点", ha="center", fontsize=8.2, color=MID)
    ax.text(50, 64.5, "驱动故障 / 修复", ha="center", fontsize=8.2, color=MID)
    ax.text(80, 64.5, "改变车辆站点归属", ha="center", fontsize=8.2, color=MID)
    ax.text(88, 65.5, "只读汇总各模块数据\n不另行维护业务事实", ha="center", fontsize=8,
            color=MID, linespacing=1.4)
    panel(ax, 50, 20, 96, 23, "支撑模块（虚线边界表示横切能力）", fc="#FCFDFE", linestyle="--")
    supports = [(9, "钱包\n订单结算"), (25.5, "订单申诉\n订单与退款"),
                (42, "计费规则\n结算快照"), (58.5, "电子围栏/禁停区\n还车位置校验"),
                (75, "文件上传\n报修图片"), (91, "消息聚合\n运维通知")]
    for x, text in supports:
        box(ax, x, 16.5, 14.5, 8, text, fc=PURPLE, fs=8.8)
    arrow(ax, 50, 31.5, 50, 39, "支撑业务规则与数据一致性", dashed=True, color="#7C6AAE", text_dx=10)
    caption(ax, "图4-1  业务对象职责与支撑模块图")
    save(fig, "图4-1_系统功能模块图_逻辑视图")


def fig_4_2():
    fig, ax = canvas((15, 10))
    ax.text(50, 97, "三端接入 — 统一接口 — 业务服务 — 数据持久层", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    layers = [(81, "展示层", 89), (62, "接入层", 69), (42, "业务层", 50), (21, "持久层", 30)]
    for y, name, top in layers:
        box(ax, 8, y, 12, 13, name, fc=NAVY, ec=NAVY, fs=12, weight="bold", color=WHITE)
        panel(ax, 49, y, 68, 15, fc="#FFFFFF", ec="#A9B7C6")
    clients = [(27, "Android 用户端\nJava · OkHttp · WebView"),
               (49, "微信小程序\n用户模式 · 运维工作台"),
               (71, "Web 管理后台\n独立静态站 · 原生 JS")]
    for x, text in clients:
        box(ax, x, 81, 19, 9, text, fc=GRAY, fs=9)
    access = [(27, "Controller\nREST API · 角色鉴权"),
              (49, "Spring Security\nCORS · JWT 过滤器"),
              (71, "公共组件\nR 响应 · 全局异常")]
    for x, text in access:
        box(ax, x, 62, 19, 9, text, fc=BLUE, fs=9)
    services = [(27, "用户 / 车辆 / 站点\n基础资源服务"),
                (49, "订单 / 钱包 / 申诉\n骑行计费与结算"),
                (71, "报修 / 调度 / 统计\n运维闭环与汇总")]
    for x, text in services:
        box(ax, x, 43.5, 19, 8, text, fc=GREEN, fs=9)
    ax.text(49, 36.5, "@Transactional 本地事务  ·  应用内定时任务", ha="center", fontsize=9,
            color="#28734E", fontweight="bold")
    box(ax, 37, 21, 24, 9, "MyBatis-Plus Mapper\nBaseMapper · 条件更新 SQL", fc=ORANGE, fs=9)
    box(ax, 65, 21, 22, 9, "MySQL 8\n数据库 bike_db", fc=ORANGE, fs=10, weight="bold")
    for y1, y2 in [(73.5, 69.5), (54.5, 51), (34.5, 29.5)]:
        arrow(ax, 49, y1, 49, y2, color=NAVY, lw=1.5)
    arrow(ax, 49, 21, 54, 21, "JDBC / SQL", text_dy=2)
    box(ax, 91, 80, 15, 11, "高德 JS API\nAndroid WebView / Web\n浏览器 HTTPS 直连", fc=PURPLE, fs=8.5)
    box(ax, 91, 55, 15, 11, "文件目录 uploads/\n上传与图片访问\n（/uploads/**）", fc=PURPLE, fs=8.8)
    box(ax, 91, 29, 15, 11, "微信服务 jscode2session\nAuthController 出站 HTTPS\n（可选登录）", fc=PURPLE, fs=8.3)
    arrow(ax, 80.5, 43, 83.5, 54, dashed=True, color="#7C6AAE", text="读写文件", text_dx=4)
    arrow(ax, 80.5, 60, 83.5, 31, dashed=True, color="#7C6AAE", rad=0.12)
    caption(ax, "图4-2  系统总体架构图")
    save(fig, "图4-2_系统总体架构图")


def fig_4_3():
    fig, ax = canvas((15, 10))
    ax.text(50, 97, "部署节点与通信关系（地址均可按实际环境配置）", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    panel(ax, 52, 52, 43, 76, "服务端主机 / 局域网 IP", fc="#FCFDFE")
    box(ax, 52, 70, 29, 16, "Spring Boot 单进程\nHTTP :8001\nController · Security · Service\nMapper · 定时任务", fc=BLUE, fs=10)
    box(ax, 45, 45, 25, 11, "MySQL 8  :3306\n数据库 bike_db", fc=ORANGE, fs=11, weight="bold")
    box(ax, 61, 27, 22, 10, "本地文件目录 uploads/\n通过 /uploads/** 提供访问", fc=GRAY, fs=9.2)
    arrow(ax, 45, 62, 45, 50.5, "JDBC", text_dx=5)
    arrow(ax, 60, 62, 61, 32, "图片读写", text_dx=6)

    box(ax, 10, 79, 17, 10, "浏览器（管理员）\nWeb 后台页面", fc=GRAY, fs=10)
    box(ax, 27, 79, 15, 10, "独立静态服务器\nHTTP :8080", fc=GRAY, fs=9.5)
    box(ax, 10, 54, 18, 11, "Android 设备\n原生应用 / WebView", fc=GRAY, fs=10)
    box(ax, 10, 29, 18, 11, "微信客户端\n小程序 / wx.login", fc=GRAY, fs=10)
    arrow(ax, 18.5, 79, 19.5, 79, "页面", fs=8, text_dy=2)
    arrow(ax, 34.5, 76, 38, 73, "浏览器 JS 调用\nHTTP/JSON · CORS", fs=8, text_dy=3)
    arrow(ax, 19, 54, 37.5, 65, "HTTP :8001", fs=8.5)
    arrow(ax, 19, 29, 37.5, 64, "HTTP(S) :8001\n登录与业务接口", fs=8.5, rad=-0.08)

    box(ax, 89, 73, 18, 12, "高德 JS API / 瓦片\nAndroid WebView 直连\nWeb 浏览器直连", fc=PURPLE, fs=9)
    box(ax, 89, 34, 18, 12, "微信服务\napi.weixin.qq.com\nsns/jscode2session", fc=PURPLE, fs=9)
    arrow(ax, 15, 84, 81, 77, dashed=True, color="#7C6AAE", text="HTTPS（可选高德 Key）", rad=-0.08, text_dy=2)
    arrow(ax, 66.5, 65, 80, 37, dashed=True, color="#7C6AAE", text="HTTPS（已配置微信凭证时）", text_dx=5)
    note(ax, 50, 11, 88, 7,
         "说明：Web 管理后台独立静态部署，不由 Spring Boot 托管；模拟器使用 10.0.2.2，真机使用局域网 IP。",
         fc=GRAY, fs=8.8)
    caption(ax, "图4-4  系统部署图")
    save(fig, "图4-3_系统部署图")


def fig_4_4():
    fig, ax = canvas((16, 10))
    ax.text(50, 97, "三类业务状态独立解释，实线为主流程，虚线为实现旁路或辅助规则", ha="center",
            fontsize=15, color=NAVY, fontweight="bold")
    panels = [(17, "骑行订单 ride_order"), (50, "报修工单 repair_order"), (83, "调度任务 dispatch_task")]
    for x, title in panels:
        panel(ax, x, 51.5, 31, 81, title, fc="#FFFFFF")
    for x in [17, 50, 83]:
        start_node(ax, x, 84)
    box(ax, 17, 76, 14, 6, "0  骑行中", fc=BLUE, fs=10, weight="bold")
    box(ax, 9.5, 59, 13, 6, "1  已完成", fc=GREEN, fs=10, weight="bold")
    box(ax, 24.5, 59, 13, 6, "3  待支付", fc=ORANGE, fs=10, weight="bold")
    box(ax, 17, 40, 14, 6, "2  已取消", fc=GRAY, fs=10, weight="bold")
    arrow(ax, 17, 83, 17, 79)
    arrow(ax, 14, 73, 10, 62, "还车且余额充足", fs=7.4, text_dx=-2)
    arrow(ax, 20, 73, 24, 62, "还车但余额不足", fs=7.4, text_dx=3)
    arrow(ax, 21, 56, 13, 55, "补缴成功", fs=7.8, rad=-0.15, text_dy=-1)
    arrow(ax, 17, 73, 17, 43, "取消骑行", fs=7.8, text_dx=-5, text_dy=-8)
    note(ax, 17, 25, 25, 10, "每 5 分钟检查一次；骑行超过 4 小时\n系统按起始站兜底还车，进入 1 或 3", fs=8)
    ax.text(17, 16, "1、2 为终止状态；3 可补缴至 1", ha="center", fontsize=8.2, color=MID)

    box(ax, 50, 76, 14, 6, "0  待处理", fc=BLUE, fs=10, weight="bold")
    box(ax, 50, 64, 14, 6, "1  处理中", fc=ORANGE, fs=10, weight="bold")
    box(ax, 42, 47, 13, 6, "2  已修复", fc=GREEN, fs=10, weight="bold")
    box(ax, 58, 47, 13, 6, "3  无法修复", fc=RED, fs=9.5, weight="bold")
    arrow(ax, 50, 83, 50, 79)
    arrow(ax, 50, 73, 50, 67, "运维受理", fs=8)
    arrow(ax, 47, 61, 43, 50, "已修复\n车辆→可用", fs=7.6)
    arrow(ax, 53, 61, 57, 50, "无法修复\n车辆保持故障", fs=7.4)
    arrow(ax, 45, 73, 41, 50, "实现允许直接办结\n（待加固）", dashed=True, color="#B47726", fs=7.2, rad=0.25)
    note(ax, 50, 29, 25, 9, "办结后报修人可评价（1～5 分）\n评价不改变工单状态", fs=8)
    ax.text(50, 17, "超时升级仅提高优先级，不改变状态", ha="center", fontsize=8, color=MID)

    box(ax, 83, 76, 14, 6, "0  待调度", fc=BLUE, fs=10, weight="bold")
    box(ax, 83, 64, 14, 6, "1  进行中", fc=ORANGE, fs=10, weight="bold")
    box(ax, 78, 46, 13, 6, "2  已完成", fc=GREEN, fs=10, weight="bold")
    box(ax, 90, 32, 13, 6, "3  已取消", fc=GRAY, fs=10, weight="bold")
    arrow(ax, 83, 83, 83, 79)
    arrow(ax, 83, 73, 83, 67, "开始任务", fs=8)
    arrow(ax, 82, 61, 79, 49, "完成", fs=8)
    arrow(ax, 88, 73, 91, 35, "待调度/进行中可取消", fs=7.3, rad=-0.12, text_dx=3)
    arrow(ax, 79, 73, 77, 49, "服务层允许直接完成", dashed=True, color="#B47726", fs=7.2, rad=0.25)
    note(ax, 80, 20, 24, 9, "完成时迁移 N 辆可用车、更新站点归属\n并重新对账；可用车不足则事务回滚", fs=7.8)
    note(ax, 50, 7.5, 94, 7,
         "车辆联动：开锁 1可用→2使用中；还车/取消→1可用；报修→0故障；修复→1可用；调度只迁移可用车辆，不改变车辆状态。",
         fc=GRAY, fs=8.5)
    caption(ax, "图4-5  骑行、报修与调度状态流转图", y=1.2)
    save(fig, "图4-4_骑行报修与调度状态流转图")


def entity(ax, x, y, w, h, title, fields, core=True):
    fc = WHITE if core else "#FCFAFF"
    ec = NAVY if core else "#8B7AA8"
    box(ax, x, y, w, h, fc=fc, ec=ec, radius=0.5, linestyle="-" if core else "--")
    header_h = 4.2
    ax.add_patch(Rectangle((x - w / 2, y + h / 2 - header_h), w, header_h,
                           facecolor=BLUE2 if core else PURPLE, edgecolor=ec,
                           linewidth=1.0, linestyle="-" if core else "--", zorder=4))
    ax.text(x, y + h / 2 - header_h / 2, title, ha="center", va="center", fontsize=9.5,
            color=NAVY, fontweight="bold", zorder=5)
    ax.text(x - w / 2 + 1.2, y + h / 2 - header_h - 1.0, fields, ha="left", va="top",
            fontsize=7.5, color="#40536A", linespacing=1.45, zorder=5)


def relation(ax, x1, y1, x2, y2, label, card1="1", card2="N", dashed=False, rad=0.0,
             label_dx=0, label_dy=1.5):
    color = "#8B7AA8" if dashed else LINE
    patch = FancyArrowPatch((x1, y1), (x2, y2), arrowstyle="-", linewidth=1.15,
                            color=color, linestyle="--" if dashed else "-",
                            connectionstyle=f"arc3,rad={rad}", zorder=1)
    ax.add_patch(patch)
    ax.text(x1 + (x2 - x1) * 0.12, y1 + (y2 - y1) * 0.12, card1, fontsize=8, color=color,
            ha="center", va="center", bbox=dict(facecolor="white", edgecolor="none", pad=0.3), zorder=3)
    ax.text(x1 + (x2 - x1) * 0.88, y1 + (y2 - y1) * 0.88, card2, fontsize=8, color=color,
            ha="center", va="center", bbox=dict(facecolor="white", edgecolor="none", pad=0.3), zorder=3)
    ax.text((x1 + x2) / 2 + label_dx, (y1 + y2) / 2 + label_dy, label, fontsize=7.8,
            color=color, ha="center", va="center",
            bbox=dict(facecolor="white", edgecolor="none", pad=0.5), zorder=3)


def fig_4_5():
    fig, ax = canvas((16, 11))
    ax.text(50, 97, "核心六实体为实线；扩展实体与概念读取关系使用虚线", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    entity(ax, 15, 77, 25, 19, "用户  sys_user", "PK  id\n     username / phone\n     role / status / balance")
    entity(ax, 50, 77, 25, 19, "车辆  bike", "PK  id\n     bikenumber / status / battery\n     station_id（逻辑关联）")
    entity(ax, 85, 77, 25, 19, "站点  station", "PK  id\n     name / longitude / latitude\n     capacity / current_count")
    entity(ax, 15, 51, 25, 21, "骑行订单  ride_order", "PK  id\n     user_id / bike_id\n     start_station_id / end_station_id\n     status / amount / billing_rule")
    entity(ax, 50, 51, 25, 21, "报修工单  repair_order", "PK  id\n     bike_id / reporter_id / handler_id\n     status / priority_level\n     deadline_at / finish_time")
    entity(ax, 85, 51, 25, 21, "调度任务  dispatch_task", "PK  id\n     from_station_id / to_station_id\n     operator_id / bike_count\n     status / source")
    relation(ax, 15, 67.5, 15, 61.5, "用户拥有订单")
    relation(ax, 50, 67.5, 50, 61.5, "车辆产生报修")
    relation(ax, 85, 67.5, 85, 61.5, "站点调出/调入")
    relation(ax, 72.5, 80, 62.5, 80, "站点当前归属", card1="1", card2="N", label_dy=2)
    relation(ax, 40, 72, 25, 60, "车辆对应骑行订单", rad=0.05, label_dx=-1)

    entity(ax, 10, 24, 22, 15, "计费规则  bike_pricing_rule", "PK  id\n     base_price / base_minutes\n     unit_price / unit_minutes\n     dispatch_fee / cap_price", core=False)
    entity(ax, 27, 24, 20, 15, "禁停区  no_parking_zone", "PK  id\n     name / longitude / latitude\n     radius / fine_amount / enabled", core=False)
    entity(ax, 44, 24, 24, 15, "钱包流水  wallet_transaction", "PK  id\n     user_id / order_id（可空）\n     biz_no（唯一）/ type / amount", core=False)
    entity(ax, 63, 24, 22, 15, "订单申诉  order_appeal", "PK  id\n     order_id / user_id / handler_id\n     status / refund_amount", core=False)
    relation(ax, 10, 31.5, 14, 40.5, "结算读取并写快照", card1="1", card2="N", dashed=True, rad=-0.08)
    relation(ax, 27, 31.5, 20, 40.5, "还车位置判定", card1="0..N", card2="N", dashed=True, rad=0.12, label_dy=-1)
    relation(ax, 21, 40.5, 44, 31.5, "订单产生流水", card1="1", card2="0..N", dashed=True)
    relation(ax, 24, 40.5, 63, 31.5, "订单对应申诉", card1="1", card2="0..N", dashed=True, rad=0.05)
    note(ax, 50, 9, 94, 9,
         "数据库未声明物理外键，关联由应用层维护；计费规则与禁停区为概念读取，钱包和申诉通过逻辑字段关联用户/订单。\n"
         "其他逻辑关联：订单 start/end_station_id→站点；工单 reporter_id/handler_id→用户；任务 operator_id→用户。",
         fc=GRAY, fs=8.3)
    caption(ax, "图4-3  核心实体 E-R 图", y=1.2)
    save(fig, "图4-5_核心实体E-R图")


def lifeline(ax, x, title, top=91, bottom=10, w=13, fs=8.8):
    box(ax, x, top, w, 7, title, fc=BLUE, fs=fs, weight="bold", radius=0.5)
    line(ax, x, top - 3.5, x, bottom, color="#94A3B8", lw=1.0, dashed=True, zorder=0)


def message(ax, x1, x2, y, text, dashed=False, color=LINE, fs=8.0, dy=1.2):
    arrow(ax, x1, y, x2, y, color=color, dashed=dashed, mutation=10, zorder=3)
    ax.text((x1 + x2) / 2, y + dy, text, ha="center", va="bottom", fontsize=fs,
            color=color, bbox=dict(facecolor="white", edgecolor="none", pad=0.4), zorder=5)


def fig_5_1():
    fig, ax = canvas((16, 10))
    ax.text(50, 98, "以骑行开锁/还车等写操作为例的统一分层调用链", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    xs = [7, 23, 40, 57, 74, 92]
    titles = ["客户端", "Controller", "Service\n@Transactional", "Mapper", "MySQL", "GlobalException\nHandler"]
    for x, title in zip(xs, titles):
        lifeline(ax, x, title, w=13 if x < 90 else 14)
    ax.add_patch(Rectangle((22.4, 40), 1.2, 47.5, facecolor=BLUE2, edgecolor="none", zorder=1))
    ax.add_patch(Rectangle((39.4, 38), 1.2, 39.5, facecolor="#CDEBD9", edgecolor="none", zorder=1))
    ax.add_patch(Rectangle((33, 35), 47, 41, facecolor="#F0F9F4", edgecolor="#5A9B78",
                           linewidth=1.1, linestyle="--", zorder=0))
    ax.text(34, 73.5, "@Transactional 本地事务边界", fontsize=8.5, color="#28734E", fontweight="bold")
    message(ax, 7, 23, 83, "1  HTTP 请求（Bearer Token / JSON）")
    message(ax, 23, 40, 77, "2  调用业务方法（request 属性含 userId/role）")
    message(ax, 40, 57, 68, "3  查询 / 条件更新")
    message(ax, 57, 74, 61, "4  执行 SQL")
    message(ax, 74, 57, 54, "5  记录 / 受影响行数", dashed=True)
    message(ax, 57, 40, 47, "6  返回持久化结果", dashed=True)
    ax.text(41.5, 39, "全部成功：提交事务", fontsize=8.2, color="#28734E", fontweight="bold")
    ax.add_patch(Rectangle((2, 12), 96, 25, facecolor="none", edgecolor="#94A3B8", linewidth=1.0, zorder=0))
    ax.text(3, 34.5, "alt  成功 / 异常", fontsize=8.5, color=NAVY, fontweight="bold")
    message(ax, 40, 23, 31, "7a  返回业务结果", dashed=True, color="#28734E")
    message(ax, 23, 7, 24, "8a  R.ok(data) / HTTP 200", dashed=True, color="#28734E")
    message(ax, 40, 92, 18, "7b  抛出 BizException / 其他异常（事务回滚）", dashed=True, color="#B4534B")
    message(ax, 92, 7, 13, "8b  统一包装 R.fail(code,msg)", dashed=True, color="#B4534B")
    caption(ax, "图5-1  分层调用时序图", y=3.0)
    save(fig, "图5-1_分层调用时序图")


def fig_5_2():
    fig, ax = canvas((17, 11))
    ax.text(50, 98, "密码登录签发令牌，后续业务请求由过滤器完成鉴权", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    xs = [7, 21, 35, 49, 64, 79, 93]
    titles = ["客户端", "AuthController", "UserService\nUserMapper/MySQL", "JwtUtil",
              "JwtAuthentication\nFilter", "SecurityContext\n请求属性", "业务 Controller"]
    for x, title in zip(xs, titles):
        lifeline(ax, x, title, top=91, bottom=8, w=12.5, fs=7.9)
    message(ax, 7, 21, 83, "1  POST /auth/login（手机号、密码）")
    message(ax, 21, 35, 76, "2  查询用户并校验状态 / BCrypt 密码")
    message(ax, 35, 49, 69, "3  generateToken(userId, phone, role)")
    message(ax, 49, 21, 62, "4  HS256 签名，有效期 24 小时", dashed=True)
    message(ax, 21, 7, 55, "5  R.ok(LoginResponse{token,...})", dashed=True)
    note(ax, 7, 48.5, 11, 7, "客户端保存\nSharedPreferences /\n小程序存储 / localStorage", fs=6.7)
    line(ax, 2, 43.5, 98, 43.5, color=NAVY, lw=1.1)
    ax.text(50, 45, "后续业务请求", ha="center", fontsize=9.5, color=NAVY, fontweight="bold")
    message(ax, 7, 64, 38, "6  Authorization: Bearer {token}")
    message(ax, 64, 49, 32, "7  解析并校验签名、有效期")
    message(ax, 64, 79, 26, "8  角色映射 ROLE_*；写入用户属性和 SecurityContext")
    message(ax, 79, 93, 20, "9  放行并执行业务")
    message(ax, 93, 7, 14, "10  R.ok / 权限拒绝 code=403", dashed=True, color="#28734E")
    note(ax, 64, 9, 30, 6.5, "无效或过期：由过滤器捕获 → SecurityHandler\n返回 HTTP 200 + 响应体 code=401", fc=RED, ec="#C97A72", fs=7.2, color="#9C433D")
    caption(ax, "图5-2  JWT 登录鉴权时序图", y=1.4)
    save(fig, "图5-2_JWT登录鉴权时序图")


def fig_5_4():
    fig, ax = canvas((11, 13), ylim=(-3, 112))
    ax.text(50, 109.5, "地图查询、两种选车方式与条件抢占", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    start_node(ax, 48, 104)
    box(ax, 48, 96, 44, 7, "进入地图首页：查询启用站点与可用车辆\n地图不可用时保留站点/车辆列表", fc=BLUE, fs=9.5)
    diamond(ax, 48, 84, 34, 11, "选择开锁方式")
    box(ax, 23, 71, 28, 9, "扫码开锁\nZXing 识别车辆编号\n查询车辆，不校验距离", fc=GRAY, fs=9)
    box(ax, 73, 71, 28, 9, "站点列表手选车辆\n获取用户定位", fc=GRAY, fs=9)
    diamond(ax, 73, 58, 25, 10, "距离 ≤ 100 米？")
    diamond(ax, 48, 47, 44, 13, "车辆可用、无骑行中订单、无待支付账单\n余额 ≥ 起步价？")
    diamond(ax, 48, 31, 39, 11, "tryLock 条件更新成功？\n影响行数 = 1")
    box(ax, 48, 18, 43, 8, "同一事务：起始站库存 -1，生成骑行中订单\n记录开锁方式与起点，返回 orderId", fc=GREEN, fs=9)
    end_node(ax, 48, 9)
    box(ax, 86, 39, 22, 10, "失败分支\n返回明确错误提示\n车辆与订单保持原状态", fc=RED, ec="#B4534B", fs=8.8)
    arrow(ax, 48, 103, 48, 99.5)
    arrow(ax, 48, 92.5, 48, 89.5)
    arrow(ax, 39, 80, 25, 75.5, "扫码", fs=8.5)
    arrow(ax, 57, 80, 71, 75.5, "手选", fs=8.5)
    arrow(ax, 73, 66.5, 73, 63)
    arrow(ax, 23, 66.5, 39, 52.5)
    arrow(ax, 66, 54, 56, 52, "是", fs=8.5)
    arrow(ax, 82, 54, 86, 44, "否：靠近后重试", color="#B4534B", fs=8)
    arrow(ax, 48, 40.5, 48, 36.5, "全部通过", fs=8.5, text_dx=6)
    arrow(ax, 69, 47, 75, 43, "否", color="#B4534B", fs=8.5)
    arrow(ax, 48, 25.5, 48, 22, "是", fs=8.5, text_dx=5)
    arrow(ax, 67.5, 31, 75, 36, "否：车辆已被抢占", color="#B4534B", fs=8)
    arrow(ax, 48, 14, 48, 10)
    note(ax, 48, 3.8, 88, 5.5,
         "并发控制：UPDATE bike SET status=2 WHERE id=? AND status=1；后续异常回滚。服务端另含 60 秒重复开锁限流。", fs=8.2)
    caption(ax, "图5-4  地图找车与扫码开锁流程图", y=-0.6)
    save(fig, "图5-4_地图找车与扫码开锁流程图")


def fig_5_6():
    fig, ax = canvas((11, 13), ylim=(-3, 112))
    ax.text(50, 109.5, "先归还车辆并保存费用，再根据余额决定订单状态", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    start_node(ax, 46, 104)
    box(ax, 46, 96, 46, 7, "选择目的站点并提交定位\n校验订单存在、骑行中、本人操作、站点存在", fc=BLUE, fs=9.2)
    diamond(ax, 46, 84, 34, 11, "定位在站点围栏内？\n半径默认 100 米")
    box(ax, 46, 72, 44, 7, "检查启用禁停区；命中且需收费时\n按当前计费规则读取 dispatch_fee", fc=ORANGE, fs=9)
    box(ax, 46, 61, 44, 7, "计算时长、骑行费、封顶减免与调度费\n应付合计 = 骑行费 + 调度费", fc=ORANGE, fs=9)
    box(ax, 46, 50, 46, 8, "归还车辆：车辆归目的站并恢复可用\n订单写入还车信息、费用明细和规则快照", fc=GREEN, fs=9)
    diamond(ax, 46, 36, 32, 11, "钱包余额 ≥ 应付合计？")
    box(ax, 24, 23, 30, 8, "幂等扣款，写 pay_time\n订单 → 1 已完成", fc=GREEN, fs=9.5)
    box(ax, 70, 23, 30, 8, "不扣款，pay_time 为空\n订单 → 3 待支付", fc=ORANGE, fs=9.5)
    box(ax, 70, 11, 30, 7, "后续补缴：校验本人和余额\n支付成功后订单 → 1 已完成", fc=BLUE, fs=8.8)
    box(ax, 84, 84, 23, 9, "拒绝还车\n订单仍为 0 骑行中\n车辆仍在使用中", fc=RED, ec="#B4534B", fs=8.8)
    end_node(ax, 24, 11)
    arrow(ax, 46, 103, 46, 99.5)
    arrow(ax, 46, 92.5, 46, 89.5)
    arrow(ax, 46, 78.5, 46, 75.5, "是", fs=8.5, text_dx=4)
    arrow(ax, 63, 84, 72.5, 84, "否", color="#B4534B", fs=8.5)
    arrow(ax, 46, 68.5, 46, 64.5)
    arrow(ax, 46, 57.5, 46, 54)
    arrow(ax, 46, 46, 46, 41.5)
    arrow(ax, 37, 31.5, 26, 27, "是", fs=8.5)
    arrow(ax, 55, 31.5, 68, 27, "否", color="#B47726", fs=8.5)
    arrow(ax, 24, 19, 24, 12)
    arrow(ax, 70, 19, 70, 14.5)
    note(ax, 32, 4.5, 57, 5.5, "关键规则：余额不足不阻止还车；待支付时车辆已经归还，未结清前禁止再次开锁。", fs=8.2)
    caption(ax, "图5-6  还车结算业务流程图", y=-0.6)
    save(fig, "图5-6_还车结算业务流程图")


def fig_5_8():
    fig, ax = canvas((15, 10))
    ax.text(50, 97, "用户报修 — 系统预分配 — 运维受理办结 — 用户评价", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    lanes = [(17, "普通用户"), (50, "系统 / 后端服务"), (83, "运维人员")]
    for x, title in lanes:
        panel(ax, x, 51, 31, 82, title, fc="#FFFFFF")
    start_node(ax, 17, 83)
    box(ax, 17, 74, 25, 10, "选择车辆并提交报修\n故障类型、描述、图片、位置", fc=BLUE, fs=9.5)
    box(ax, 50, 74, 25, 10, "车辆 → 0 故障\n创建工单 → 0 待处理", fc=ORANGE, fs=9.5)
    box(ax, 50, 60, 25, 10, "优先级与处理时限\n刹车/轮胎：紧急 4h\n其他：一般 24h", fc=GRAY, fs=9)
    box(ax, 50, 45, 25, 10, "按在办工作量预选运维人员\n仅写 handler_id，不代表已受理", fc=PURPLE, fs=9)
    box(ax, 83, 45, 25, 9, "查看并受理工单\n工单 → 1 处理中", fc=BLUE, fs=9.5)
    diamond(ax, 83, 31, 24, 10, "办结结果")
    box(ax, 41, 20, 16, 9, "2 已修复\n车辆 → 1 可用", fc=GREEN, fs=9)
    box(ax, 60, 20, 16, 9, "3 无法修复\n车辆保持 0 故障", fc=RED, fs=8.7)
    box(ax, 17, 20, 25, 9, "报修人评价（1～5 分）\n评价不改变工单状态", fc=GREEN, fs=9)
    end_node(ax, 17, 10)
    arrow(ax, 17, 82, 17, 79)
    arrow(ax, 29.5, 74, 37.5, 74, "POST /api/repairs", fs=8)
    arrow(ax, 50, 69, 50, 65)
    arrow(ax, 50, 55, 50, 50)
    arrow(ax, 62.5, 45, 70.5, 45, "待处理工单", fs=8)
    arrow(ax, 83, 40.5, 83, 36)
    arrow(ax, 76, 27, 46, 24.5, "fixed=true", fs=8)
    arrow(ax, 83, 26, 65, 22, "fixed=false", fs=8, rad=-0.08)
    arrow(ax, 33, 20, 29.5, 20)
    arrow(ax, 52, 16, 25, 17, dashed=True, color=LINE)
    arrow(ax, 17, 15.5, 17, 11)
    note(ax, 50, 7.5, 58, 6, "辅助规则：每 10 分钟检查超时工单，仅提升优先级；不自动改派或关闭。2、3 均计为已办结。", fs=8.2)
    caption(ax, "图5-8  报修闭环流程图", y=1.3)
    save(fig, "图5-8_报修闭环流程图")


def fig_5_10():
    fig, ax = canvas((15, 10))
    ax.text(50, 97, "建议与创建独立执行；完成时的车辆迁移和对账处于同一事务", ha="center", fontsize=15,
            color=NAVY, fontweight="bold")
    box(ax, 10, 77, 18, 12, "生成调度建议\n负荷 >80%：盈余\n负荷 <20%：缺车\n贪心配对数量", fc=PURPLE, fs=9)
    box(ax, 29, 77, 18, 12, "创建任务\nMANUAL / GREEDY / TIDAL\n校验站点与数量\n不预占车辆", fc=BLUE, fs=8.8)
    box(ax, 47, 77, 14, 8, "0  待调度", fc=BLUE, fs=11, weight="bold")
    box(ax, 64, 77, 14, 8, "1  进行中", fc=ORANGE, fs=11, weight="bold")
    box(ax, 42, 62, 17, 8, "3  已取消\n0 / 1 均可取消\n不迁移车辆", fc=GRAY, fs=8.8, weight="bold")
    diamond(ax, 64, 60, 26, 11, "完成时可用车辆\n数量 ≥ N？")
    box(ax, 89, 60, 16, 9, "否：抛出异常\n整个事务回滚\n任务不改为完成", fc=RED, fs=8.5)
    box(ax, 74, 40, 26, 10, "迁移 N 辆 status=1 的可用车\n更新 station_id 与站点坐标\n车辆状态仍为可用", fc=GREEN, fs=9)
    box(ax, 48, 40, 24, 10, "重新核对全部站点库存\n按 bike.station_id 真实归属\n更新 current_count", fc=GREEN, fs=9)
    box(ax, 22, 40, 16, 8, "2  已完成\n记录完成人/时间", fc=GREEN, fs=9.5, weight="bold")
    end_node(ax, 22, 28)
    arrow(ax, 19, 77, 20, 77, "采纳建议", fs=8)
    arrow(ax, 38, 77, 40, 77)
    arrow(ax, 54, 77, 57, 77, "开始", fs=8.5)
    arrow(ax, 64, 73, 64, 65.5, "完成", fs=8.5, text_dx=5)
    arrow(ax, 47, 73, 43, 65, "取消", fs=8.2, text_dx=-4)
    arrow(ax, 64, 73, 50.5, 66, "进行中可取消", fs=7.4, rad=0.12, text_dx=-6)
    arrow(ax, 77, 60, 81, 60, "否", color="#B4534B", fs=8.5, text_dy=2)
    arrow(ax, 64, 54.5, 71, 45, "是", fs=8.5, text_dx=-2, text_dy=2)
    arrow(ax, 61, 40, 60, 40)
    arrow(ax, 36, 40, 30, 40)
    arrow(ax, 22, 36, 22, 29)
    note(ax, 50, 9, 92, 8,
         "事务一致性：站点统计更新、车辆迁移、站点对账和任务完成必须同时成功，任何一步失败均回滚；已完成任务不可取消。\n"
         "服务层允许 0 直接置为 2，主界面仍按 0→1→2 推进。", fs=8.3)
    caption(ax, "图5-10  调度任务状态与车辆同步流程图", y=1.4)
    save(fig, "图5-10_调度任务状态与车辆同步流程图")


# ================= 用例图（图3-1/3-2/3-3，高清、无内嵌图注） =================

def _uc_actor(ax, x, y, label, fs=32):
    r = 2.4
    ax.add_patch(Circle((x, y), r, facecolor="none", edgecolor=NAVY, linewidth=1.6, zorder=5))
    ax.plot([x, x], [y - r, y - r - 8], color=NAVY, linewidth=1.6, zorder=5)
    ax.plot([x - 5, x + 5], [y - r - 3, y - r - 3], color=NAVY, linewidth=1.6, zorder=5)
    ax.plot([x, x - 4], [y - r - 8, y - r - 15], color=NAVY, linewidth=1.6, zorder=5)
    ax.plot([x, x + 4], [y - r - 8, y - r - 15], color=NAVY, linewidth=1.6, zorder=5)
    ax.text(x, y - r - 19, label, ha="center", va="center", fontsize=fs, color=NAVY, fontweight="bold", zorder=5)


def _uc_ellipse(ax, x, y, label, w=17, fs=27):
    h = 9
    ax.add_patch(Ellipse((x, y), w, h, facecolor="none", edgecolor=NAVY, linewidth=1.4, zorder=4))
    ax.text(x, y, label, ha="center", va="center", fontsize=fs, color=NAVY, linespacing=1.3, zorder=5)


def _uc_positions(n):
    if n == 1:
        return [50.0]
    first, last = 13.0, 87.0
    return [first + (last - first) * i / (n - 1) for i in range(n)]


def _uc_fig(stem, actor_label, row1, row2):
    fig, ax = canvas((18, 9.5))
    _uc_actor(ax, 50, 93, actor_label)
    panel(ax, 50, 42, 92, 52, "校园共享单车调度管理系统", fc="#FFFFFF", ec="#64748B", fs=20)
    xs1 = _uc_positions(len(row1))
    xs2 = _uc_positions(len(row2)) if row2 else []
    for x, label in zip(xs1, row1):
        _uc_ellipse(ax, x, 51, label)
    for x, label in zip(xs2, row2):
        _uc_ellipse(ax, x, 29, label)
    fy = 93 - 2.4 - 15
    for x in xs1:
        ax.plot([50, x], [fy, 51 + 3.75], color=LINE, linewidth=1.0, zorder=2)
    for x in xs2:
        ax.plot([50, x], [fy, 29 + 3.75], color=LINE, linewidth=1.0, zorder=2)
    fig.savefig(OUT / f"{stem}.png", dpi=220, facecolor="white")
    fig.savefig(OUT / f"{stem}.svg", format="svg", facecolor="white")
    plt.close(fig)


def fig_use_1():
    _uc_fig("fig31", "普通用户",
            ["注册登录", "地图找车", "扫码选车开锁", "骑行计费", "还车结算"],
            ["钱包充值与账单", "故障报修", "订单申诉", "个人资料管理"])


def fig_use_2():
    _uc_fig("fig32", "运维人员",
            ["站点监控", "工单受理与办结", "车辆运维"],
            ["调度建议查看", "调度任务执行", "运营统计查看"])


def fig_use_3():
    _uc_fig("fig33", "管理员",
            ["用户与角色管理", "车辆信息管理", "站点信息管理", "禁停区管理"],
            ["订单与申诉处理", "运营数据统计", "运维人员管理"])


def main():
    global BODY
    figures = [fig_3_3, fig_4_1, fig_4_2, fig_4_3, fig_4_4, fig_4_5,
               fig_5_1, fig_5_2, fig_5_4, fig_5_6, fig_5_8, fig_5_10]
    for draw in figures:
        draw()
        print(f"已生成（含图题）：{draw.__name__}")
    BODY = True
    for draw in figures:
        draw()
        print(f"已生成（正文）：{draw.__name__}")
    print(f"输出目录：{OUT}")


if __name__ == "__main__":
    main()
