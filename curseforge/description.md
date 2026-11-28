**The Man From The Fog Bug Fixes** is a comprehensive bug-fix, stability, anti-griefing, compatibility, and performance patch mod for **The Man From The Fog (`1.4`, Minecraft 1.20.1 Forge)**.

Every fix is derived from a 100% line-by-line audit of all **70** Java classes, **23** datapack files, and **115** client assets in The Man From The Fog, combined with community issue verification — preserving vanilla gameplay, default config values, and horror atmosphere while providing granular switches in `themanfromthefogbugfix-common.toml` and `themanfromthefogbugfix-client.toml`.

## Key Fixes & Optimizations

### Crash Guards, Save Safety & Dedicated Server Fixes
- **Permanent Movement Speed Save-Corruption Fix (`EntchantmentTickProcedure`)**: Removes the unconditional every-tick `MOVEMENT_SPEED.setBaseValue(0.135 / 0.1)` overwrite applied to every player on both sides (which wiped out base speed changes from other mods/modpacks and corrupted player saves on uninstall), replacing it with a clean server-side transient `AttributeModifier` (`+0.035`) while wearing `Fog Speed` boots.
- **`Optional.orElse(null)` `Ticking Entity` NPE Fixes**: Eliminates all 43 unsafe `.orElse(null)` dereference sites across 8 procedures — directly fixing the widespread `NullPointerException: Cannot invoke "Entity.m_9236_()" because "Optional.orElse(Object)" is null` crash on death jumpscares, gazing, and stage transitions.
- **Dedicated Server & Core Thread Safety**: Removes all 7 client-only `Minecraft.getInstance()` `checkGamemode` calls across 4 procedures plus client-class leaks in `ManModVariables`; hardens `ManMod.workQueue` (`tick <= 0` leak clamp, `O(N)` removal, exception isolation, server-stop cleanup); wraps all 3 parallel `FMLCommonSetupEvent` `addNetworkMessage` calls in `enqueueWork`; hardens `ManModVariables` (`FakePlayer` guards, `reviveCaps()`, null NBT guards, symmetric `SavedDataSyncMessage` codecs).
- **Mod Compatibility Fix (*Sanity: Descent Into Madness* Sound & Death-Screen Text Loss)**: Replaces all 4 unfiltered `/stopsound @p` commands (`ClientboundStopSoundPacket(null, null)` killing every ticking loop sound of every mod) with targeted `ClientboundStopSoundPacket` calls stopping only `man:loop`, `man:look`, and `man:safety_instructions`; fixes `JumpscareingameOverlay` mutating GL blend/depth state outside its active check on `DeathScreen` and moves jumpscare timing to a per-player S2C packet + client tick countdown (fixing framerate-bound flicker and server-wide broadcast storms).

### Block-Breaking, Anti-Griefing & Server TPS
- **8-Fold Block-Breaking Repair (`ManaggresiveOnEntityTickUpdateProcedure`)**:
  - Removes the hardcoded `Level.OVERWORLD` override so chases in the Nether/End break blocks in the **current dimension** instead of force-loading and destroying Overworld coordinates.
  - Enforces `destroySpeed >= 0.0F` so Bedrock, End Portal Frames, Command Blocks, and Barriers can never be broken, and setting `block_hardness = -1.0` properly disables normal block breaking instead of breaking only Bedrock.
  - Unifies raycast distance and skips Air (`0.0F`), enforces `GameRules.RULE_MOBGRIEFING`, makes Search mode respect `break_blocks = false` and container protection (`man:container` expanded with Shulker Boxes, `#forge:chests`, `#forge:barrels`, plus optional protection for all `Container` BlockEntities).
  - Eliminates per-tick climbing `queueServerWork` spam, per-tick wrong-target `execute ... tp` command storms, `DATA_BreakTimer` endless both-side sync spam, `CAVE_AIR`/plant crawl locking, and 45× redundant raycasts per tick.
