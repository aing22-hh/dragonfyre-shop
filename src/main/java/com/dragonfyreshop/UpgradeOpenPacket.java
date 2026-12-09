package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record UpgradeOpenPacket(int balance, List<UpgradeCandidate> candidates) {
    public UpgradeOpenPacket {
        candidates = List.copyOf(candidates);
    }

    public static void encode(UpgradeOpenPacket packet, FriendlyByteBuf buffer) {
        buffer.writeInt(packet.balance);
        buffer.writeVarInt(packet.candidates.size());
        for (UpgradeCandidate candidate : packet.candidates) {
            buffer.writeVarInt(candidate.slot());
            buffer.writeBoolean(candidate.curiosSlot() != null);
            if (candidate.curiosSlot() != null) {
                buffer.writeUtf(candidate.curiosSlot());
                buffer.writeVarInt(candidate.curiosIndex());
            }
            buffer.writeItem(candidate.stack());
            buffer.writeUtf(candidate.type());
            buffer.writeVarInt(candidate.rank());
            buffer.writeVarInt(candidate.maxRank());
            buffer.writeVarInt(candidate.coinCost());
            buffer.writeVarInt(candidate.materials().size());
            for (UpgradeMaterial material : candidate.materials()) {
                buffer.writeResourceLocation(material.itemId());
                buffer.writeItem(material.item());
                buffer.writeVarInt(material.count());
            }
            buffer.writeVarInt(candidate.stats().size());
            for (UpgradeStat stat : candidate.stats()) {
                var attributeId = ForgeRegistries.ATTRIBUTES.getKey(stat.attribute());
                if (attributeId == null) {
                    throw new IllegalArgumentException("Unregistered upgrade attribute: " + stat.attribute());
                }
                buffer.writeResourceLocation(attributeId);
                buffer.writeDouble(stat.value());
                buffer.writeUtf(stat.slot());
            }
        }
    }

    public static UpgradeOpenPacket decode(FriendlyByteBuf buffer) {
        int balance = buffer.readInt();
        int candidateCount = buffer.readVarInt();
        if (candidateCount < 0 || candidateCount > 512) {
            throw new IllegalArgumentException("Invalid upgrade candidate count: " + candidateCount);
        }
        List<UpgradeCandidate> candidates = new ArrayList<>(candidateCount);
        for (int index = 0; index < candidateCount; index++) {
            int slot = buffer.readVarInt();
            String curiosSlot = null;
            int curiosIndex = -1;
            if (buffer.readBoolean()) {
                curiosSlot = buffer.readUtf(64);
                curiosIndex = buffer.readVarInt();
            }
            var stack = buffer.readItem();
            String type = buffer.readUtf(16);
            int rank = buffer.readVarInt();
            int maxRank = buffer.readVarInt();
            int coinCost = buffer.readVarInt();
            int materialCount = buffer.readVarInt();
                    if ((curiosSlot == null && (slot < 0 || slot > 40))
                        || (curiosSlot != null && (curiosSlot.isBlank() || curiosIndex < -1
                        || curiosIndex > 255 || (curiosIndex == -1 && (slot < 0 || slot > 40))
                        || (curiosIndex >= 0 && slot != -1)))
                    || rank < 0 || maxRank < 1 || coinCost < 0
                    || materialCount < 0 || materialCount > 4) {
                throw new IllegalArgumentException("Invalid upgrade candidate data.");
            }
            List<UpgradeMaterial> materials = new ArrayList<>(materialCount);
            for (int materialIndex = 0; materialIndex < materialCount; materialIndex++) {
                materials.add(new UpgradeMaterial(buffer.readResourceLocation(), buffer.readItem(),
                        buffer.readVarInt()));
            }
            int statCount = buffer.readVarInt();
            if (statCount < 0 || statCount > 64) {
                throw new IllegalArgumentException("Invalid upgrade stat count: " + statCount);
            }
            List<UpgradeStat> stats = new ArrayList<>(statCount);
            for (int statIndex = 0; statIndex < statCount; statIndex++) {
                var attributeId = buffer.readResourceLocation();
                Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(attributeId);
                double value = buffer.readDouble();
                String statSlot = buffer.readUtf(64);
                if (attribute == null || !Double.isFinite(value) || value <= 0) {
                    throw new IllegalArgumentException("Invalid upgrade stat data.");
                }
                stats.add(new UpgradeStat(attribute, value, statSlot));
            }
            candidates.add(new UpgradeCandidate(slot, curiosSlot, curiosIndex, stack, type,
                    rank, maxRank, coinCost, materials, stats));
        }
        return new UpgradeOpenPacket(balance, candidates);
    }

    public static void handle(UpgradeOpenPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.dragonfyreshop.client.UpgradeClient.open(packet)));
        context.setPacketHandled(true);
    }
}