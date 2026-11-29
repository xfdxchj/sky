# SkyBlock RPG 开发任务单 v0.4

> 本文件只定义后续开发目标和验收标准；当前实现事实见 [DEV_STATUS_v0.4.md](DEV_STATUS_v0.4.md)。
> 目标：尽可能还原当前 Hypixel SkyBlock 的核心系统，针对单人游戏做必要适配。
> 技术基线：Minecraft 1.21.1、Fabric、Java 21。
> 开发原则：先检查并复用现有实现，不重复造轮子；不把基础框架当成完整玩法。
>
> **当前最高优先级：可游玩的最小闭环。** 暂停横向扩张系统，按 [PLAYABLE_VERTICAL_SLICE_PLAN.md](PLAYABLE_VERTICAL_SLICE_PLAN.md) 推进 VS-0 至 VS-6。VS 是独立的整合里程碑编号，不替代或重编号 P 阶段。

---

## 1. 通用开发与验收规则

1. 默认可以直接在 `main` 上开发，不要求每个 P 阶段单独建分支。
2. 只有在功能跨度大、实验性强、需要并行或需要独立回滚时，才使用临时分支。
3. 开发前先核对当前代码与本任务单，确认缺口真实存在。
4. 数据优先 JSON / 数据驱动；核心状态由服务端权威管理。
5. 新增存档字段必须考虑旧存档默认值、迁移和异常数据。
6. 每个功能至少提供设计说明、测试步骤和失败边界。
7. 交付时分别报告：代码提交、静态检查、Gradle build、runClient / 游戏内测试；不得混写。
8. 官方数据、社区数据和项目 fixture 必须明确标注来源；禁止编造 Hypixel 数据。
9. 任何地图资产先核验来源与许可，再决定是否进入仓库。

### 阶段状态口径

- 已完成：该阶段定义的验收项已实现并完成约定测试。
- 基础完成：核心数据结构或服务已存在，但玩法闭环或测试仍缺。
- 未开始：尚无实质实现。

---

## 2. P0：工程与基础数据

**当前：基础完成。** 后续只处理维护问题，不重写。

已有范围：
- Fabric 工程、Mod 入口、命令注册。
- 世界级 PersistentState 和 UUID 玩家档案。
- Purse、技能经验、基础属性数据。
- Profile / stats / coins / skill 等基础命令。

后续维护：
- 版本化存档迁移。
- 数据损坏保护与保存边界。
- 构建配置和依赖维护。

---

## 2.1 M1：Core 扩展 API（Life Skills 接入）

**目标：** 让附属模组使用 Core 现有玩家、技能、属性、物品、经济和奖励系统，而不复制主体系统。

- [x] Namespaced 技能注册与 XP 曲线定义。
- [x] SkillAPI 注册、查询、等级和经验入口。
- [x] PlayerDataAPI 模块数据读写入口。
- [x] 旧技能存档键迁移至 `skyblockrpg:<skill>`。
- [x] 扩展模组缺席时保留其技能 XP 和模块数据。
- [x] StatAPI：读取 Core 最终属性；补齐 Farming Speed、Fishing Fortune、Foraging Speed / Fortune 等生活技能属性。
- [x] ItemAPI：读取跨命名空间数据包物品定义。
- [x] InventoryAPI：访问 Core 逻辑背包。
- [x] CurrencyAPI：访问 Purse / Bank。
- [x] RewardAPI：发放物品、金币和技能经验。
- [x] StatEffectAPI：扩展模组 namespaced BUFF / TEMPORARY / OTHER 效果应用与按 owner namespace 移除。
- [x] SkillAPI.registerStatReward：扩展模组为自有技能注册精确等级属性奖励。
- [x] 更新 Life Skills 接口合约与测试计划。
- [ ] 用户本地 Gradle build 与 Core-only 游戏验证。
- [x] 建立独立 API smoke-test Mod 模板，验证四技能注册入口可编译调用。
- [ ] 用户本地构建 smoke-test Mod，并在游戏中验证四技能注册、物品数据包加载、存档与奖励流程。