- **Anti-Through-Wall Gaze & 100× Raycast Optimization (`LookProcedure`)**: Moves gaze detection to server-only with a single `VISUAL` line-of-sight clip that stops at solid walls (fixing 300-block through-wall aggro and eliminating 303 raycasts/tick/player on both sides).

### Spawning, Entities, Hitboxes & Gameplay Repairs
- **Global Spawn Timer & `mftfhang` Overhaul**: Moves `TimerglobalProcedure` to a single server-side `ServerTickEvent` (fixing `N`-player `N`× spawn speedups, every-tick `syncData` packet storms, hardcoded initial `5000` reset ignoring config, `==` stage lockups, and dead `renderfog_*` scans); enforces `GameRules.RULE_DOMOBSPAWNING`, `Difficulty.PEACEFUL`, and `Level.OVERWORLD`; replaces broken `spreadplayers` with safe native surface sampling.
- **Hanging Man (`mftfhang`) Fixes**: Fixes swapped `world.getHeight(..., getZ(), getX())` far-chunk deadlock, fixes `WorldGenRegion` bypassing daytime checks, changes `MobCategory.AMBIENT` to `MONSTER`, restricts `mftfhang_biome_modifier.json` from `forge:any` to `#minecraft:is_overworld` (stopping Nether infinite `LEVITATION` floating), and enforces `enable_spawning`, Peaceful, and vanilla darkness checks.
- **Entity Hitboxes, Tracking & Loot**: Clamps entity tracking ranges from `200`/`64` chunks (`3,200`/`1,024` blocks) to `12`/`10`/`8` chunks; gives `ManaggresiveEntity` a dynamic hitbox (`0.6 × 2.8` standing matching the 3.22-block model, switching to `0.5 × 0.9` when crawling — configurable); fixes double-lightning/triple-sound & chunk-reload `deadline` resets on `Managgresive` spawn; removes duplicate `LookAtPlayerGoal`s, missing `man:lurk` sound, missing `"attack"` animation, `tickDeath` double-XP/missing smoke, and every-tick `refreshDimensions()`; migrates `Tear of the Man` death drop to a standard JSON entity loot table (`data/man/loot_tables/entities/managgresive.json`).
- **Cultist Air Trade, Tear Ritual, Advancements & Cassette Recorder**: Patches `data/man/structures/house.nbt` (`man:cassetteplayer` → `man:cassette_recorder_block`) and auto-migrates legacy `air`-selling Cultist villagers in existing saves; reorders Tear + Book death-cheating before jumpscare with `break` and single-item consumption (preventing NPE skips and stack-eating), adds null-safe advancements, allows ranged/multiplayer `man:kill` advancement unlocks, adds `BYPASSES_INVULNERABILITY` guard to `Fog Protection`, hardens Cassette Recorder packets/container/BE (`MapColor`, `mineable/pickaxe`, 2-slot cache, `Cassettestop` `&&` fix, no double audio), and fixes `NosleepProcedure` server-only without creative chat spam.

### Client Rendering, Audio Streaming & Localization
- **GeckoLib & GUI Optimizations**: Fixes `EntityAnimationFactory` short-circuiting and same-tick animation swallowing; switches all 4 opaque `GeoEntityRenderer`s to `entityCutoutNoCull`; caches `GeoModel` paths and guards missing `ENTITY_MODEL_DATA`; makes all 4 glowing layers skip invisible entities and reuse `bakedModel`; caches `RawAnimation` constants and GUI textures.
- **TOP-Priority Built-in Client Override Pack**: Properly streams all 4 oversized `.ogg` tracks (`safety_instructions` 120s / 825 KB, `forest_ambient` 52s, `long_whisper` 23s, `ritual` 19s) with explicit `"replace": true`; localizes hardcoded Cassette Recorder titles, NoSleep/command/link prompts, adds an optional Tear ritual tooltip, fixes the `"THe"` advancement typo, and ships full symmetric `en_us` and `zh_cn` translations (69 keys).

