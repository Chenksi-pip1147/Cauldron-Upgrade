package net.chenksi.cauldronupgrade.neucauldron;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Non-ticking metadata; source and flowing cells both survive saves and chunk sync. */
public final class PoolData extends BlockEntity {
    private volatile Mixture mix;
    private int taken;
    public boolean full(){return taken==0;}
    public void refill(Mixture value){taken=0;mix=null;set(value);}
    public void bottle(){
        if(++taken>=3)level.setBlockAndUpdate(worldPosition,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        else{
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
        }
    }
    public PoolData(BlockPos p,BlockState state){super(Kettles.data,p,state);}
    public Mixture mix(){return mix;}
    void set(Mixture value){
        if(value==null||value.equals(mix))return;
        mix=value;
        setChanged();
        if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
    }
    @Override protected void saveAdditional(CompoundTag tag){
        super.saveAdditional(tag);
        tag.putInt("Taken",taken);
        if(mix!=null)tag.put("Liquid",mix.bucket().save(new CompoundTag()));
    }
    @Override public void load(CompoundTag tag){
        super.load(tag);
        taken=tag.getInt("Taken");
        mix=tag.contains("Liquid")?Mixture.read(ItemStack.of(tag.getCompound("Liquid"))):null;
        if(level!=null&&level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),8);
    }
    @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