**明确延期：** 任意 StatType 动态注册、对 BASE / EQUIPMENT / ACCESSORY / SKILL 的直接写入 API、ItemInstance、原子多奖励事务、Quest Objective 和通用事件总线。不得把未发布接口写进 Life Skills 的编译依赖。

**验收：** 见 `CORE_API_v3_TEST_PLAN.md`（v2 文档保留作历史参考）。

## 3. P1：玩家系统完善

**目标：形成所有玩法模块可统一调用的玩家成长与属性基础。**

### P1-01 属性来源管线
- [x] 引入 StatSource 来源类别（BASE、EQUIPMENT、ACCESSORY、SKILL、BUFF、TEMPORARY、OTHER）。
- [x] StatModifier 增加显式来源字段，并保留旧四参数构造兼容。
- [x] PlayerStats 增加按来源筛选的最终属性计算入口。
- [x] 将装备词条、Reforge 修正显式标记为 EQUIPMENT 来源。
- [x] 将饰品词条、Power、Tuning 修正显式标记为 ACCESSORY 来源。
- [x] PlayerProfile 提供统一 getStatModifiers() 快照与按来源过滤的 getFinalStat()。
- [x] BUFF / TEMPORARY / OTHER 效果注册、按 ID 刷新/替换、主动移除与 Overworld 游戏刻过期清理。
- [x] 效果 NBT 持久化与旧档案空列表迁移（schema 9）。
- [x] SKILL 等级属性奖励映射框架：扩展为自己注册的技能声明精确阈值和奖励值，Core 按等级派生 SKILL 来源修正；未填充未经核实的 Hypixel 数值。
- [x] 外部模块 BUFF / TEMPORARY / OTHER 属性效果写入 API（API v3，namespaced ID 校验）。
- [ ] 核对当前 Hypixel 技能等级奖励数据并录入正式配置；项目 fixture 不可冒充官方数据。
- 在现有 PlayerStats / StatModifier 上扩展。
- 区分 Base、Equipment、Accessory、Skill、Buff、Temporary、Other 来源。
- 统一最终属性查询和修正顺序。
- 支持持续时间、主动移除和过期清理；属性上下限与跨效果规则另行定义。
- 防止模块绕过管线直接改最终属性。

### P1-02 RPG 生命与战斗状态
- [x] 完成生命单位、原版生命映射、伤害分类、持久化和生命周期设计。
- [x] 建立档案迁移、伤害公式、原版伤害兼容、恢复、死亡/重生测试计划。
- [x] P1-02A：PlayerProfile 当前生命字段、schema 10 迁移、最大生命夹取；加入 Health Regen 属性标识和基础值。
- [x] P1-02B：玩家实体生命同步与登录/重生/最大生命变化生命周期（服务端同步桥已提交，待本地构建与游戏验收）。
- [x] P1-02C：DamageKind 分类与 Defense / True Defense 纯计算层已提交；尚未接入 Minecraft 伤害流程，待构建与公式测试。
- [ ] P1-02D：原版伤害桥接，避免双重护甲减伤和重复扣血。
  - [x] P1-02D-0：建立 `PlayerDamageClassifier`，将 OUT_OF_WORLD / GENERIC_KILL 标记为 BYPASS_RPG_DEFENSE；其余来源默认 NORMAL。
  - [ ] P1-02D-1（暂缓）：基于项目实际 Loom/Yarn 1.21.1+build.3 字节码核对 damage 调用顺序；用户决定先跳过该项，待后续有需要再恢复。
  - [x] 核对 Yarn 1.21.1+build.3 Javadoc 中 damage / applyArmorToDamage / modifyAppliedDamage / applyDamage 的签名与职责。
  - [ ] 获取项目实际 Loom mapped jar，核对方法体、盾牌/无敌帧、护甲耐久、DamageTracker 与 setHealth 的顺序。
  - [ ] 根据字节码证据选定唯一注入点；Javadoc 核对不等于调用顺序核验。
  - 调查记录：`P1-02D_DAMAGE_PIPELINE_INVESTIGATION.md`。
  - [ ] P1-02D-2：接入玩家近战、登记怪物攻击，并验证环境来源与原版反馈。
