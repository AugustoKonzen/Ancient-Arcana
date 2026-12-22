package com.ancientarcana.network;

import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModParticles;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

public record LearnSpellPacket(BlockPos pos, ResourceLocation spell) implements Network.Packet {
    public LearnSpellPacket(FriendlyByteBuf buf) { this(buf.readBlockPos(), buf.readResourceLocation()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeResourceLocation(spell);
    }

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        Spell wanted = Spells.get(spell);
        if (player == null || wanted == null || !player.isAlive() || player.isSpectator()) return;
        Vec3 center = Vec3.atCenterOf(pos);
        if (player.distanceToSqr(center) > 64 || !player.level().isLoaded(pos)) return;
        if (!(player.level().getBlockEntity(pos) instanceof ScriptoriumBlockEntity table) || !table.hasGrimoire()) return;
        if (SpellEngine.learn(player, wanted)) {
            center = ScriptoriumBlock.center(table.getBlockState(), pos);
            SpellFx.sound(player.serverLevel(), center, SoundEvents.ENCHANTMENT_TABLE_USE, 1, 0.8f);
            player.serverLevel().sendParticles(ModParticles.GLYPH.get(), center.x, center.y + 0.8, center.z, 40, 0.5, 0.4, 0.5, 0.05);
        }
    }
}
