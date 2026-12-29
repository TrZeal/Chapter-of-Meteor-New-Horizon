package dev.simcreative.domain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.simcreative.ModRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.function.Consumer;

/**
 * Custom LootPoolEntryContainer invoked by Lootr when each player opens the central reward chest.
 * Reads the active DomainInstance from LootContext.getLevel() and dynamically generates
 * rank 1-5 L2Artifacts sets, upgrade crystals, and boss rewards directly from config/ JSON.
 */
public final class DomainRewardLootEntry extends LootPoolEntryContainer {
    public static final MapCodec<DomainRewardLootEntry> CODEC = RecordCodecBuilder.mapCodec(
            inst -> commonFields(inst).apply(inst, DomainRewardLootEntry::new));

    private final LootPoolEntry entry = new LootPoolEntry() {
        @Override
        public int getWeight(float luck) {
            return 1;
        }

        @Override
        public void createItemStack(Consumer<ItemStack> consumer, LootContext context) {
            DomainLootGenerator.generate(context, consumer);
        }
    };

    public DomainRewardLootEntry(List<LootItemCondition> conditions) {
        super(conditions);
    }

    @Override
    public LootPoolEntryType getType() {
        return ModRegistry.DOMAIN_REWARD_LOOT_ENTRY.get();
    }

    @Override
    public boolean expand(LootContext context, Consumer<LootPoolEntry> entryConsumer) {
        if (!canRun(context)) return false;
        entryConsumer.accept(entry);
        return true;
    }
}
