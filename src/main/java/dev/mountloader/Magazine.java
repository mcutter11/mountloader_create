package dev.mountloader;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.*;
import rbasamoyai.createbigcannons.cannons.big_cannons.*;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.screw_breech.ScrewBreechBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.*;

public final class Magazine extends BaseContainerBlockEntity {
    enum Status {
        OFF("Switched off"), MOUNT("Assemble a big cannon"), OPEN("Close the breech"),
        BUSY("Loaded or obstructed"), EMPTY("Set up a shot row"), GAP("Remove gaps in row"),
        AMMO("Missing matching ammo"), STRESS("Check chamber strength"), INVALID("Check charge order"),
        SHELL("End row with a shell"), SPACE("Check cannon length"), WAIT("Cooling down"),
        PAUSE("Waiting for redstone"), EDIT("Menu open - paused"), READY("Ready");
        final String text;
        Status(String s) { text=s; }
    }
    private NonNullList<ItemStack> stock = NonNullList.withSize(27,ItemStack.EMPTY);
    final TreeMap<Integer,ItemStack> plan=new TreeMap<>();
    final List<BlockState> profile = new ArrayList<>();
    Direction direction = Direction.EAST;
    enum Mode { OFF, ON, REDSTONE }
    Mode mode=Mode.OFF;
    boolean powered;
    long readyAt;
    Status status = Status.OFF;

