package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;

public final class Vessel extends BlockEntity {
    // Internal unit is 1/3 mB, exactly divisible by both 3 and 40.
    public static final int FULL=3000,BOTTLE=1000,ARROW=75,LEATHER=750;
    Mixture liquid;
    int units,color;
    final List<ItemStack> steps=new ArrayList<>();
    UUID owner;
    long lastStir;
    int progress;
    Brew active;
    public Vessel(BlockPos p,BlockState s){super(Kettles.tile,p,s);}
    public Mixture liquid(){return liquid;}
    public int units(){return units;}
    public float height(){return (4.08f+10.92f*units/FULL)/16f;}
    public int color(){return liquid==null?color:liquid.rgb();}
    public int progress(){return progress;}
    // Client animation hint only. No persistence, no strong references to the world/player.
    private static final Map<Player,BlockPos> stirringAt=new WeakHashMap<>();
    void remember(Player p){if(level!=null&&level.isClientSide())stirringAt.put(p,worldPosition);}
    public UUID stirrer(){return owner;}
    public static Vessel stirring(Player p){
        if(!p.level().isClientSide()||!p.isUsingItem()||!p.getUseItem().is(Kettles.rod))return null;
        BlockPos pos=stirringAt.get(p);
        if(pos!=null&&p.level().getBlockEntity(pos) instanceof Vessel v&&v.brewing()
            &&p.getUUID().equals(v.owner))return v;
        Vessel hit=Rod.target(p);
        return hit!=null&&hit.brewing()&&(hit.owner==null||p.getUUID().equals(hit.owner))?hit:null;
    }
    public boolean brewing(){return !steps.isEmpty();}
    static BlockState state(int amount,boolean brew){
        return Kettles.basin.defaultBlockState().setValue(Basin.LEVEL,Math.clamp(amount/BOTTLE,1,3)).setValue(Basin.BREWING,brew);
    }
    static void put(Level w,BlockPos pos,Mixture m,int amount){
        if(amount<=0){w.setBlockAndUpdate(pos,Blocks.CAULDRON.defaultBlockState());return;}
        w.setBlockAndUpdate(pos,state(amount,false));
        if(w.getBlockEntity(pos) instanceof Vessel v){
            v.units=amount;v.liquid=m;v.steps.clear();v.reset();v.sync();
        }
    }
    void sync(){
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    Brew find(){
        var order=new Brew.Order(steps);
        return Brew.all(level).stream()
            .filter(h->h.value().matches(order,level))
            .sorted(Comparator.<net.minecraft.world.item.crafting.RecipeHolder<Brew>>comparingInt(h->h.value().specificity())
                .reversed().thenComparing(h->h.id().identifier())).map(h->h.value()).findFirst().orElse(null);
    }
    void reset(){owner=null;progress=0;active=null;}
    void stop(){if(owner!=null){reset();sync();}}
    void tick(){
        if(units<=0||(!brewing()&&liquid==null)){
            level.setBlockAndUpdate(worldPosition,Blocks.CAULDRON.defaultBlockState());
            return;
        }
        if(owner!=null){
            Player p=level.getPlayerByUUID(owner);
            if(p==null||!p.isAlive()||!p.isUsingItem()||!p.getUseItem().is(Kettles.rod)
                ||level.getGameTime()-lastStir>1||Rod.target(p)!=this)stop();
        }
    }
    @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput n){
        super.saveAdditional(n);
        n.putInt("Units",units);
        n.putInt("Tint",color);
        if(liquid!=null)n.store("Liquid",ItemStack.CODEC,liquid.bucket());
        if(brewing()){
            n.store("Steps",ItemStack.CODEC.listOf(),steps);
        }
    }
    @Override protected void loadAdditional(net.minecraft.world.level.storage.ValueInput n){
        super.loadAdditional(n);
        reset();
        progress=n.getIntOr("Stir",0);
        owner=n.read("Stirrer",UUIDUtil.CODEC).orElse(null);
        if(owner!=null&&level!=null&&level.isClientSide()){
            Player player=level.getPlayerByUUID(owner);
            if(player!=null)remember(player);
        }
        units=Math.clamp(n.getIntOr("Units",0),0,FULL);
        color=n.getIntOr("Tint",0);
        liquid=n.read("Liquid",ItemStack.CODEC).map(Mixture::read).orElse(null);
        steps.clear();
        for(var item:n.read("Steps",ItemStack.CODEC.listOf()).orElse(List.of()))steps.add(item.copyWithCount(1));
    }
    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider r){
        var n=saveWithoutMetadata(r);
        n.putInt("Stir",progress);
        if(owner!=null)n.store("Stirrer",UUIDUtil.CODEC,owner);
        return n;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
