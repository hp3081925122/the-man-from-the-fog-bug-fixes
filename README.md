# The Man From The Fog Bug Fixes

A comprehensive bug-fix, stability, anti-griefing, compatibility, and performance patch mod for **The Man From The Fog (`1.4`, Minecraft 1.20.1 Forge)**.

Based on a 100% line-by-line audit of all **70** top-level Java classes, **23** datapack files, and **115** client assets in The Man From The Fog, this patch ships **60 Mixins** (46 common + 14 client), **5 datapack fixes** (including a byte-exact patch for `house.nbt`), **10 automated GameTests**, and a **top-priority built-in client resource override pack** (4 streamed long audio tracks with `"replace": true` + 69 symmetric `en_us` / `zh_cn` keys), with modular switches in `themanfromthefogbugfix-common.toml` and `themanfromthefogbugfix-client.toml`.

## Highlights
- **Crash Guards & Save Safety**: Replaces `EntchantmentTickProcedure`'s every-tick `MOVEMENT_SPEED.setBaseValue` overwrite with a transient `AttributeModifier`; fixes all 43 `Optional.orElse(null)` NPE sites (`Entity.m_9236_()` crash); removes 7 dedicated-server-crashing `Minecraft.getInstance()` calls; hardens `workQueue`, parallel network registrations, and `ManModVariables`.
- **Sanity Mod Compatibility**: Replaces all 4 unfiltered `/stopsound @p` commands with targeted `ClientboundStopSoundPacket` calls; isolates `JumpscareingameOverlay` GL state inside active jumpscare frames and uses a per-player S2C packet + client tick countdown.
- **Block-Breaking & Through-Wall Fixes**: Fixes cross-dimension `Level.OVERWORLD` breaking, Bedrock/Command Block breaking (`destroySpeed >= 0.0F`, `-1.0` properly disables), `mobGriefing` bypass, Search mode ignoring `break_blocks` & containers, and 300-block through-wall gaze triggers (`LookProcedure`).
- **Spawning, Hitboxes, Cultist Trade & Rendering**: Moves global spawn timer to a single server-side tick (fixing `N`-player `N`× speedups and `syncData` storms); fixes `mftfhang` swapped `(getZ, getX)` height lookups, `WorldGenRegion` day bypass, `AMBIENT` category, and Nether infinite levitation; adds dynamic `0.6×2.8 / 0.5×0.9` hitbox for `Managgresive`, clamps `200/64`-chunk tracking ranges, fixes `house.nbt` `man:cassetteplayer` air trade + legacy save migration, fixes Tear+Book revival NPE & ranged `man:kill` advancement, optimizes all 4 GeckoLib renderers/models/glow layers + `EntityAnimationFactory`, hardens Cassette Recorder block/BE/menu/packets, streams 4 oversized `.ogg` tracks, and bundles complete `en_us` + `zh_cn` localization.

See [扫描与修复记录.md](扫描与修复记录.md) for the complete technical audit, 4-platform community verification matrix, dual-side verification report, and `MCR-01` ~ `MCR-60` checklist.

---

# The Man From The Fog Bug Fixes（雾中人漏洞修复）

面向 **The Man From The Fog（雾中人 `1.4`，Minecraft 1.20.1 Forge）** 的专项漏洞修复、防破坏加固、兼容性修复与性能优化补丁模组。

基于对原模组全部 **70** 个顶层 Java 类、**23** 份数据包与 **115** 份客户端资源的 100% 逐行深度审计，共包含 **60 个 Mixin**（通用 46 + 客户端 14）、**5 份数据包修复**（含字节级精准修补 `house.nbt`）、**10 项服务端自动化 GameTest** 与 **顶层内置客户端覆盖资源包**（4 首超长音轨 `"replace": true` 流式化 + 69 键 100% 对等双语），提供 `themanfromthefogbugfix-common.toml` 与 `themanfromthefogbugfix-client.toml` 模块化开关。

完整扫描基线、四平台社区反馈核实矩阵、双端测试报告与 `MCR-01` ~ `MCR-60` 终审表见 [扫描与修复记录.md](扫描与修复记录.md)。
