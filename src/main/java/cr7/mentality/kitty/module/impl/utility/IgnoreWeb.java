package cr7.mentality.kitty.module.impl.utility;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.list.ContinueAttackEvent;
import cr7.mentality.enjoy.event.list.StartAttackEvent;
import cr7.mentality.enjoy.event.list.UseItemEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class IgnoreWeb extends Module {
    public static IgnoreWeb INSTANCE;
    public final Map<BlockPos, BlockState> states = new HashMap<>();
    public ClientLevel savedWorld;
    public IgnoreWeb() {
        super("IgnoreWeb", "не паутну клик да игнор", Category.UTILITY);sub("World");
        INSTANCE = this;
    }

    public void restoreBlocks() {
        if (this.savedWorld != null && this.savedWorld == mc.level) {
            for (Entry<BlockPos, BlockState> state : this.states.entrySet()) {
                this.savedWorld.setBlock(state.getKey(), state.getValue(), 0);
            }
        }

        this.states.clear();
        this.savedWorld = null;
    }

    @Override
    public void onDisable() {
        this.restoreBlocks();
        super.onDisable();
    }

    @Override
    public void onEvent(Event event) {
        if (this.savedWorld != null && this.savedWorld != mc.level) {
            this.restoreBlocks();
        }

        if (mc.player != null && mc.level != null) {
            if (event instanceof UseItemEvent e) {
                if (e.getPhase() == UseItemEvent.Phase.PRE) {
                    this.savedWorld = mc.level;

                    for (int i = 0; i < 10; i++) {
                        if (mc.hitResult instanceof BlockHitResult hitResult) {
                            BlockState state = mc.level.getBlockState(hitResult.getBlockPos());
                            if (state.getBlock() == Blocks.COBWEB) {
                                this.states.put(hitResult.getBlockPos(), mc.level.getBlockState(hitResult.getBlockPos()));
                                mc.level.setBlock(hitResult.getBlockPos(), Blocks.AIR.defaultBlockState(), 0);
                                mc.pick(1.0F);
                            }
                        }
                    }
                } else {
                    this.restoreBlocks();
                }
            }

            if (event instanceof StartAttackEvent e) {
                if (e.getPhase().equals(StartAttackEvent.Phase.PRE)) {
                    this.savedWorld = mc.level;

                    for (int i = 0; i < 10; i++) {
                        if (mc.hitResult instanceof BlockHitResult hitResult) {
                            BlockState state = mc.level.getBlockState(hitResult.getBlockPos());
                            if (state.getBlock() == Blocks.COBWEB) {
                                this.states.put(hitResult.getBlockPos(), mc.level.getBlockState(hitResult.getBlockPos()));
                                mc.level.setBlock(hitResult.getBlockPos(), Blocks.AIR.defaultBlockState(), 0);
                                mc.pick(1.0F);
                            }
                        }
                    }
                } else {
                    this.restoreBlocks();
                }
            }

            if (event instanceof ContinueAttackEvent e) {
                if (e.getPhase().equals(ContinueAttackEvent.Phase.PRE)) {
                    this.savedWorld = mc.level;

                    for (int i = 0; i < 10; i++) {
                        if (mc.hitResult instanceof BlockHitResult hitResult) {
                            BlockState state = mc.level.getBlockState(hitResult.getBlockPos());
                            if (state.getBlock() == Blocks.COBWEB) {
                                this.states.put(hitResult.getBlockPos(), mc.level.getBlockState(hitResult.getBlockPos()));
                                mc.level.setBlock(hitResult.getBlockPos(), Blocks.AIR.defaultBlockState(), 0);
                                mc.pick(1.0F);
                            }
                        }
                    }
                } else {
                    this.restoreBlocks();
                }
            }
        }
    }
}