- [x] P1-02E-0：实现服务端 Health Regen 首版调度，按 40 个世界游戏刻结算一次，采用 `(MaxHealth / 100 + 1.5) * HealthRegen / 100`，并同步档案与原版血条；源码已提交，待本地构建和游戏验收。
- [ ] P1-02E-1：验证游戏内恢复间隔、属性加成、满血/死亡/重生/维度切换及世界暂停边界；再决定是否加入战斗状态与特殊恢复规则。
- [ ] P1-02F：死亡、重生、断线、维度切换和环境伤害边界。
- [ ] 用户本地 Gradle build、runClient 与游戏内验收。

设计：`P1-02_RPG_HEALTH_DESIGN.md`；测试：`P1-02_RPG_HEALTH_TEST_PLAN.md`。

### P1-03 技能成长
- 正式技能定义、最大等级、经验表和版本化数据。
- 技能等级属性增益与解锁。
- XP 来源接口、奖励规则和防重复结算。
- 12 个现有 SkillType 仅作为内部 ID 起点；按当前 Hypixel 实际技能体系核对后确定首发范围。
- 替换临时线性 XP 曲线，不将占位曲线作为正式数据。

### P1-04 HUD 与状态界面
- HP、Defense、Mana / Intelligence、Purse 等基础展示。
- 技能等级和经验进度。
- 低频更新与客户端性能控制。

### P1 验收
- 各模块通过统一接口读取最终属性。
- 装备、饰品、技能和 Buff 的属性叠加符合规则。
- 玩家 RPG 生命与原版伤害流程不互相重复结算。
- 技能升级能产生实际效果。
- 退出重进后玩家状态正确保存。

---

## 4. P2：物品、实例与装备系统

**目标：把现有 ItemDefinition、逻辑背包、装备、Accessory Power、Tuning 和 Reforge foundation 整合为稳定物品体系。**

### P2-01 ItemInstance
- [x] P2-01A：ItemInstance 数据模型、UUID 身份、状态校验与堆叠规则（源码已提交；待本地构建与规则测试）。
- [ ] P2-01B：版本化 NBT 持久化与旧 items/equipment/accessoryBag/reforges 无损迁移（已提交编解码器和纯迁移基础；尚未接入活动档案，待构建与迁移测试）。
- [ ] P2-01C：Inventory 实例存储、装备/饰品原子移动与旧 API 聚合兼容。
- [ ] P2-01D：新增 API-owned 只读实例 DTO/查询能力，保持 API v3 现有方法签名。
- 设计：`P2-01_ITEM_INSTANCE_DESIGN.md`；测试：`P2-01_ITEM_INSTANCE_TEST_PLAN.md`。
- [x] 明确区分静态 ItemDefinition 与动态 ItemInstance。
- [x] P2-01A：新增不可变 ItemInstance、实例 UUID、定义级校验、状态更新、拆分/合并规则与扩展 NBT 防御性复制。
- [ ] P2-01A：Java 21 Gradle 构建及规则测试；未通过前不得接入活动档案迁移（P2-01B 的编解码/纯迁移基础可独立静态审查）。
- 实例字段至少考虑：唯一实例 ID、Reforge、Enchantments、Stars、Upgrade Level、附加数据。
- 定义堆叠规则：有实例状态的物品不能错误合并。
- [x] P2-01B 基础：ItemInstance NBT v1 编解码器与 Reforge 兼容校验。
- [x] P2-01B 基础：旧库存纯迁移器，生成实例及容器引用，隔离未知/超容量/损坏数据并保留未知顶层扩展。
- [ ] P2-01B 完成：接入活动档案存储、版本化迁移入口、重复加载稳定性和备份恢复测试。
- NBT 序列化、反序列化、旧数据迁移和复制安全。

### P2-02 Minecraft 物品表现
- 将 SkyBlock 物品映射到可实际获得的 Minecraft Item。
- 服务端校验物品身份和数据，不能仅凭显示名称识别。
- 图标、名称、Lore、稀有度颜色和 Tooltip。
- 防止玩家通过原版合成、铁砧或其他途径复制/篡改关键数据。