Source Code: https://github.com/hp3081925122/the-man-from-the-fog-bug-fixes

---

**The Man From The Fog Bug Fixes（雾中人漏洞修复）** 是面向 **The Man From The Fog（雾中人 `1.4`，Minecraft 1.20.1 Forge）** 的专项漏洞修复、防破坏加固、兼容性修复与性能优化补丁模组。

全部修复均基于对原模组全部 **70** 个 Java 类、**23** 份数据包文件与 **115** 份客户端资源的 100% 逐行深度审计及多平台社区问题核实，在完整保留原模组玩法、默认配置数值与恐怖氛围的前提下根治高危缺陷，并可通过 `themanfromthefogbugfix-common.toml` 与 `themanfromthefogbugfix-client.toml` 按模块独立开关。

## 核心修复与优化内容

### 崩服防护、存档安全与专用服务端修复
- **永久移速坏档根治（`EntchantmentTickProcedure`）**：移除原模组每 tick 双端无条件对**全服所有玩家**调用 `MOVEMENT_SPEED.setBaseValue(0.135 / 0.1)` 覆盖基础移速（抹杀全整合包其他模组移速加成并致卸模组坏档）的灾难代码，改为服务端穿戴 `Fog Speed` 靴子时挂载固定 UUID 瞬态 `AttributeModifier`（`+0.035`）。
- **`Optional.orElse(null)` 实体空指针崩服全清**：消除 8 个过程中全部 **43 处** 不安全 `.orElse(null)` 解引用，精准修复社区高频 `NullPointerException: Cannot invoke "Entity.m_9236_()" because "Optional.orElse(Object)" is null` 崩溃。
- **专服安全与核心框架加固**：剥离 4 个过程类 7 处 `checkGamemode` 与 `ManModVariables` 的 `Minecraft.getInstance()` 客户端直引；加固 `ManMod.workQueue`（`tick <= 0` 钳位、`O(N)` 移除、单任务异常隔离、停服清理）；为 3 处并行网络包注册补齐 `enqueueWork`；全面修复 `ManModVariables`（假玩家防护、`reviveCaps()`、空 NBT 强转、编解码对称）。
- **彻底解决与 *Sanity: Descent Into Madness* 声音和死亡界面文字消失冲突**：将全部 4 处裸 `/stopsound @p`（`ClientboundStopSoundPacket(null, null)` 清空全客户端所有模组循环音轨）替换为精准 `ClientboundStopSoundPacket` 定向停音；修复 `JumpscareingameOverlay` 在非跳杀帧无条件污染死亡界面 GL 混合状态并改用单玩家 S2C 包与客户端 tick 独立倒计时（消除高刷屏闪烁与全服广播）。

### 拆方块防护、防穿墙凝视与服务端 TPS 优化
- **拆方块 8 重灾难全修（`ManaggresiveOnEntityTickUpdateProcedure`）**：
  - 移除硬编码强切 `Level.OVERWORLD`，修复在下界/末地追人拆不动眼前方块却跨维强加载炸毁主世界同坐标方块的恶性 Bug；
  - 补齐 `destroySpeed >= 0.0F` 彻底禁止挖穿基岩/末地传送门框架/命令方块，使 `block_hardness = -1.0` 按注释语义真正禁用普通拆块；统一单次射线距离并排除空气、遵守 `GameRules.RULE_MOBGRIEFING`、使 Search 模式同时遵守 `break_blocks = false` 与容器保护（`container.json` 补齐潜影盒与 `#forge:chests`/`#forge:barrels`，并可选保护全部 `Container` 方块实体）；
  - 移除攀墙每 tick 灌爆 `workQueue` 与错目标 `execute ... tp` 指令风暴，修复 `CAVE_AIR`/草花卡死爬行姿态，收敛 `DATA_BreakTimer` 双端无限自减同步风暴与每 tick 45 次重复射线。
