# P2-01 ItemInstance 测试计划

> 状态：P2-01A、P2-01B 已提交。P2-01C 已将背包、装备槽和 Accessory Bag 统一迁移为 ItemInstance UUID 引用；Reforge 随实例保存，旧 ID 视图仅作为兼容输出。最新构建与游戏内持久化测试仍待 CI/本地验证。

**当前实现说明（2026-11-29）：** `PlayerInventory` 使用单一实例表和三类容器引用（`inventoryRefs`、`equipmentRefs`、`accessoryRefs`），库存格式为 v3，玩家档案版本为 12。旧 ID/count、equipment、reforges、accessoryBag 仅作为兼容视图/迁移输入；新格式以 UUID 引用和实例自身的 `reforgeId` 为准。当前尚未完成自动化测试覆盖，以下项目仍需 CI 与游戏内验证。

## A. 实例身份与状态（P2-01A）

1. `ItemInstance.create(definition, count)` 为每个新堆叠生成非空 UUID，并保留正确 definitionId。
2. 两个相同 definitionId 的装备获得不同 UUID。
3. `validateAgainst` 拒绝 definitionId 不匹配、超过 maxStackSize、不可重铸定义却带 Reforge 的实例。
4. count 必须在 1..64；stars 必须在 0..10；upgradeLevel 不得为负；附魔等级必须在 1..255，附魔数量不得超过 64。
5. customData 的嵌套深度、节点数、键长和字符串长度超限时拒绝。
6. `customData()` 返回副本；修改返回值不得改变原实例。
7. 对实例应用 Reforge、Enchantments、Stars、Upgrade Level、customData 后，原实例不变，新实例保留原 UUID。
8. 两个相同 definitionId 的装备分别修改强化状态，状态互不影响。
9. 普通无状态堆叠可合并；任一实例带状态后不可合并。
10. 普通堆叠拆分后两个堆叠具有不同 UUID，数量之和保持不变；余量保留原 UUID，新拆出堆叠使用新 UUID。
11. 合并后目标 UUID 保留，源实例由调用方从容器移除。
12. count>1 的堆叠尝试加入任意实例状态必须失败，不得悄悄减少物品数量。
13. split 对有状态实例必须失败；amount<=0 或 amount>=count 必须失败。
14. 未知 definitionId、非法 UUID、负 count、超最大堆叠数、非法星级/升级等级、非法附魔等级和过大 customData 被拒绝或隔离。

## B. NBT 编解码（P2-01B）

1. ItemInstance 编码后解码，UUID、definitionId、count、Reforge、Enchantments、Stars、Upgrade Level 和 customData 完全一致。
2. 不支持的实例格式版本、非法 UUID、未知 definitionId、超堆叠数和不兼容 Reforge 被拒绝并由上层隔离。
3. 缺少必需字段、字段类型错误、错误的 enchantment list 元素类型被拒绝，不得静默按空数据读取。
4. NBT customData 往返后内容一致；修改输入或读取副本不改变原实例。
5. 有状态实例解码后仍强制 count=1；无状态实例 count 不超过 ItemDefinition.maxStackSize。
6. customData 中的 byte/int/long array 与字符串合计超过 64 KiB 时拒绝；未超限的嵌套数据往返一致。

## C. 旧格式纯迁移（P2-01B）

1. 仅含旧 items 列表的档案迁移后，各有效 itemId 总数完全一致。
2. 超过单堆叠上限的物品按 maxStackSize 拆成多个实例，数量总和保持一致。
3. inventoryRefs、equipmentRefs、accessoryRefs 均指向实例表中已编码的 UUID，且一个实例只属于一个容器位置。
4. 旧 equipment 每个有效槽位迁移成独立 count=1 实例，装备槽引用该实例；合法 Reforge 跟随实例。
5. 未知或不兼容 Reforge 单独进入 quarantine，装备本体仍保留为无 Reforge 实例。
6. 旧 accessoryBag 的数量、顺序和重复饰品保留。
7. 未知物品、无效数量、超容量、损坏字段、错误 NBT 类型进入 quarantine，不得静默丢失。
8. 未识别的旧库存顶层字段原样保存在 legacyExtensions。
9. 已迁移数据不得再次作为旧格式输入；重复迁移必须明确失败。
10. 迁移函数不得修改输入 NBT；迁移结果不得引用输入的可变 NBT 对象。

## D. 活动档案接入（P2-01C，部分实现）

1. 缺少新字段的 schema 10 及更早档案均可加载。
2. 旧 items、equipment、reforges、accessoryBag 在首次加载时转换为实例和 UUID 容器引用。
3. 新格式保存/重载后 instanceId 稳定，不重复生成实例 ID。
4. 未知旧字段保存在 legacyExtensions；非法/孤立实例和引用进入 quarantine。
5. 备份恢复与版本回滚不丢失 quarantine 和 legacyExtensions。
6. Core-only 与 Core + Life Skills 均能加载旧档案并正常保存。

## E. Inventory 原子操作（P2-01C，代码已接入，待验证）

1. 添加/移除普通堆叠时容量和数量正确。
2. 装备替换时先从背包移出目标，再把旧装备按原 UUID 放回；失败时恢复完整快照。
3. count=1 装备移动时 UUID 不变；堆叠拆出一件时余量保留原 UUID，新装备获得新 UUID。
4. 卸下失败时装备槽保持不变；成功时实例 UUID 不变。
5. Accessory Bag 放入/取出保留 UUID；重复饰品仍按现有升级线规则计算。
6. Reforge 只保存在装备实例上，不会因同槽位替换污染新装备。
7. 任何失败操作前后物品总量、实例 ID 集合和容器引用保持不变。
8. 新格式每个实例必须且只能被一个容器引用；重复、非法和孤立引用进入 quarantine。

## F. API 回归（P2-01C/D）

1. API v3 旧 InventoryAPI.getCount/add/remove 签名与行为继续可用。
2. RewardAPI.giveItem 仍能添加无状态扩展材料。
3. Life Skills 的 4 个 namespaced 技能、模块数据和物品奖励不受实例迁移影响。
4. Core-only 启动不依赖 Life Skills。
5. Core + Life Skills 可同时加载，扩展仍只依赖公开 API。