### P2-03 装备与属性
- 继续使用现有装备槽和装备逻辑。
- 装备、卸下、替换、背包满时的事务安全。
- 装备属性与 P1 属性来源管线对接。
- 后续扩展 Bow、Pickaxe、Axe、Drill 等专用槽位或工具类型。

### P2-04 饰品体系整合
- 保留现有 Accessory Bag、Accessory Power、Power、Tuning 基础。
- 将饰品升级线、重复规则、实例身份和属性贡献迁移到 ItemInstance。
- 补充 Enrichment、饰品效果和解锁规则时必须基于核实过的当前数据。

### P2-05 附魔与 Reforge
- 附魔定义、等级、冲突、效果和结算。
- 扩展现有 Reforge foundation：兼容性、稀有度、费用、Reforge Stone 和特殊效果。
- 附魔与 Reforge 不得重复叠加或绕过属性管线。

### P2 验收
- 两个相同定义的物品可保存不同实例强化状态。
- 物品可获得、移动、装备、卸下、存档和重载。
- Tooltip 展示与服务端真实数据一致。
- 背包满、替换装备、堆叠和迁移边界无物品丢失或复制。

---

## 5. P3：战斗与怪物闭环

**目标：把已有伤害、怪物注册、独立 HP 和 mob 数据补成可持续游玩的战斗循环。**

### P3-01 伤害管线
- 统一基础伤害、Strength、暴击、增伤、目标 Defense、最终伤害和击杀结算。
- 后续接入附魔、武器能力、Combat 等级、Ferocity 等机制。
- 区分玩家、怪物、环境和其他伤害来源，防止重复处理。

### P3-02 怪物行为与生成
- 保留现有 MobDefinition / MobRegistry / Mob HP。
- 区域刷怪表、刷怪点、刷新数量、距离和重生时间。
- 按需要实现自定义实体或可配置 AI。
- 普通、远程、精英和特殊怪物分层实现。

### P3-03 掉落与奖励
- 将 MobDropDefinition 接入真实击杀结算。
- 固定、随机、概率、数量区间和条件掉落。
- Magic Find 等接口预留并按真实机制实现。
- 统一发放物品、金币、Combat XP，保证只结算一次。

### P3-04 战斗反馈
- 伤害数字、暴击、怪物 HP / 血条、击杀提示。
- Boss 血条接口。
- 伤害来源和异常状态提示。

### P3 验收
玩家可完成：获得装备 → 找到区域怪物 → 战斗 → 受伤与恢复 → 击杀 → 获得掉落和经验 → 存档重载。

---

## 6. P4：成长、收集、任务与 NPC

**目标：在已有 NPC、Quest、GUI 基础上，形成探索和长期成长循环。**

### P4-01 Collections
- 采集累计、等级、奖励、解锁条件和 UI。
- 先实现 Wheat、Cobblestone、Coal、Iron、Gold、Diamond、Rotten Flesh、Bone 等基础类别。
- 与 P6 采集事件对接；采集事件未完成前先做数据框架。

### P4-02 配方与制作
- 配方注册、材料需求、解锁条件、制作结果和经验。
- 服务端检查材料并以事务方式扣除与发放。
- 配方来源关联 Collection、NPC、任务等。

### P4-03 任务系统扩展
- 保留现有接取、完成、奖励和 talk_to_npc 基础。
- 增加击杀、收集/交付、采集、制作、到达区域、Boss 等目标。
- 任务链、前置条件、阶段目标、追踪和失败/放弃规则。
- GUI 对话选项与任务状态联动。

### P4-04 Bestiary
- 击杀计数、怪物等级/家族归档、阶段奖励。
- 与 MobRegistry 和击杀事件统一，不重复计数。
- Bestiary 信息页面。

### P4-05 NPC 与交互
- 从临时 villager stand-in 逐步升级为可配置外观、位置、交互和日程。
- 分支对话、点击选项、商店和任务入口。
- NPC 内容与地图坐标分离，方便地图调整。

### P4 验收
采集或击杀 → 记录 Collection / Bestiary → 解锁配方或任务 → 完成目标 → 发放奖励 → 存档正确。

