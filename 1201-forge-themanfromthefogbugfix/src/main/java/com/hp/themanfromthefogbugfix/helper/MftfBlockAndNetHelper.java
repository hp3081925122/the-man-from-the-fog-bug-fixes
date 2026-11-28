package com.hp.themanfromthefogbugfix.helper;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.mojang.brigadier.Command;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.mcreator.man.ManMod;
import net.mcreator.man.init.ManModItems;
import net.mcreator.man.network.CassetteRecorderGuiButtonMessage;
import net.mcreator.man.network.CassetteRecorderGuiSlotMessage;
import net.mcreator.man.network.ManModVariables;
import net.mcreator.man.procedures.JumpscareoverlaycommandProcedure;
import net.mcreator.man.procedures.ResettimerpProcedure;
import net.mcreator.man.procedures.SpawnmancommandProcedure;
import net.mcreator.man.procedures.TimercommandProcedure;
import net.mcreator.man.world.inventory.CassetteRecorderGuiMenu;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkHooks;

/**
 * 位于 mixin 包外的方块、网络注册、容器与命令静态助手，避免在 mixin 包装类中声明静态成员。
 */
public final class MftfBlockAndNetHelper {
    // 串行化原模组网络消息注册，防止并发修改 messageID
    private static final Object NETWORK_REGISTER_LOCK = new Object();

    // 仅暴露磁带机 GUI 实际可见的 0、1 两个槽位，消除每 tick 分配与 2..8 黑洞槽位
    public static final int[] CASSETTE_SLOTS = new int[]{0, 1};

    // 预缓存磁带机 4 个水平朝向的碰撞箱与轮廓形状，消除 getShape 每帧重复构造
    private static final VoxelShape CASSETTE_SHAPE_NORTH = Shapes.or(
            Block.box(2.0D, 0.0D, 2.0D, 14.0D, 3.0D, 21.0D),
            Block.box(2.0D, 0.0D, -1.5D, 14.0D, 1.0D, 2.0D),
            Block.box(2.0D, 1.0D, -1.5D, 4.0D, 3.0D, 2.0D),
            Block.box(12.0D, 1.0D, -1.5D, 14.0D, 3.0D, 2.0D),
            Block.box(10.0D, 1.0D, -1.0D, 12.0D, 2.5D, 2.0D),
            Block.box(8.0D, 1.0D, -1.0D, 10.0D, 2.5D, 2.0D),
            Block.box(6.0D, 1.0D, -1.0D, 8.0D, 2.5D, 2.0D),
            Block.box(4.0D, 1.0D, -1.0D, 6.0D, 2.5D, 2.0D)
    );

    private static final VoxelShape CASSETTE_SHAPE_EAST = Shapes.or(
            Block.box(-5.0D, 0.0D, 2.0D, 14.0D, 3.0D, 14.0D),
            Block.box(14.0D, 0.0D, 2.0D, 17.5D, 1.0D, 14.0D),
            Block.box(14.0D, 1.0D, 2.0D, 17.5D, 3.0D, 4.0D),
            Block.box(14.0D, 1.0D, 12.0D, 17.5D, 3.0D, 14.0D),
            Block.box(14.0D, 1.0D, 10.0D, 17.0D, 2.5D, 12.0D),
            Block.box(14.0D, 1.0D, 8.0D, 17.0D, 2.5D, 10.0D),
            Block.box(14.0D, 1.0D, 6.0D, 17.0D, 2.5D, 8.0D),
            Block.box(14.0D, 1.0D, 4.0D, 17.0D, 2.5D, 6.0D)
    );

    private static final VoxelShape CASSETTE_SHAPE_WEST = Shapes.or(
            Block.box(2.0D, 0.0D, 2.0D, 21.0D, 3.0D, 14.0D),
            Block.box(-1.5D, 0.0D, 2.0D, 2.0D, 1.0D, 14.0D),
            Block.box(-1.5D, 1.0D, 12.0D, 2.0D, 3.0D, 14.0D),
            Block.box(-1.5D, 1.0D, 2.0D, 2.0D, 3.0D, 4.0D),
            Block.box(-1.0D, 1.0D, 4.0D, 2.0D, 2.5D, 6.0D),
            Block.box(-1.0D, 1.0D, 6.0D, 2.0D, 2.5D, 8.0D),
            Block.box(-1.0D, 1.0D, 8.0D, 2.0D, 2.5D, 10.0D),
            Block.box(-1.0D, 1.0D, 10.0D, 2.0D, 2.5D, 12.0D)
    );

