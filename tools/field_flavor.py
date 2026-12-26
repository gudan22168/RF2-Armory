"""Localized one-line descriptions for the armory and TaCZ user interface."""
import json
from field_rig import ASSETS,read

GUNS = {
    'pistol': ('从警卫的枪套到矿工的腰间，处处能见到这把老伙计。','A familiar sight on the belts of guards and miners alike.'),
    'machine_pistol': ('握把藏得进掌心，火力却足以封住一道门。','Small enough for a coat pocket, loud enough to hold a doorway.'),
    'nano_mp': ('红线划过枪身，双管在近距离交火中格外凶猛。','A red stripe runs the length of this close-quarters twin-barrel.'),
    'silenced_smg': ('下一名哨兵听见的，往往只有弹壳落地。','The next sentry hears only brass hitting the floor.'),
    'shotgun': ('弧形护罩下的一点红光，是拐角处最后的警告。','A red glint under the curved shroud is the last warning around a corner.'),
    'assault_rifle': ('街垒两端的士兵，都认得这把步枪特有的三声短鸣。','On both sides of the barricade, soldiers know its three sharp cracks.'),
    'nicw': ('枪管下藏着一门小炮，专门招呼躲进掩体的敌人。','A second barrel under the rifle reaches enemies behind cover.'),
    'precision_rifle': ('红针轻轻一偏，就能指出废墟中藏着的威胁。','A twitch of the red needle betrays a threat among the ruins.'),
    'sniper_rifle': ('红色镜片的另一端，整条长街尽收眼底。','A single red lens watches the length of the avenue.'),
    'hmg': ('只要弹链还在走，这条街就没人敢过。','While the belt keeps feeding, nobody crosses the street.'),
    'mkap97': ('一簇微型榴弹从枪口散开，把整条走廊变成雷区。','A spray of microgrenades turns a corridor into a minefield.'),
    'nano_gl': ('让榴弹借墙转个弯，给下一间屋子的敌人送份惊喜。','Bank a round off the wall to surprise the next room.'),
    'wasp': ('装甲车一露头，黄蜂便亮出毒刺。','The Wasp saves its sting for enemy armor.'),
    'railgun': ('墙后的人影刚在镜中亮起，蓝白电光便穿墙而过。','A silhouette lights the scope before a blue streak cuts through the wall.')
}
MODES = {
    'nicw.rifle': ('NICW · 步枪','NICW · Rifle'),
    'nicw.launcher': ('NICW · 榴弹','NICW · Grenade')
}
def build():
    for index,locale in enumerate(('zh_cn','en_us')):
        f=ASSETS/f'lang/{locale}.json'
        labels=read(f)
        for k,words in GUNS.items():
            labels[f'rf2.gun.{k}.desc']=words[index]
        for k,words in MODES.items():labels['rf2.gun.'+k]=words[index]
        f.write_text(json.dumps(labels,ensure_ascii=False,indent=2)+'\n','utf8',newline='\n')
if __name__=='__main__':build()
