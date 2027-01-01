package io.github.roman16.wayfarer.trip;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.Balance;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class RuneStoneBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<Rune> RUNE = EnumProperty.create("rune", Rune.class);
    private static final MapCodec<RuneStoneBlock> CODEC = simpleCodec(RuneStoneBlock::new);

    public enum Rune implements StringRepresentable {
        BURNED_TOWN,
        CASTLE,
        COAST,
        DESERT,
        FOREST,
        JUNGLE,
        MOUNTAINS,
        SNOW;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public RuneStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(RUNE, Rune.FOREST));
    }

    @Override
    protected MapCodec<RuneStoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, RUNE);
    }

    public static int colour(BlockState state) {
        Balance.Beam balance = Balance.get().beam();
        return switch (state.getValue(RUNE)) {
            case BURNED_TOWN -> balance.burnedTownColour();
            case CASTLE -> balance.castleColour();
            case COAST -> balance.coastColour();
            case DESERT -> balance.desertColour();
            case FOREST -> balance.forestColour();
            case JUNGLE -> balance.jungleColour();
            case MOUNTAINS -> balance.mountainsColour();
            case SNOW -> balance.snowColour();
        };
    }
}
