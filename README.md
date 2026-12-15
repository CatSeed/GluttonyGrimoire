# Gluttony Grimoire · 饕餮魔法书

**Minecraft Java 1.21.1 · NeoForge 21.1.268+ · Java 21**

把多余的食物存进魔法书，出门时把书放在背包里。每 10 秒，魔法书会先补饥饿值，再补饱和度。联机时，客户端与服务器都需要安装本模组。

## 玩法

1. 在工作台无序合成。放入书、生鳕鱼、生鸡肉、生牛肉和生羊肉各 1 个。创造模式也可以在「饕餮魔法书」分类中找到它。
2. 手持魔法书右键打开，点选背包或快捷栏中的食物，选择「吞食 1 个」或「全部吞食」。装满即停，最后一份超出容量的部分会损失。汤类返还碗，蜂蜜瓶返还玻璃瓶。书不会把食物的药水效果传给玩家。
3. 点击「升级魔法书」。每级消耗羽毛 ×4、皮革 ×3、兔子皮 ×1。初始容量 1000，每级增加 100，最高 32767 级。创造模式下也会消耗普通食物和升级材料。

每份食物提供的饕餮值等于营养值加上四舍五入后的饱和点数。苹果为 6 点，牛排为 21 点，整块蛋糕为 17 点。兼容通过标准食物属性提供营养值的模组食物。

同时安装[无限魔法曲奇](https://github.com/CatSeed/InfiniteMagicCookie)时，无限曲奇可以反复喂给书，不会消耗。LV0 每次加 10 点饕餮值，曲奇每升一级多加 1 点，LV10 每次加 20 点。「全部吞食」和「吞食 1 个」都只喂一次，最多加到书的容量上限。

每恢复 1 点消耗 1 点饕餮值，不足 1 点的部分向上取整。每次只使用第一本有储量的书，按快捷栏、主背包、副手顺序查找。如果其他模组统一提高了原版进食时的饥饿值和饱和度上限，书页和自动补给会跟随新上限。按 Esc 可从升级页返回主页，再按一次关书。

## How to play

Install the mod on both the client and server. Craft a book, raw cod, raw chicken, raw beef and raw mutton together in any arrangement. Use the grimoire in either hand to open it. Select a food stack and feed one item or as many as needed to fill the book. Excess points from the last item are lost. Bowls and honey bottles are returned as empty containers.

Keep the book in your inventory. Every ten seconds, the first charged book in your hotbar, main inventory or offhand restores hunger first, then saturation. Each point restored costs one Gluttony point, rounded up. Food effects do not transfer. The book displays and refills up to the limits applied by mods that raise the standard food caps globally.

With [Infinite Magic Cookie](https://github.com/CatSeed/InfiniteMagicCookie) installed, you keep the cookie after feeding it to the book. Each use adds 10 points at LV0, plus 1 per cookie level up to 20 at LV10. Both buttons feed once, up to the remaining capacity.

Each upgrade costs 4 feathers, 3 leather and 1 rabbit hide, even in creative mode. Capacity starts at 1,000 and increases by 100 per level up to level 32,767.

## 存档与许可 / Saves and license

等级和饕餮值分别保存在魔法书的 `gluttonygrimoire:level` 和 `gluttonygrimoire:gluttony_value` 数据组件中。魔法书从 1 级开始显示附魔光效，移除附魔不会降低等级。

The book stores its level in `gluttonygrimoire:level` and its charge in `gluttonygrimoire:gluttony_value`. It glints from level 1 onward. Removing enchantments leaves the level intact.

[使用许可 / License](LICENSE) · [网易版 / Original add-on](https://github.com/CatSeed/PE_FoodItem)
