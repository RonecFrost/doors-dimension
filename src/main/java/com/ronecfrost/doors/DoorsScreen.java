package com.ronecfrost.doors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class DoorsScreen extends Screen {
    private final DoorsNetwork.Open data;
    private EditBox field;
    DoorsScreen(DoorsNetwork.Open data){super(Component.literal(data.mode().equals("anchor")?"Dimensional Anchor":"Linking Node"));this.data=data;}
    static void open(DoorsNetwork.Open p){Minecraft.getInstance().setScreen(new DoorsScreen(p));}
    @Override protected void init(){
        field=new EditBox(font,width/2-105,height/2-15,210,20,Component.literal("Name or code"));
        field.setMaxLength(64);field.setValue(data.text());addRenderableWidget(field);setInitialFocus(field);
        addRenderableWidget(Button.builder(Component.literal(data.mode().equals("anchor")?"Establish Anchor":"Inscribe"),b->submit()).bounds(width/2-70,height/2+18,140,20).build());
    }
    void submit(){if(!field.getValue().isBlank()){PacketDistributor.sendToServer(new DoorsNetwork.Submit(field.getValue()));onClose();}}
    @Override public boolean keyPressed(int key,int scan,int mods){if(key==257||key==335){submit();return true;}return super.keyPressed(key,scan,mods);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        g.drawCenteredString(font,title,width/2,height/2-65,0xFFE3A8);
        g.drawCenteredString(font,data.mode().equals("anchor")?"Name a new or existing dimension":"Enter your door's linking sequence",width/2,height/2-38,0xFFFFFF);
        super.render(g,mx,my,partial);
    }
}
