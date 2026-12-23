"""Side Chapter: Botania Mastery (optional)."""

from ftbq_core import Chapter, Node


def build_ch7b() -> Chapter:
    ch = Chapter(
        "ch7b",
        "14_botania",
        "植物魔法：花语与魔力",
        "botania:terrasteel_ingot",
        order_index=9,
        desc="符文祭坛、火花传魔、泰拉钢、精灵门贸易与盖亚魂锭。",
        optional=True,
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch7b", "botania_hub", "植物魔法进阶",
            check="开启",
            icon="botania:runic_altar",
            deps=["s2:manasteel"],
            desc="魔力池与魔力钢已在第二阶段做好，从魔力珍珠/钻石与符文祭坛起步。",
            shape="hexagon", size=1.7, pos=(-6.0, 0.0),
        ),
        Node(
            "ch7b", "mana_pearl", "魔力珍珠",
            items=["botania:mana_pearl"],
            deps=["botania_hub"],
            desc="末影珍珠投入魔力池浸润而成，合成符文和泰拉钢都要用到。",
            pos=(-4.25, -1.75),
        ),
        Node(
            "ch7b", "mana_diamond", "魔力钻石",
            items=["botania:mana_diamond"],
            deps=["botania_hub"],
            desc="钻石投入魔力池浸润而成，做符文祭坛与凝聚泰拉钢的必需材料。",
            pos=(-4.25, 1.75),
        ),
        Node(
            "ch7b", "runic_altar", "符文祭坛",
            items=["botania:runic_altar"],
            deps=["mana_pearl", "mana_diamond"],
            desc="用魔力发射器供魔合成各类元素与季节符文；进度条满后丢一块活石上去，再用森林法杖右键完成。",
            shape="gear", size=1.6, xp_reward=15, pos=(-2.5, 0.0),
        ),
        Node(
            "ch7b", "mana_spark", "火花",
            items=["botania:mana_spark"],
            deps=["runic_altar"],
            desc="放在魔力池和泰拉凝聚板上方，实现大流量无线传魔，传魔速度比普通发射器快得多。",
            pos=(-0.75, 0.0),
        ),
        Node(
            "ch7b", "terra_plate", "泰拉凝聚板",
            items=["botania:terrestrial_agglomeration_plate"],
            deps=["mana_spark"],
            desc="放在活石与青金石块交错摆成的 3×3 底座中央，插上火花从附近魔力池抽魔来合成泰拉钢。",
            pos=(0.75, 0.0),
        ),
        Node(
            "ch7b", "terrasteel_ingot", "泰拉钢锭",
            items=["botania:terrasteel_ingot"],
            deps=["terra_plate"],
            desc="向泰拉凝聚板同时丢下魔力钢锭、魔力珍珠和魔力钻石，消耗半池魔力凝成 &a泰拉钢锭&r。",
            shape="gear", size=1.7, xp_reward=25, pos=(2.5, 0.0),
        ),
        Node(
            "ch7b", "elven_gateway", "精灵门核心",
            items=["botania:elven_gateway_core"],
            deps=["terrasteel_ingot"],
            desc="用活木和发光活木搭好门框，两侧放满魔力的魔力池和自然水晶，用森林法杖右键核心即可开启精灵门。",
            pos=(4.25, 0.0),
        ),
        Node(
            "ch7b", "elven_spreader", "精灵魔力发射器",
            items=["botania:elven_mana_spreader"],
            deps=["elven_gateway"],
            desc="用精灵门换回的梦之木合成，单发魔力量和传输距离都高于普通发射器，用来给奥术 ME 控制器供魔很稳。",
            pos=(5.75, -1.75),
        ),
        Node(
            "ch7b", "elementium_ingot", "源质钢锭",
            items=["botania:elementium_ingot"],
            deps=["elven_gateway"],
            desc="将魔力钢锭投入开启的精灵门，即可向精灵世界换回闪耀绯光的源质钢锭。",
            pos=(5.75, 1.75),
        ),
        Node(
            "ch7b", "gaia_ingot", "盖亚魂锭",
            items=["botania:gaia_ingot"],
            deps=["elementium_ingot", "elven_spreader"],
            desc="在信标旁搭好盖亚水晶阵，用泰拉钢召唤盖亚守护者获取盖亚之魂，再与泰拉钢合成盖亚魂锭。",
            shape="hexagon", size=1.8, xp_reward=30, pos=(7.5, 0.0),
        ),
    )
    return ch
