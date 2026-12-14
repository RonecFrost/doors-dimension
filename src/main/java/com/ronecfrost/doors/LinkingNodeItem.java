package com.ronecfrost.doors;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import java.util.List;

public final class LinkingNodeItem extends Item {
    public LinkingNodeItem(Properties properties){super(properties);}
    static void refresh(ItemStack stack,CompoundTag tag){
        boolean written=!tag.getString("code").isBlank();
        if(written){
            CustomModelData model=new CustomModelData(1);
            if(!model.equals(stack.get(DataComponents.CUSTOM_MODEL_DATA)))stack.set(DataComponents.CUSTOM_MODEL_DATA,model);
        }else if(stack.has(DataComponents.CUSTOM_MODEL_DATA))stack.remove(DataComponents.CUSTOM_MODEL_DATA);
        String realm=tag.getString("realm");
        if(!realm.isBlank()){
            var r=Realms.find(realm);
            if(r!=null&&!r.name.equals(tag.getString("realmName"))){
                tag.putString("realmName",r.name);
                stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
            }
        }
    }
    @Override public boolean isFoil(ItemStack stack){
        return !DoorsEvents.note(stack).getString("realm").isBlank()||super.isFoil(stack);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(stack,context,lines,flag);
        CompoundTag tag=DoorsEvents.note(stack);
        String code=tag.getString("code"),realm=tag.getString("realm"),name=tag.getString("realmName");
        lines.add(Component.literal(code.isBlank()?"Blank — right-click to inscribe":"Code: "+code).withStyle(ChatFormatting.GRAY));
        if(realm.isBlank())lines.add(Component.literal("Unattuned — use on an active anchor").withStyle(ChatFormatting.DARK_GRAY));
        else lines.add(Component.literal("Dimension: "+(name.isBlank()?"Unknown (reattune or carry to refresh)":name)).withStyle(ChatFormatting.AQUA));
    }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected){
        super.inventoryTick(stack,level,entity,slot,selected);
        if(!level.isClientSide&&entity.tickCount%20==0)refresh(stack,DoorsEvents.note(stack));
    }
}
