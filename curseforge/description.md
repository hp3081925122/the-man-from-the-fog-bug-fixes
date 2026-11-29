**The Man From The Fog Bug Fixes** is a non-invasive bug-fix, anti-griefing, and performance addon for **The Man From The Fog**, fixing crashes, save corruption, Bedrock breaking, spawning bugs, and mod conflicts while preserving the original horror experience.

## What It Fixes
- **Crashes, Saves & Compatibility**: Fixes permanent player speed corruption from `Fog Speed`, eliminates 43 null-entity crashes, fixes dedicated server crashes, and resolves the *Sanity: Descent Into Madness* sound and death-screen text loss.
- **Anti-Griefing & Gaze**: Stops breaking Bedrock/unbreakable blocks (honoring `block_hardness = -1.0`), fixes cross-dimension Overworld destruction, enforces `mobGriefing`, protects containers, and blocks 300-block through-wall triggers.
- **Spawning & Entities**: Fixes multiplayer timer speedups, packet storms, and `doMobSpawning`/Peaceful bypasses; fixes Hanging Man Nether floating and far-chunk lag; adds a configurable dynamic hitbox and clamps tracking ranges.
- **Trades, Rituals & Recorder**: Fixes the Cultist selling Air instead of the Cassette Recorder (with legacy save migration), fixes Tear revival crashes/stack loss and ranged kill advancements, adds `/kill`/void safety, and hardens the Cassette Recorder.
- **Rendering, Audio & Localization**: Optimizes GeckoLib rendering and glowing layers, decouples jumpscares from FPS, streams 4 oversized audio tracks to prevent stutter, and adds full `en_us` / `zh_cn` translations plus an optional Tear tooltip.

Configurable in `themanfromthefogbugfix-common.toml` and `themanfromthefogbugfix-client.toml`.  
Source Code: https://github.com/hp3081925122/the-man-from-the-fog-bug-fixes

---

**The Man From The Fog Bug Fixes（雾中人漏洞修复）** 是面向 **雾中人（The Man From The Fog）** 的非侵入式漏洞修复与性能优化补丁模组，在保留原版玩法、默认配置与恐怖氛围的前提下修复高危缺陷。

## 修复内容
- **崩服、坏档与兼容**：根治雾速靴子永久覆写玩家基础移速的坏档，消除 43 处空指针与专服崩溃，并解决与 *Sanity: Descent Into Madness* 同装时音效和死亡界面文字消失的冲突。
- **拆方块防毁档与防穿墙**：禁止挖穿基岩与不可破坏方块（使 `block_hardness = -1.0` 生效），修复跨维炸主世界、遵守 `mobGriefing`、保护箱子容器，并杜绝隔墙 300 格触发仇恨。
- **刷怪与实体优化**：修复多人计时器倍速、发包风暴与绕过和平/刷怪规则，修复倒吊雾中人下界无限漂浮与远区块卡顿，提供可配置动态碰撞箱并收敛超大追踪半径。
- **交易、仪式与磁带机**：修复邪教徒出售空气而非磁带机（旧存档自动迁移），修复雾中人之泪复活崩溃/吞整组与远程击杀成就，为雾护放行 `/kill`/虚空并加固磁带机。
- **渲染、音频与汉化**：优化 GeckoLib 渲染与发光层，将跳杀时长与帧率解耦，为 4 首超长音轨启用流式加载消除卡顿，内置完整中英文翻译并可选显示眼泪仪式提示。

可在 `themanfromthefogbugfix-common.toml` 与 `themanfromthefogbugfix-client.toml` 中独立开关。  
源码仓库：https://github.com/hp3081925122/the-man-from-the-fog-bug-fixes
