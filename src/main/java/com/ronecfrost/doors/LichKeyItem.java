package com.ronecfrost.doors;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

public final class LichKeyItem extends Item {
    public LichKeyItem(Properties p){super(p);}
    @Override public boolean isFoil(ItemStack s){
        return !DoorsEvents.note(s).getString("lichKey").isBlank()||super.isFoil(s);
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext context,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(s,context,lines,flag);
        var tag=DoorsEvents.note(s);
        if(tag.getString("lichKey").isBlank()){
            lines.add(Component.literal("Unbound: right-click an unused door inside a Doors Dimension").withStyle(ChatFormatting.GRAY));
        }else{
            lines.add(Component.literal("Dimension: "+tag.getString("realmName")).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("Destination: "+tag.getString("destination")).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Sneak + right-click in air to summon an escape portal").withStyle(ChatFormatting.GOLD));
        }
    }
}
