# 森罗物语厨房 1.4.0-ellan.1 预发布说明

本分支基于 EllanStudio 的 `1.3.0-prod`（`60a5d7f`），保留独立 Bukkit 插件名 `KaleidoscopeCookeryPlugin` 和 `net.kaleidoscope.cookery` API。无需安装 KaleidoscopeLib、CookeryModule 或客户端模组。

## 文件和兼容范围

- `standalone-upgrade` 产物内含 `KaleidoscopeCookeryPlugin-1.4.0-ellan.1.jar`、`kaleidoscopecookery-ce-pack.zip`、源码归档、本说明和 `SHA256SUMS`。服务器暂存的 JAR 另命名为 `KaleidoscopeCookeryPlugin-1.4.0-upgrade-gha.jar`，内部版本不变。
- 编译使用 CraftEngine 26.12。Actions 针对 26.12、26.12.1 的 Maven API 和 26.12.3、26.9.2 的发行包逐项检查引用，结果见 `verification/reports/compatibility`。另检查 225 个生产 API 成员、旧版和新版家具 tick 接口、发包方法，以及插件身份和十个 NMS 适配器。
- 首选在独立的 Leaf 26.3、JDK 25 实例上验证，分别测试 CE 26.12.3 与 26.9.2。CI 没有启动 Minecraft，静态检查不能覆盖 CE 配置加载、保护插件、数据持久化及物品渲染。当前 NMS 范围止于 MC 26.3。
- 代码与资源的来源、移植程度和已知差异见源码内的 [同步清单](docs/UPSTREAM-SYNC.md)。资源沿用包内的授权与署名，原作素材为 CC BY-NC-SA 4.0。

## 如何试用

1. 仅在隔离的预发布实例操作。备份旧 JAR、插件数据、CE 配置和资源、世界及玩家数据。先验证归档校验和，保留测试前快照。
2. 停服状态下只放一份厨房 JAR。把资源压缩包解压到测试实例的 `plugins/CraftEngine/resources/`，确认有 `kaleidoscopecookery/pack.yml`、`configuration/` 和 `resourcepack/assets/`。同命名空间只保留一份。旧服的私有配方、映射与翻译需逐项对比合并，勿直接覆盖旧目录。保留 CE 自带的 `default_templates`。
3. 冷启动后检查插件启用日志、CE 的未知行为、模板、配方及物品错误，按测试实例流程重建并加载客户端资源包。不要热替换 JAR。
4. 在测试插件的 `config.yml` 中按需加入下面的设置，每轮只改一个选项并冷启动。缺省均为关闭。

```yaml
gameplay:
  quality-as-quantity: false
  automation: false
  food-effects: false
```

开启数量模式会让新匹配的模糊配方按品质产出 3、2、1、1 倍份数，食物属性保持原值。汤锅最多 9 份。自动化会直接读取和写入相邻漏斗，未模拟原版漏斗事件、转移冷却及所有领地规则。开启前须核对跨领地物流和保护插件。食物效果涉及生物生成、掉落及 PvP。

## 验收与回退

- 用 EllanHarvest 0.2.1 验证镰刀取消、是否扣耐久。用 EllanAchievements 逐项核对翻炒、两类出锅、沙威玛、满蒸笼拆除和石磨完成，确认不会重复计数。分别安装与不安装 UltimateAdvancementAPI 进行验证。
- 试用自定义食物、两瓶不同药水和饭袋。半饱时放入能吃饱的食物，后面再放药水，吃饱时应保留后面的药水。再用一次只消耗一瓶并退玻璃瓶。检查饭袋不能递归嵌套、切槽中断、重登和倒出。测试退出垃圾桶前被其他插件切换游戏模式。
- 手持已写菜谱右键背包中的菜谱夹存入，空光标右键翻页，Shift + 右键取回。对空的已加油炒锅或已加汤底的汤锅使用选中页。摆放一排朝向相同的厨架，两架放相同食材，第三架放不匹配食材，使用菜谱后应只有前两架各发射一件。
- 验证锅盖取放、糖浆与五种果串、香煎怪物肉、大力神火腿棒、灯笼及灯笼串。分别取消切菜或翻炒的前置事件，确认不增加进度。用活塞推动沙威玛上下两半，确认无法移动且不会重复掉落。
- 开启自动化后试验漏斗、掉落物、比较器、发射器单份出菜、持续供电与第二次脉冲。卸载并重载区块，核对锅盖、份数、厨架、果篮和漏斗总数。开启食物效果后核对茶饮、面食、矿物、弹射物及幼体生成。验证受保护区域及 Folia 区域边界。
- 发现错误时停用测试实例，成套恢复旧 JAR、配置、资源、世界和玩家快照。旧版无法理解新增物品及厨架，单独降级 JAR 可能丢失内容。
