package dev.mountloader;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

@Mod("mountloader")
public final class MountLoader {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("mountloader");
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("mountloader");
    static final DeferredBlock<Loader> LOADER = BLOCKS.register("autoloader", Loader::new);
    static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(LOADER);

    static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"mountloader");
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Magazine>> MAG = ENTITIES.register("autoloader",
        () -> BlockEntityType.Builder.of(Magazine::new,LOADER.get()).build(null));
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU,"mountloader");
    static final DeferredHolder<MenuType<?>,MenuType<LoaderMenu>> MENU = MENUS.register("autoloader",
        () -> new MenuType<>(LoaderMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final ModConfigSpec.IntValue COOLDOWN_SECONDS;
    static final ModConfigSpec CONFIG;
    static {
        var builder=new ModConfigSpec.Builder();
        COOLDOWN_SECONDS=builder.comment("Seconds between successful loads, at 20 ticks per second.")
            .translation("mountloader.configuration.cooldownSeconds")
            .defineInRange("cooldownSeconds",5,1,600);
        CONFIG=builder.build();
    }
    public MountLoader(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER,CONFIG,"mountloader-server.toml");
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(MountLoader::capabilities);
        bus.addListener(MountLoader::creative);
    }
    static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,MAG.get(),(mag,side) -> new InvWrapper(mag));
    }
    static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) e.accept(ITEM.get());
    }

    public static final class Loader extends Block implements EntityBlock {
        static final DirectionProperty FACE = BlockStateProperties.FACING;

        Loader() {
            super(Properties.of().noOcclusion().pushReaction(PushReaction.BLOCK).strength(3, 6).sound(SoundType.METAL));
            registerDefaultState(defaultBlockState().setValue(FACE, Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACE);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACE, c.getClickedFace().getOpposite());
        }
        @Override protected BlockState rotate(BlockState s, Rotation r) {
            return s.setValue(FACE, r.rotate(s.getValue(FACE)));
        }
        @Override protected BlockState mirror(BlockState s, Mirror m) {
            return s.setValue(FACE, m.mirror(s.getValue(FACE)));
        }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Magazine(pos,state);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type) {
            if (l.isClientSide || type != MAG.get()) return null;
            return (world,pos,state,be) -> {
                if (!(be instanceof Magazine mag)) return;
                boolean poll=(world.getGameTime()+pos.asLong())%20==0;
                boolean power=mag.mode==Magazine.Mode.REDSTONE && world.hasNeighborSignal(pos);
                boolean rising=power && !mag.powered;
                mag.powered=power;
                if (poll || rising || (mag.readyAt==world.getGameTime() && mag.mode!=Magazine.Mode.OFF))
                    mag.update((ServerLevel)world,state);
            };
        }
        @Override protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!s.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Magazine mag)
                Containers.dropContents(level,pos,mag);
            super.onRemove(s,level,pos,next,moving);
        }
        @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof Magazine mag)
                player.openMenu(mag);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}
