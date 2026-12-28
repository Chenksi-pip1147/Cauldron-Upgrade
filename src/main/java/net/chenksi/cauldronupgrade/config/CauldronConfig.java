package net.chenksi.cauldronupgrade.config;

import java.util.*;
import net.chenksi.cauldronupgrade.neucauldron.CauldronRules;
import net.minecraft.world.level.material.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.common.ForgeConfigSpec;

@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid="cauldron_upgrade")
public final class CauldronConfig {
    public static final ForgeConfigSpec SPEC;
    private static volatile boolean spill;
    public static final String EXT="cauldron_upgrade.configuration";
    private static final ForgeConfigSpec.BooleanValue SPILL;
    private static final ForgeConfigSpec.IntValue TRIGGER,MINIMUM,BATCH;
    // TOML has no null. The empty string represents the optional, cleared upper bound.
    private static final ForgeConfigSpec.ConfigValue<Object> MAXIMUM;
    private static final ForgeConfigSpec.BooleanValue IRON;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLOCKED;
    private static volatile CauldronRules failures=CauldronRules.DEFAULTS;
    private static volatile Set<Fluid> noSpill=Set.of();
    public static CauldronRules failures(){return failures;}
    public static boolean allFluids(){return spill;}
    public static boolean requestedSpill(){return SPILL.get();}
    public static CauldronRules requestedRules(){
        int min=MINIMUM.get();
        Object max=MAXIMUM.get();
        // A reversed hand-edited range must not crash a world or silently swap its bounds.
        Integer upper=max instanceof Integer n&&n>=min?n:null;
        return new CauldronRules(TRIGGER.get(),min,upper,BATCH.get(),IRON.get());
    }
    public static Fluid resolveFluid(Object value){
        if(!(value instanceof String s)||s.indexOf(':')<=0)return null;
        var id=ResourceLocation.tryParse(s);
        if(id==null||!id.toString().equals(s))return null;
        var fluid=BuiltInRegistries.FLUID.getOptional(id).orElse(null);
        return fluid==Fluids.EMPTY?null:fluid;
    }
    public static List<String> requestedBlocked(){
        Set<String> ids=new LinkedHashSet<>();
        for(Object value:BLOCKED.get())if(resolveFluid(value)!=null)ids.add((String)value);
        return List.copyOf(ids);
    }
    private static Fluid source(Fluid fluid){
        return fluid instanceof FlowingFluid flowing?flowing.getSource():fluid;
    }
    public static boolean blocksSpill(Fluid fluid){
        return !noSpill.isEmpty()&&noSpill.contains(source(fluid));
    }
    public static void save(boolean all,CauldronRules rules,List<String> ids){
        Objects.requireNonNull(rules);
        if(ids.stream().anyMatch(id->resolveFluid(id)==null))throw new IllegalArgumentException("Unknown fluid");
        TRIGGER.set(rules.trigger());
        MINIMUM.set(rules.minimum());
        MAXIMUM.set(rules.maximum()==null?"":rules.maximum());
        BATCH.set(rules.batch());
        IRON.set(rules.dropIron());
        BLOCKED.set(List.copyOf(new LinkedHashSet<>(ids)));
        SPILL.set(all);
        SPEC.save();
    }
    static {
        var builder=new ForgeConfigSpec.Builder();
        builder.translation(EXT).push("cauldron_upgrade");
        SPILL=builder.comment("Also spill full registered mod cauldrons. May lead to exploits! Restart required.")
            .translation(EXT+".all").worldRestart().define("all_fluids",false);
        var defaults=CauldronRules.DEFAULTS;
        TRIGGER=builder.comment("Percent chance to destroy one incorrectly submitted ingredient.")
            .translation(EXT+".trigger").worldRestart().defineInRange("failure_chance",defaults.trigger(),0,100);
        MINIMUM=builder.comment("Lowest percent chance to break the cauldron on a destructive failure.")
            .translation(EXT+".minimum").worldRestart().defineInRange("break_chance_min",defaults.minimum(),0,100);
        MAXIMUM=builder.comment("Inclusive upper bound (0-100), or an empty string to use only the minimum.")
            .translation(EXT+".maximum").worldRestart()
            .<Object>define("break_chance_max",defaults.maximum(),CauldronRules::validMaximum);
        BATCH=builder.comment("Destroyed percentage of a batch, rounded up. Zero destroys one item.")
            .translation(EXT+".batch").worldRestart().defineInRange("batch_loss_percent",defaults.batch(),0,100);
        IRON=builder.comment("Drop 1-3 iron ingots when failed brewing destroys the cauldron.")
            .translation(EXT+".iron").worldRestart().define("drop_iron",defaults.dropIron());
        BLOCKED=builder.comment("Registered fluid IDs excluded only from spilling when a full cauldron breaks.")
            .translation(EXT+".blocked").worldRestart()
            .defineListAllowEmpty("blocked_spills",List.<String>of(),v->v instanceof String);
        builder.pop();
        SPEC=builder.build();
    }
    @SubscribeEvent public static void loaded(ModConfigEvent.Loading event){
        if(event.getConfig().getSpec()!=SPEC)return;
        spill=SPILL.get();
        failures=requestedRules();
        Set<Fluid> blocked=new HashSet<>();
        for(Object raw:BLOCKED.get()){
            Fluid f=resolveFluid(raw);
            if(f!=null)blocked.add(source(f));
        }
        noSpill=Set.copyOf(blocked);
    }
}
