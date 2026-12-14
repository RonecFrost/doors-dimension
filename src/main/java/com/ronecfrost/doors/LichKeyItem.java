package com.ronecfrost.doors;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

public final class LichKeyItem extends Item {
    public LichKeyItem(Properties p){super(p);}
    @Override public void onDestroyed(net.minecraft.world.entity.item.ItemEntity entity,net.minecraft.world.damagesource.DamageSource source){
        if(entity.level() instanceof net.minecraft.server.level.ServerLevel l)DoorLocks.destroyKey(l.getServer(),entity.getItem());
    }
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
            lines.add(Component.literal("Right-click to summon an escape portal").withStyle(ChatFormatting.GOLD));
            lines.add(Component.literal("Left-click a linked door to lock or unlock it").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Sneak-right-click an unused realm door to rebind").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