    private static final VoxelShape CASSETTE_SHAPE_SOUTH = Shapes.or(
            Block.box(2.0D, 0.0D, -5.0D, 14.0D, 3.0D, 14.0D),
            Block.box(2.0D, 0.0D, 14.0D, 14.0D, 1.0D, 17.5D),
            Block.box(12.0D, 1.0D, 14.0D, 14.0D, 3.0D, 17.5D),
            Block.box(2.0D, 1.0D, 14.0D, 4.0D, 3.0D, 17.5D),
            Block.box(4.0D, 1.0D, 14.0D, 6.0D, 2.5D, 17.0D),
            Block.box(6.0D, 1.0D, 14.0D, 8.0D, 2.5D, 17.0D),
            Block.box(8.0D, 1.0D, 14.0D, 10.0D, 2.5D, 17.0D),
            Block.box(10.0D, 1.0D, 14.0D, 12.0D, 2.5D, 17.0D)
    );

    private MftfBlockAndNetHelper() {
    }

    /**
     * 在主线程串行注册 ManModVariables 的两条网络同步消息。
     */
    public static void registerManModVariablesMessages(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            synchronized (NETWORK_REGISTER_LOCK) {
                ManMod.addNetworkMessage(
                        ManModVariables.SavedDataSyncMessage.class,
                        ManModVariables.SavedDataSyncMessage::buffer,
                        ManModVariables.SavedDataSyncMessage::new,
                        ManModVariables.SavedDataSyncMessage::handler
                );
                ManMod.addNetworkMessage(
                        ManModVariables.PlayerVariablesSyncMessage.class,
                        ManModVariables.PlayerVariablesSyncMessage::buffer,
                        ManModVariables.PlayerVariablesSyncMessage::new,
                        ManModVariables.PlayerVariablesSyncMessage::handler
                );
            }
        });
    }

    /**
     * 在主线程串行注册磁带机按钮网络消息。
     */
    public static void registerCassetteButtonMessage(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            synchronized (NETWORK_REGISTER_LOCK) {
                ManMod.addNetworkMessage(
                        CassetteRecorderGuiButtonMessage.class,
                        CassetteRecorderGuiButtonMessage::buffer,
                        CassetteRecorderGuiButtonMessage::new,
                        CassetteRecorderGuiButtonMessage::handler
                );
            }
        });
    }

    /**
     * 在主线程串行注册磁带机槽位网络消息。
     */
    public static void registerCassetteSlotMessage(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            synchronized (NETWORK_REGISTER_LOCK) {
                ManMod.addNetworkMessage(
                        CassetteRecorderGuiSlotMessage.class,
                        CassetteRecorderGuiSlotMessage::buffer,
                        CassetteRecorderGuiSlotMessage::new,
                        CassetteRecorderGuiSlotMessage::handler
                );
            }
        });
    }

    /**
     * 返回缓存的磁带机方块形状。
     */
    public static VoxelShape getCassetteRecorderShape(Direction facing) {
        if (facing == null) {
            return CASSETTE_SHAPE_SOUTH;
        }
        return switch (facing) {
            case NORTH -> CASSETTE_SHAPE_NORTH;
            case EAST -> CASSETTE_SHAPE_EAST;
            case WEST -> CASSETTE_SHAPE_WEST;
            default -> CASSETTE_SHAPE_SOUTH;
        };
    }

    /**
     * 校验磁带机槽位索引与放入物品：仅允许 0、1 槽位放入磁带物品。
     */
    public static boolean isValidCassetteSlotItem(int index, ItemStack stack) {
        return index >= 0
                && index < 2
                && stack != null
                && !stack.isEmpty()
                && stack.is(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get());
    }

    /**
     * 使用可本地化标题在服务端打开磁带机菜单。
     */
    public static void openCassetteScreen(ServerPlayer player, BlockPos pos) {
        Component title = MftfBugFixConfig.isLocalizeEnabled()
                ? Component.translatable("block.man.cassette_recorder_block")
                : Component.literal("Cassette Recorder");
        NetworkHooks.openScreen(player, new SimpleMenuProvider(
                (id, inventory, p) -> new CassetteRecorderGuiMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos)),
                title
        ), pos);
    }

    /**
     * 修复 MCreator 模板 moveItemStackTo 堆叠分支错把槽位已有物品传给 slot.mayPlace 的缺陷。
     */
    public static boolean moveItemStackToFixed(List<Slot> slots, ItemStack movingStack, int startIndex, int endIndex, boolean reverseDirection) {
        boolean moved = false;
        int i = reverseDirection ? endIndex - 1 : startIndex;
        if (movingStack.isStackable()) {
            while (!movingStack.isEmpty() && (reverseDirection ? i >= startIndex : i < endIndex)) {
                Slot slot = slots.get(i);
                ItemStack existing = slot.getItem();
                if (slot.mayPlace(movingStack) && !existing.isEmpty() && ItemStack.isSameItemSameTags(movingStack, existing)) {
                    int total = existing.getCount() + movingStack.getCount();
                    int maxSize = Math.min(slot.getMaxStackSize(), movingStack.getMaxStackSize());
                    if (total <= maxSize) {
                        movingStack.setCount(0);
                        existing.setCount(total);
                        slot.set(existing);
                        moved = true;
                    } else if (existing.getCount() < maxSize) {
                        movingStack.shrink(maxSize - existing.getCount());
                        existing.setCount(maxSize);
                        slot.set(existing);
                        moved = true;
                    }
                }
                if (reverseDirection) {
                    i--;
                } else {
                    i++;
                }
            }
        }
        if (!movingStack.isEmpty()) {
            i = reverseDirection ? endIndex - 1 : startIndex;
            while (reverseDirection ? i >= startIndex : i < endIndex) {
                Slot slot = slots.get(i);
                ItemStack existing = slot.getItem();
                if (existing.isEmpty() && slot.mayPlace(movingStack)) {
                    if (movingStack.getCount() > slot.getMaxStackSize()) {
                        slot.setByPlayer(movingStack.split(slot.getMaxStackSize()));
                    } else {
                        slot.setByPlayer(movingStack.split(movingStack.getCount()));
                    }
                    slot.setChanged();
                    moved = true;
                    break;
                }
                if (reverseDirection) {
                    i--;
                } else {
                    i++;
                }
            }
        }
        return moved;
    }

    /**
     * 注册原版 /man 四条子命令，成功执行时统一返回 Brigadier 成功状态码 1。
     */
    public static void registerManCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("man")
                        .requires(s -> s.hasPermission(4))
                        .then(Commands.literal("spawn").executes(arguments -> {
                            CommandSourceStack source = arguments.getSource();
                            Level world = source.getUnsidedLevel();
                            double x = source.getPosition().x();
                            double y = source.getPosition().y();
                            double z = source.getPosition().z();
                            Entity entity = resolveCommandEntity(source, world);
                            SpawnmancommandProcedure.execute(world, x, y, z, entity);
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("debug")
                                .then(Commands.literal("timer").executes(arguments -> {
                                    CommandSourceStack source = arguments.getSource();
                                    Level world = source.getUnsidedLevel();
                                    Entity entity = resolveCommandEntity(source, world);
                                    TimercommandProcedure.execute(world, entity);
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("jumpscare_screen").executes(arguments -> {
                                    Level world = arguments.getSource().getUnsidedLevel();
                                    JumpscareoverlaycommandProcedure.execute(world);
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("reset_timer").executes(arguments -> {
                                    Level world = arguments.getSource().getUnsidedLevel();
                                    ResettimerpProcedure.execute(world);
                                    return Command.SINGLE_SUCCESS;
                                })))
        );
    }

    private static Entity resolveCommandEntity(CommandSourceStack source, Level world) {
        Entity entity = source.getEntity();
        if (entity == null && world instanceof ServerLevel serverLevel) {
            entity = FakePlayerFactory.getMinecraft(serverLevel);
        }
        return entity;
    }

    /**
     * 严格隔离的纯客户端同步应用类，仅通过 DistExecutor 在物理客户端加载执行。
     */
    public static final class ClientOnly {
        private ClientOnly() {
        }

        public static void applyPlayerVariables(ManModVariables.PlayerVariables source) {
            if (source == null) {
                return;
            }
            net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
            if (player == null) {
                return;
            }
            player.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(variables -> {
                variables.sanity_timer = source.sanity_timer;
                variables.sanity = source.sanity;
                variables.bed_clicked = source.bed_clicked;
                variables.blackout_overlay = source.blackout_overlay;
                variables.book = source.book;
                variables.tear = source.tear;
                variables.FOVDefault = source.FOVDefault;
            });
        }
    }
}
