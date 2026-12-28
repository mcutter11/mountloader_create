package dev.mountloader;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCannonPropellantBlock;

public final class LoaderMenu extends AbstractContainerMenu {
    static final int X=44, Y=40, COLUMNS=9;
    static final int LENGTH=0, PAGE=1, MODE=2, TIME=3, STATUS=4, DIR=5, STATES=6;
    final Magazine mag;
    final Container stock;
    final SimpleContainer samples=new SimpleContainer(COLUMNS);
    final ContainerData data=new SimpleContainerData(STATES+20);
    private int page;

    LoaderMenu(int id,Inventory inv) { this(id,inv,null); }
    LoaderMenu(int id,Inventory inv,Magazine magazine) {
        super(MountLoader.MENU.get(),id);
        mag=magazine;
        stock=mag==null ? new SimpleContainer(27) : mag;
        addDataSlots(data);
        syncPage();
        for (int i=0;i<COLUMNS;i++) {
            final int col=i;
            addSlot(new Slot(samples,i,X+18*col,Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean isActive() { return offset()+col<data.get(LENGTH); }
            });
        }
        for (int i=0;i<27;i++) addSlot(new Slot(stock,i,X+18*(i%9),69+18*(i/9)));
        for (int i=0;i<27;i++) addSlot(new Slot(inv,i+9,X+18*(i%9),125+18*(i/9)));
        for (int i=0;i<9;i++) addSlot(new Slot(inv,i,X+18*i,183));
    }

    int offset() { return data.get(PAGE)*COLUMNS; }
    int stateId(int index) {
        return (data.get(STATES+2*index)&65535) | (data.get(STATES+2*index+1)<<16);
    }
    private void syncPage() {
        if (mag==null) return;
        page=Math.clamp(page,0,Math.max(0,(mag.length()-1)/COLUMNS));
        data.set(LENGTH,mag.length());
        data.set(PAGE,page);
        data.set(MODE,mag.mode.ordinal());
        data.set(TIME,mag.remaining());
        data.set(STATUS,mag.status.ordinal());
        data.set(DIR,mag.direction.get3DDataValue());
        for (int i=0;i<=COLUMNS;i++) {
            int index=offset()+i;
            int id=index<mag.profile.size() ? Block.getId(mag.profile.get(index)):0;
            data.set(STATES+2*i,id&65535);
            data.set(STATES+2*i+1,id>>>16);
        }
        for (int i=0;i<COLUMNS;i++) {
            int col=offset()+i;
            ItemStack sample=col<mag.length() ? mag.plan.getOrDefault(col,ItemStack.EMPTY):ItemStack.EMPTY;
            if (!ItemStack.matches(samples.getItem(i),sample)) samples.setItem(i,sample.copy());
        }
    }
    @Override public void broadcastChanges() { syncPage(); super.broadcastChanges(); }
    @Override public boolean stillValid(Player p) { return stock.stillValid(p); }
    @Override public boolean canDragTo(Slot slot) { return slot.container!=samples; }
    @Override public boolean canTakeItemForPickAll(ItemStack stack,Slot slot) { return slot.container!=samples; }

    @Override public void clicked(int slot,int button,ClickType type,Player p) {
        if (!stillValid(p) || p.isSpectator() || slot>=slots.size()) return;
        if (slot<0 && slot!=-999 && slot!=-1) return;
        if (slot<0 || slot>=COLUMNS) { super.clicked(slot,button,type,p); return; }
        if (mag==null || type!=ClickType.PICKUP) return;
        int col=page*COLUMNS+slot;
        if (col>=mag.length()) return;
        var row=mag.plan;
        ItemStack cursor=getCarried();
        if (button==1 || cursor.isEmpty()) row.remove(col);
        else if (button==0 && (Block.byItem(cursor.getItem()) instanceof BigCannonPropellantBlock
            || Block.byItem(cursor.getItem()) instanceof ProjectileBlock<?>)) row.put(col,cursor.copyWithCount(1));
        else return;
        mag.setChanged();
        syncPage();
    }
    @Override public boolean clickMenuButton(Player p,int id) {
        if (mag==null || !stillValid(p) || p.isSpectator()) return false;
        if (id==0) mag.mode=Magazine.Mode.values()[(mag.mode.ordinal()+1)%3];
        else if (id==1 && page>0) page--;
        else if (id==2 && (page+1)*COLUMNS<mag.length()) page++;
        else if (id==6) mag.plan.clear();
        else return false;
        mag.setChanged();
        broadcastChanges();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player p,int index) {
        if (!stillValid(p) || p.isSpectator() || index<COLUMNS || index>=slots.size()) return ItemStack.EMPTY;
        Slot slot=slots.get(index);
        ItemStack stack=slot.getItem(), before=stack.copy();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int playerStart=COLUMNS+stock.getContainerSize();
        if (index<playerStart ? !moveItemStackTo(stack,playerStart,slots.size(),true)
            : !moveItemStackTo(stack,COLUMNS,playerStart,false))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
}