    public Magazine(BlockPos p,BlockState s) { super(MountLoader.MAG.get(),p,s); }
    @Override public int getContainerSize() { return 27; }
    @Override protected NonNullList<ItemStack> getItems() { return stock; }
    @Override protected void setItems(NonNullList<ItemStack> items) { stock=items; }
    @Override protected Component getDefaultName() { return Component.literal("Cannon Autoloader"); }
    @Override protected AbstractContainerMenu createMenu(int id,Inventory inv) {
        refresh((ServerLevel)level,getBlockState());
        return new LoaderMenu(id,inv,this);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider access) {
        super.saveAdditional(tag,access);
        ContainerHelper.saveAllItems(tag,stock,access);
        tag.putInt("Mode",mode.ordinal());
        tag.putLong("ReadyAt",readyAt);
        ListTag samples=new ListTag();
        for (var e:plan.entrySet()) {
            CompoundTag entry=new CompoundTag();
            entry.putInt("Column",e.getKey());
            entry.put("Sample",e.getValue().save(access));
            samples.add(entry);
        }
        tag.put("Plan",samples);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider access) {
        super.loadAdditional(tag,access);
        stock=NonNullList.withSize(27,ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag,stock,access);
        mode=tag.contains("Mode") ? Mode.values()[Math.floorMod(tag.getInt("Mode"),3)]
            : (tag.getBoolean("Enabled") ? Mode.ON : Mode.OFF);
        readyAt=tag.getLong("ReadyAt");
        // Older saves contain up to three rows. Samples are filters, never real inventory.
        plan.clear();
        int first=3;
        for (Tag raw:tag.getList("Plan",Tag.TAG_COMPOUND)) {
            CompoundTag e=(CompoundTag)raw;
            int r=e.getInt("Row"), c=e.getInt("Column");
            if (r<0 || r>first || r>=3 || c<0) continue;
            ItemStack stack=ItemStack.parse(access,e.getCompound("Sample")).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) continue;
            if (r<first) { plan.clear(); first=r; }
            plan.put(c,stack.copyWithCount(1));
        }
    }
    int length() { return Math.max(0,profile.size()-1); }
    int remaining() { return Math.clamp(readyAt-level.getGameTime(),0,20*600); }

    private PitchOrientedContraptionEntity refresh(ServerLevel l,BlockState state) {
        profile.clear();
        BlockPos target=worldPosition.relative(state.getValue(MountLoader.Loader.FACE));
        if (!l.getChunkSource().hasChunk(target.getX()>>4,target.getZ()>>4)) return null;
        BlockEntity mount=l.getBlockEntity(target);
        var entity=mount instanceof CannonMountBlockEntity m ? m.getContraption()
            : mount instanceof FixedCannonMountBlockEntity f ? f.getContraption() : null;
        if (entity==null || !entity.isAlive() || !(entity.getContraption() instanceof MountedBigCannonContraption gun)
            || gun.isDropMortar()) return null;
        direction=gun.initialOrientation();
        BlockPos start=gun.getStartPos();
        var breech=gun.getBlocks().get(start.relative(direction.getOpposite()));
        if (breech==null || !(breech.state().getBlock() instanceof BigCannonBlock)) return null;
        profile.add(breech.state());
        for (int i=0;i<gun.getBlocks().size();i++) {
            BlockPos pos=start.relative(direction,i);
            var part=gun.getBlocks().get(pos);
            if (part==null || !(part.state().getBlock() instanceof BigCannonBlock)
                || !(gun.presentBlockEntities.get(pos) instanceof IBigCannonBlockEntity)) break;
            profile.add(part.state());
        }
        return length()==0 ? null : entity;
    }

    void update(ServerLevel l,BlockState state) {
        var entity=refresh(l,state);
        if (entity==null) { status=Status.MOUNT; return; }
        if (mode==Mode.OFF) { status=Status.OFF; return; }
        if (remaining()>0) { status=Status.WAIT; return; }
        if (mode==Mode.REDSTONE && !l.hasNeighborSignal(worldPosition)) { status=Status.PAUSE; return; }
        boolean editing=l.players().stream().anyMatch(p -> !p.isSpectator() && p.containerMenu instanceof LoaderMenu menu && menu.mag==this);
        status=load(l,entity,(MountedBigCannonContraption)entity.getContraption(),editing);
    }

    // Use the same propellant combination rules as CBC's firing code.
    private abstract static class Rules extends MountedBigCannonContraption {
        static boolean valid(List<StructureBlockInfo> charges,Direction d) {
            return PropellantContext.safeLoad(charges,d);
        }
    }

    private Status load(ServerLevel l,PitchOrientedContraptionEntity entity,MountedBigCannonContraption gun,boolean editing) {
        BlockPos start=gun.getStartPos(), rear=start.relative(direction.getOpposite());
        BlockState end=profile.getFirst();
        if (gun.presentBlockEntities.get(rear) instanceof QuickfiringBreechBlockEntity quick
            && (quick.getOpenProgress()>0 || quick.getOpenDirection()!=0)) return Status.OPEN;
        if (end.hasProperty(ScrewBreechBlock.OPEN) && end.getValue(ScrewBreechBlock.OPEN)!=BigCannonEnd.CLOSED)
            return Status.OPEN;
        if (((BigCannonBlock)end.getBlock()).getOpeningType(gun,end,rear)!=BigCannonEnd.CLOSED) return Status.OPEN;

        BigCannonBehavior spent=null;
        ItemStack casing=ItemStack.EMPTY;
        for (var e:gun.presentBlockEntities.entrySet()) {
            if (!(e.getValue() instanceof IBigCannonBlockEntity part)) continue;
            var held=part.cannonBehavior().block();
            if (held.state().isAir()) continue;
            if (e.getKey().equals(start) && held.state().getBlock() instanceof BigCartridgeBlock cartridge
                && BigCartridgeBlock.getPowerFromData(held)==0) {
                spent=part.cannonBehavior();
                casing=cartridge.getExtractedItem(held,l.registryAccess());
            } else return Status.BUSY;
        }
        if (plan.isEmpty()) return Status.EMPTY;
        if (plan.lastKey()>=length()) return Status.SPACE;
        if (plan.lastKey()!=plan.size()-1) return Status.GAP;
        if (plan.size()<2) return Status.SHELL;
        int[] used=new int[27];
        List<BigCannonBehavior> chambers=new ArrayList<>();
        List<StructureBlockInfo> load=new ArrayList<>();
        Set<BlockPos> changed=new LinkedHashSet<>();
        float stress=0;
        for (int i=0;i<plan.size();i++) {
            ItemStack sample=plan.get(i);
            int slot=0;
            while (slot<27 && (stock.get(slot).getCount()<=used[slot]
                || !ItemStack.isSameItemSameComponents(sample,stock.get(slot)))) slot++;
            if (slot==27) return Status.AMMO;
            used[slot]++;
            BlockPos pos=start.relative(direction,i);
            var part=(IBigCannonBlockEntity)gun.presentBlockEntities.get(pos);
            ItemStack stack=stock.get(slot).copyWithCount(1);
            Block block=Block.byItem(stack.getItem());
            StructureBlockInfo info;
            if (i<plan.size()-1) {
                if (!(block instanceof BigCannonPropellantBlock powder) || block instanceof ProjectileBlock<?>) return Status.INVALID;
                info=powder.getHandloadingInfo(stack,pos,direction,l.registryAccess());
                if ((i==0 && !powder.canBeIgnited(info,direction)) || powder.getChargePower(info)<=0) return Status.INVALID;
                stress+=powder.getStressOnCannon(info);
                if (!part.blockCanHandle(gun.getBlocks().get(pos)) || stress>gun.getMaxSafeCharges()) return Status.STRESS;
            } else {
                if (!(block instanceof ProjectileBlock<?> shell)) return Status.SHELL;
                if (!Rules.valid(List.copyOf(load),direction)) return Status.INVALID;
                info=shell.getHandloadingInfo(stack,pos,direction,l.registryAccess());
                if (!shell.isComplete(List.of(info),direction) || !shell.isValidAddition(List.of(info),info,0,direction)) return Status.SHELL;
            }
            if (part.cannonBehavior()==spent ? !part.canPushBlock(info) : !part.cannonBehavior().canLoadBlock(info))
                return Status.SPACE;
            chambers.add(part.cannonBehavior());
            load.add(info);
            changed.add(pos);
        }
        if (editing) return Status.EDIT;
        for (int i=0;i<27;i++) if (used[i]>0) removeItem(i,used[i]);
        for (int i=0;i<load.size();i++) chambers.get(i).loadBlock(load.get(i));
        if (!casing.isEmpty()) Block.popResource(l,worldPosition.above(),casing);
        readyAt=l.getGameTime()+20L*MountLoader.COOLDOWN_SECONDS.get();
        setChanged();
        BigCannonBlock.writeAndSyncMultipleBlockData(changed,entity,gun);
        l.playSound(null,worldPosition,SoundEvents.PISTON_EXTEND,SoundSource.BLOCKS,0.45f,1.3f);
        return Status.WAIT;
    }
}
