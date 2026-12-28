package com.undeadrealm.ballistics;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers Undead Realm custom blocks:
 *   undead_realm_ballistics:supply_radio ("Supply Radio")
 */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UndeadRealmBallistics.MOD_ID);

    public static final DeferredBlock<SupplyRadioBlock> SUPPLY_RADIO = BLOCKS.registerBlock(
            "supply_radio",
            SupplyRadioBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(3.0f, 3600000.0f)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 7)
                    .requiresCorrectToolForDrops()
    );

    public static final DeferredBlock<net.minecraft.world.level.block.Block> TOWER = BLOCKS.registerBlock(
            "comm_tower", net.minecraft.world.level.block.Block::new,
            BlockBehaviour.Properties.of().strength(3f).sound(SoundType.METAL).lightLevel(state -> 9).noLootTable());

    private ModBlocks() {
    }
}