---

## 7. P5：世界、地图与私人岛

**目标：把已有 Region、Warp、Island、Structure Import 和 Connection 框架变成可探索的 SkyBlock 世界。**

### P5.0 地图基础
- 维护 Region、Warp、Island 的 JSON 定义和坐标验证。
- 地图数据与 Java 系统分离。
- 测试 fixture 与真实地图数据严格区分。

### P5.1 结构资源导入
- 维护原生 NBT 结构导入、坐标、旋转、镜像和边界检查。
- 增加批量导入、结构清单、缺失资源检查和版本信息。
- 导入过程必须支持预检与失败保护。

### P5.2 岛屿连接
- 保留桥梁、传送路线和 Warp 关联。
- 后续完善桥面支撑、栏杆、视觉效果、交互入口和路线图。
- 所有连接端点必须与对应 Warp / Region 数据一致。

### P5.3 Integrated world save (Hub + public destinations)
- [x] 上传 `worlds/integrated/` 普通 Minecraft 世界存档（205 个文件；提交 `14c83d3`，后续 main `6f4f7a7`）。
- [x] 明确采用一个世界存档、同一 Overworld 多个远距离区域、Warp 传送连接；保留提供的原始坐标，不再拼接或结构切片重建。
- [x] 建立仓库级初步审计记录：`INTEGRATED_WORLD_SAVE_AUDIT.md`。
- [ ] 解码 `level.dat`，确认 DataVersion、版本、世界出生点、生成器和维度信息。
- [ ] 扫描所有 MCA 区块头与 Chunk NBT，确定实际占用范围、各区域边界和缺失/损坏区块。
- [ ] 验证 Minecraft 1.21.1 / Fabric 兼容性；检查 Forge 残留配置和维度数据。
- [ ] 清理公开仓库中的 `session.lock`、个人 playerdata/stats/advancements；核验地图再分发许可。
- [ ] 将世界识别从单点 Void biome 检查改为显式标记 + 结构校验；普通世界不得受影响。
- [ ] 测量 Hub 实际出生点、落脚高度、朝向、NPC/服务点、传送入口与边界。
- [ ] 将 Hub 和其他目的地区域接入现有 WarpManager；只启用已测量且通过安全落点验证的目的地。
- [ ] 校验私人岛分配器与地图真实占用范围不冲突。
- 地图坐标、NPC 配置和玩法逻辑保持分离；禁止将 integrated save 切片后搬到新坐标。

### P5.4 Private Island
- 玩家与岛屿绑定、创建、访问和删除策略。
- 独立岛屿存档或可靠的空间分区方案。
- 建造权限、保护边界、岛屿等级、扩建和访客权限。
- Minion 放置与岛屿规则对接。

### P5.5 其他区域与地图工具链
- Gold Mine、Deep Caverns、The Park、Dungeon Hub、Spider's Den、The End、Dwarven Mines、Crystal Hollows、Crimson Isle、Farming Islands 等均已列入 integrated save 的坐标布局；逐个完成边界/落点审计后再启用。
- 仅对独立 NBT 结构资产保留结构导入工具；integrated save 不进行切片、坐标变换或重新拼装。
- 工具链重点改为世界存档版本检查、MCA/Chunk NBT 扫描、占用区间分析和地图完整性报告。

### P5 验收
- 可在 Hub、Private Island 和已导入区域间移动。
- Region、Warp、NPC、怪物和资源点坐标一致。
- 私人岛归属、权限、建造和存档互不串档。
- 地图资源缺失或导入失败时不会破坏已有世界。

---

### P5.4 Private Island foundation

**代码基础已提交，等待本地构建与游戏测试。**

- [x] 每个玩家 UUID 一个私人岛屿记录。
- [x] 世界级 PersistentState 保存归属与位置。
- [x] 天空网格分配与空域预检。
- [x] 创建、回家和信息命令。
- [x] 初始非所有者方块破坏/标准方块交互保护。
- [ ] 单人世界创建、回家、重启持久化测试。
- [ ] 双玩家/LAN 所有权保护测试。
- [ ] 验证不同种子、世界边界和已占用天空区域的失败行为。
- [ ] 后续增加访客权限、扩建、岛屿等级、Minion 和完整保护。

