package io.github.roman16.wayfarer.town;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public final class ColdLanternBlock extends LanternBlock {
    public ColdLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Flames.SOUL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Flames.SOUL);
    }
}
