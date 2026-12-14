package com.ronecfrost.doors;

import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(DoorsMod.ID)
public final class DoorsMod {
    public static final String ID = "doorsdimension";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredBlock<Block> VOIDSTONE = BLOCKS.register("voidstone", () -> new VoidstoneBlock(BlockBehaviour.Properties.of().strength(0.5f).sound(SoundType.STONE).randomTicks()));
    public static final DeferredBlock<DustBlock> DUST = BLOCKS.register("enriched_gold_dust", () -> new DustBlock(BlockBehaviour.Properties.of().strength(0).noCollission().noOcclusion().sound(SoundType.STONE)));
    public static final DeferredItem<BlockItem> DUST_ITEM = ITEMS.registerSimpleBlockItem("enriched_gold_dust", DUST);
    public static final DeferredItem<Item> NOTE = ITEMS.register("linking_node", () -> new LinkingNodeItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LICH_KEY = ITEMS.register("lich_key", () -> new LichKeyItem(new Item.Properties().stacksTo(1).fireResistant()));
    public DoorsMod(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus);
        bus.addListener(DoorsNetwork::register);
        bus.addListener(this::creative);
        NeoForge.EVENT_BUS.register(DoorsEvents.class);
    }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) { e.accept(DUST_ITEM.get()); e.accept(NOTE.get()); e.accept(LICH_KEY.get()); }
    }
}