详细测试见 `P5.4_PRIVATE_ISLAND_TEST_PLAN.md`。

## 8. P6：生活职业

**目标：形成非战斗资源生产与成长循环。**

**当前仓库情况（2026-11-27）：** 独立工程 `life-skills/` 已在 main 提交首版 Mining / Fishing / Farming / Foraging 代码与数据（提交 `e2ee2b3`）。这是 P6 的初始实现，不代表 P6 验收完成。Core 继续只维护公共 API、玩家档案、属性/物品/奖励底座；生活技能具体玩法由独立模组维护。首版仍缺 GUI、Collection、钓鱼热点、真实地图/矿区等，并需核验编译、运行和掉落/XP闭环。

### P6-01 Mining
- 矿物、矿点刷新、Mining XP、Mining Fortune / Speed、工具、Collection 和配方。
- 后续接入 Dwarven Mines、Crystal Hollows 等区域机制。

### P6-02 Farming
- Garden / 农田、作物、生长、收获、Farming XP、Farming Fortune、工具和订单。
- 作物采集事件接入 Collection。

### P6-03 Fishing
- 钓鱼、鱼类定义、钓点、Fishing XP、Fishing Speed、稀有鱼和特殊事件。

### P6-04 Foraging
- 树木、木材采集、Foraging XP、工具和 Collection。
- 根据当前 Hypixel 版本核对 Foraging 机制与地图内容。

### P6 验收
每个职业至少形成：工具/条件 → 采集操作 → 资源结算 → XP → 等级成长 → 解锁内容 → 存档。

---

## 9. P7：Minion、仓库与单机经济扩展

**已有基础：** Purse、Bank、基础商店和买卖结算已经存在。本阶段不重复建设基础金币和普通商店。

### P7-01 Minion
- Minion 类型、等级、放置、工作范围、生产周期和储存。
- Fuel、Upgrade、离线生产结算。
- 时间戳结算，避免每 tick 处理所有 Minion。
- 与岛屿权限、Collection 和资源价格对接。

### P7-02 仓库与背包
- Personal Storage、Backpack、Ender Chest 扩展。
- Accessory Bag 与现有系统统一。
- 容量、分页、移动事务和存档兼容。

### P7-03 Bazaar 单机模拟
- 商品、买入/卖出订单、数量、价格和手续费规则。
- 使用 NPC / 系统订单模拟市场，不依赖真实在线玩家。
- 明确市场价格生成和刷新规则，避免随机价格破坏经济。

### P7-04 Auction House 单机化
- NPC 委托、系统挂牌和模拟竞价/固定价格购买。
- 物品实例数据必须完整保留。
- 防止重复领取、重复扣款和交易状态不一致。

### P7-05 经济平衡与记录
- 交易记录、金币来源/消耗统计、价格配置和防重复结算。
- 商店、Minion、Bazaar、Auction House 使用统一交易服务。

### P7 验收
Minion 可持续生产；仓库可存取；市场订单可创建、成交和结算；所有金币与物品变动可追踪且不会重复发放。

---

## 10. P8：Slayer 与 Boss

### P8-01 Slayer 基础
- Slayer NPC、任务接取、指定怪物击杀、Slayer XP、等级、Boss 召唤和奖励。

### P8-02 Boss 框架
- 阶段、技能、特殊机制、血条、掉落和结算。
- 与 P3 伤害、怪物、掉落和 P4 Bestiary 共用接口。

### P8-03 内容顺序
Revenant Horror → Tarantula Broodfather → Sven Packmaster → Voidgloom Seraph → Inferno Demonlord。

### P8 验收
接取任务 → 击杀指定怪物 → 召唤 Boss → 完成战斗 → 正确结算 XP、掉落和奖励。

---

## 11. P9：Dungeon

### P9-01 实例管理
- 创建、进入、退出、实例状态、难度、进度和结算。
- 单人实例清理和异常退出恢复。

### P9-02 房间系统
- Room Registry、模板、连接、生成、边界和 Boss 房间。
- 房间布局与结构导入工具链对接。