- **防隔墙 300 格触发与凝视射线百倍优化（`LookProcedure`）**：改为仅服务端单次 `VISUAL` 视线阻挡检测，被实心墙遮挡绝不触发，彻底消除每玩家双端每 tick 303 次重复射线。

### 刷怪、实体碰撞箱、邪教徒交易与玩法修复
- **全局刷怪计时器与 `mftfhang` 全面修复**：将 `TimerglobalProcedure` 收归服务端 `ServerTickEvent` 单次推进（消除多人 `N` 倍速、每 tick `syncData` 风暴、首次硬编码 `5000` 无视配置、`==` 阶段卡死与 2 次无用 `renderfog_*` 200³ 死扫描）；补齐 `doMobSpawning`、和平难度与 `Level.OVERWORLD` 检查，用原生安全地表采样替代错抓实体及空岛卡死的 `spreadplayers`。
- **倒吊雾中人（`mftfhang`）专项修复**：修正 `world.getHeight(..., getZ(), getX())` 坐标写反强查远端未加载区块问题，修复 `WorldGenRegion` 绕过白天检查，分类由 `AMBIENT` 改为 `MONSTER`，生物群系修饰器由 `forge:any` 收敛至 `#minecraft:is_overworld`（根治下界无限漂浮），并补齐 `enable_spawning`、和平与黑暗光照校验。
- **碰撞箱、追踪半径与战利品表**：4 实体追踪半径由 `200`/`64` 区块收敛至 `12`/`10`/`8` 区块；为 `ManaggresiveEntity` 实现动态碰撞箱（站立 `0.6 × 2.8` 贴合 3.22 格模型、爬行钻洞切回 `0.5 × 0.9`，可配置）；修复初始刷怪双雷三倍爆音与区块重载重置追逐倒计时；清理 4× 重复 `LookAtPlayerGoal`、缺失 `man:lurk` 音效、缺失 `"attack"` 动画、`tickDeath` 双倍经验与每 tick `refreshDimensions()`；将雾中人之泪掉落迁入标准 JSON 实体战利品表。
- **邪教徒空气交易、眼泪免死仪式、成就与磁带机**：字节级修补 `house.nbt` 将已删旧 ID `man:cassetteplayer` 修正为 `man:cassette_recorder_block` 并自动迁移旧存档已有空气交易的邪教徒；将眼泪+书免死移至跳杀之前并加 `break` 与堆叠扣 1（原生 `ItemEntity` 防刷屏），补齐 4 处进度判空，放宽 `man:kill` 支持远程与多人击杀，`Fog Protection` 放行 `/kill` 与虚空；全面加固磁带机方块/BE/容器/网络包（补地图色、`mineable/pickaxe`、缓存 2 槽与碰撞箱、修 `Cassettestop` `&&` 逻辑、消除双倍叠音）及禁睡服务端防刷屏。

### 客户端渲染、音频流式化与双语本地化
- **GeckoLib 与 GUI 渲染优化**：修复 `EntityAnimationFactory` 无短路与服务端同 tick 吞动画；4 个纯二值 Alpha 渲染器切回 `entityCutoutNoCull`；缓存 `GeoModel` 资源路径与 `RawAnimation` 常量并补齐 `ENTITY_MODEL_DATA` 判空；4 个发光层跳过隐身实体并复用 `bakedModel`。
- **顶层（`Pack.Position.TOP`）内置客户端覆盖资源包**：为全部 4 首超长音频（`safety_instructions` 120s / 825 KB、`forest_ambient` 52s、`long_whisper` 23s、`ritual` 19s）以 `"replace": true` 正确启用 `"stream": true` 流式加载；本地化硬编码标题、禁睡与指令/链接提示，为雾中人之泪补充可选仪式用法提示，修正 `"THe"` 拼写错误，并内置 69 键 100% 对等中英文双语翻译。

源码仓库：https://github.com/hp3081925122/the-man-from-the-fog-bug-fixes
