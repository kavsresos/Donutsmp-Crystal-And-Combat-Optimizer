package com.donutoptimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;

public class DonutOptimizerClient implements ClientModInitializer {
    private static boolean enabled = true;

    public static boolean isEnabled() {
        return enabled;
    }

    @Override
    public void onInitializeClient() {
        // Crystal optimizer: hide a crystal the moment you hit it,
        // instead of waiting for the server to remove it.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (enabled && level.isClientSide() && !player.isSpectator()
                    && entity instanceof EndCrystal
                    && !player.hasEffect(MobEffects.WEAKNESS)) {
                entity.discard();
            }
            return InteractionResult.PASS; // the real attack is still sent
        });

        // Anchor optimizer: clear a charged anchor the moment you set it off.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!enabled || !level.isClientSide() || player.isSpectator()
                    || hand != InteractionHand.MAIN_HAND
                    || player.isSecondaryUseActive()
                    || level.dimension() == Level.NETHER) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.RESPAWN_ANCHOR)) {
                return InteractionResult.PASS;
            }
            int charge = state.getValue(RespawnAnchorBlock.CHARGE);
            boolean charging = charge < 4
                    && (player.getMainHandItem().is(Items.GLOWSTONE)
                    || player.getOffhandItem().is(Items.GLOWSTONE));
            if (charge > 0 && !charging) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
            }
            return InteractionResult.PASS; // the real click is still sent
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(ClientCommands.literal("donutsmpoptimizer")
                        .executes(c -> report(c.getSource()))
                        .then(ClientCommands.literal("on").executes(c -> {
                            enabled = true;
                            return report(c.getSource());
                        }))
                        .then(ClientCommands.literal("off").executes(c -> {
                            enabled = false;
                            return report(c.getSource());
                        }))));
    }

    private static int report(FabricClientCommandSource source) {
        source.sendFeedback(Component.literal("DonutSMP Optimizer: " + (enabled ? "ON" : "OFF")));
        return 1;
    }
}