### P9-03 Dungeon 玩法
- 普通/精英怪、Secrets、Puzzle、Trap、Mini Boss、Boss、计时和评分。

### P9-04 Dungeon 装备与职业
- Dungeon Item、Stars、Class、属性缩放和升级。

### P9-05 Floor
Entrance → Floor I–VII。
单人模式必须重新平衡怪物、Boss、机关、评分和奖励，不能直接照搬多人模式数值。

### P9 验收
进入实例 → 生成房间 → 完成挑战 → 击败 Boss → 计分 → 发奖 → 清理实例。

---

## 12. P10：后期内容

按核心系统成熟度逐步推进，不在基础循环未完成时提前堆砌大量后期数据。

- Advanced Mining：Dwarven Mines、Crystal Hollows、Commission、Heart of the Mountain。
- Crimson Isle：Faction、区域任务、Kuudra 和高级装备。
- Rift：独立机制、货币、区域、任务和装备。
- 高级养成：Pets、Pet Items、高级 Accessories、装备强化和高级附魔。
- 活动与特殊玩法：Dragon、特殊 Boss、节日活动和限时奖励。
- 其他当前版本新增区域与系统。

---

## 13. PX：整合、平衡与发布

### PX-01 系统整合
统一玩家、属性、装备、战斗、技能、Collection、经济、Minion、地图、Slayer 和 Dungeon 接口。

### PX-02 存档与迁移
正常保存/读取、异常退出、大量物品实例、Minion 离线结算、Dungeon 清理、版本迁移和备份恢复。

### PX-03 性能
实体与刷怪数量、Minion 数量、区域加载、结构生成、Dungeon 生成、HUD 更新和存档频率。

### PX-04 平衡
装备曲线、怪物强度、金币速度、掉落概率、技能升级速度、Boss 难度和职业收益。

### PX-05 发布
Mod 构建、资源整理、配置、默认存档、安装说明、版本说明、更新日志和备份迁移。

### PX 验收
干净环境可构建和启动；核心循环完整；旧存档可迁移；无已知严重复制/丢失漏洞；性能与平衡达到可长期游玩标准。


### VS-1 本轮进度补充（2026-11-27）

- [x] 首次进入自动创建私人岛并传送（源码提交；待本轮回归构建/游戏验收）。
- [x] 将单一浮岛生成逻辑升级为主岛+副岛的项目自有布局（源码提交；待验收）。
- [x] 加入初始箱子物资和 Jerry NPC 定义（源码提交；待验收）。
- [x] 加入装饰性 Hub Portal 与 Minion 展示底座（均非功能实现，已在文档标明）。
- [ ] 最新提交后重新执行 Gradle build。
- [ ] runClient 验收首次生成、箱子物品、Jerry 交互、保护边界和重连不重复生成。


### P5 地图内置组装进度补充（2026-11-28）

- [x] 将地图资源交付方向改为 Mod JAR 内资源（社区资产仅本地/私有构建 opt-in，许可未确认前不默认公开打包）。
- [x] Hub NBT 构建时切成 48 个 vanilla structure slices，并生成逻辑地图 manifest。
- [x] 新增 MapRegistry / MapDefinition，验证结构引用、切片边界、不重叠与完整覆盖。
- [x] 新增 MapWorldData / MapAssemblyManager：整图空气预检、分 tick 放置、保存检查点和安全恢复策略。
- [x] 新增 /skyblock map generate 与 /skyblock map status 管理命令。
- [x] 移除 CI 的外置 datapack staging / artifact 上传步骤及 Gradle 导出任务。
- [ ] 本地构建与游戏内验证地图生成、预检失败保护和重启恢复。
- [ ] 实测 Hub NBT 源坐标框架、生产目标原点与 POI 坐标变换。
- [ ] 根据真实地图测量结果调整 Hub POI / Region / Warp / NPC 坐标。
- [ ] 完成地图自动首次生成、首次进入 Hub 路由与功能实体恢复。
- [ ] 核验社区地图再分发许可，未授权前不得公开发布内置地图的 JAR。
