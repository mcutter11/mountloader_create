package dev.mountloader;

import com.mojang.math.Axis;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import static dev.mountloader.LoaderMenu.*;

@EventBusSubscriber(modid="mountloader",value=Dist.CLIENT)
public final class LoaderScreen extends AbstractContainerScreen<LoaderMenu> {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        var container=ModList.get().getModContainerById("mountloader").orElseThrow();
        container.registerExtensionPoint(IConfigScreenFactory.class,
            (mod,parent) -> new ConfigurationScreen(container,parent));
    }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(MountLoader.MENU.get(),LoaderScreen::new);
    }
    LoaderScreen(LoaderMenu menu,Inventory player,Component name) {
        super(menu,player,name);
        imageWidth=248;
        imageHeight=203;
    }

    private static final int INK=0xff181f23, PANEL=0xff303b40, GOLD=0xffffc471,
        LIGHT=0xffeef1e9, MUTED=0xffb2c4c7, GREEN=0xff91e5a6;
    private void text(GuiGraphics g,String s,int x,int y,int color) {
        g.drawString(font,s,x,y,color,false);
    }
    private void key(GuiGraphics g,String s,int x,int y,int w,boolean active) {
        g.fill(x,y,x+w,y+14,active ? GOLD:0xff46555c);
        text(g,s,x+(w-font.width(s))/2,y+3,active ? INK:LIGHT);
    }
    private void well(GuiGraphics g,int x,int y,int color) {
        g.fill(x-1,y-1,x+17,y+17,0xff526066);
        g.fill(x,y,x+16,y+16,color);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        int length=menu.data.get(LENGTH), offset=menu.offset();
        Magazine.Mode mode=Magazine.Mode.values()[menu.data.get(MODE)];
        boolean on=mode!=Magazine.Mode.OFF;
        g.fill(0,0,imageWidth,imageHeight,0xff9b7755);
        g.fill(1,1,imageWidth-1,imageHeight-1,INK);
        g.fill(2,2,246,19,PANEL);
        text(g,"AUTOLOADER",6,7,GOLD);
        text(g,length==0 ? "No cannon" : (length+1)+" blocks / "+length+" slots",72,7,LIGHT);
        key(g,mode.name(),182,4,60,on);
        if (offset>0) key(g,"<",5,22,15,false);
        if (offset+9<length) key(g,">",226,22,16,false);
        if (length==0) text(g,"Assemble a mounted big cannon",X,25,MUTED);
        else renderProfile(g,length,offset);
        text(g,"Shot",6,Y+4,GOLD);
        key(g,"x",214,Y+1,27,false);
        for (int col=0;col<COLUMNS && offset+col<length;col++)
            well(g,X+18*col,Y,0xff594532);
        text(g,"Stock",6,59,GOLD);
        int ticks=menu.data.get(TIME);
        String status=on ? Magazine.Status.values()[menu.data.get(STATUS)].text : "Switched off";
        if (on && ticks>0) status="Cooldown "+((ticks+19)/20)+"s";
        text(g,status,X,59,on ? GREEN:MUTED);
        text(g,length==0 ? "" : (offset+1)+"-"+Math.min(length,offset+9),205,59,MUTED);
        for (int i=0;i<27;i++) {
            well(g,X+i%9*18,69+i/9*18,0xff354349);
            well(g,X+i%9*18,125+i/9*18,0xff414a4e);
        }
        for (int i=0;i<9;i++) well(g,X+i*18,183,0xff524738);
        g.pose().popPose();
    }

    private void renderProfile(GuiGraphics g,int length,int offset) {
        Direction dir=Direction.from3DDataValue(menu.data.get(DIR));
        g.flush();
        for (int i=offset==0 ? 0:1;i<=9 && offset+i<=length;i++) {
            var state=Block.stateById(menu.stateId(i));
            if (state.isAir()) continue;
            int x=X+(i-1)*18;
            if (state.getRenderShape()!=RenderShape.MODEL) {
                g.renderItem(state.getBlock().asItem().getDefaultInstance(),x,21);
                continue;
            }
            var pose=g.pose();
            pose.pushPose();
            pose.translate(x+8,29,80);
            pose.scale(18,-15,15);
            // Rotate the complete assembly so its positive load direction always points right.
            switch (dir) {
                case WEST -> pose.mulPose(Axis.YP.rotationDegrees(180));
                case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(90));
                case UP -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
                case DOWN -> pose.mulPose(Axis.ZP.rotationDegrees(90));
                default -> {}
            }
            pose.translate(-0.5,-0.5,-0.5);
            minecraft.getBlockRenderer().renderSingleBlock(state,pose,g.bufferSource(),
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,net.neoforged.neoforge.client.model.data.ModelData.EMPTY,null);
            pose.popPose();
        }
        g.flush();
    }

    private int control(int x,int y) {
        if (y>=4 && y<18 && x>=182 && x<242) return 0;
        if (y>=22 && y<36) {
            if (x>=5 && x<20 && menu.offset()>0) return 1;
            if (x>=226 && x<242 && menu.offset()+9<menu.data.get(LENGTH)) return 2;
        }
        if (y>=Y && y<Y+18 && x>=214 && x<241) return 6;
        return -1;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        int id=control((int)mx-leftPos,(int)my-topPos);
        if (id>=0 && button==0) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        int x=mx-leftPos,y=my-topPos,id=control(x,y);
        String hint=null;
        if (id==0) hint="OFF / ON / REDSTONE (power any side)";
        else if (id==1 || id==2) hint=id==1 ? "Toward breech":"Toward muzzle";
        else if (id==6) hint="Clear this entire shot row";
        else if (y>=20 && y<39 && x>=X-18 && x<X+162) {
            int i=(x-X+18)/18;
            if ((i>0 || menu.offset()==0) && menu.offset()+i<=menu.data.get(LENGTH) && menu.data.get(LENGTH)>0) {
                var block=Block.stateById(menu.stateId(i)).getBlock();
                hint=(i==0 ? "Breech": "Position "+(menu.offset()+i))+" - "+block.getName().getString();
            }
        } else if (hoveredSlot!=null && hoveredSlot.container==menu.samples && !hoveredSlot.hasItem()) {
            hint="Click with ammo to copy. Right-click to clear.";
        }
        if (hint!=null) g.renderTooltip(font,Component.literal(hint),mx,my);
        else renderTooltip(g,mx,my);
    }
}
