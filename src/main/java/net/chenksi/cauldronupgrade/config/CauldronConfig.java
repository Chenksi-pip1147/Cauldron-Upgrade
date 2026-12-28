package net.chenksi.cauldronupgrade.config;

import java.util.*;
import net.chenksi.cauldronupgrade.neucauldron.CauldronRules;
import net.minecraft.world.level.material.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class CauldronConfig {
    public static final ModConfigSpec SPEC;
    private static volatile boolean spill;
    public static final String EXT="cauldron_upgrade.configuration";
    private static final ModConfigSpec.BooleanValue SPILL;
    private static final ModConfigSpec.IntValue TRIGGER,MINIMUM,BATCH;
    // TOML has no null. The empty string represents the optional, cleared upper bound.
    private static final ModConfigSpec.ConfigValue<Object> MAXIMUM;
    private static final ModConfigSpec.BooleanValue IRON;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCKED;
    private static volatile CauldronRules failures=CauldronRules.DEFAULTS;
    private static volatile Set<Fluid> noSpill=Set.of();
    public static CauldronRules failures(){return failures;}
    public static boolean allFluids(){return spill;}
    public static boolean requestedSpill(){return SPILL.getRaw();}
    public static CauldronRules requestedRules(){
        int min=MINIMUM.getRaw();
        Object max=MAXIMUM.getRaw();
        // A reversed hand-edited range must not crash a world or silently swap its bounds.
        Integer upper=max instanceof Integer n&&n>=min?n:null;
        return new CauldronRules(TRIGGER.getRaw(),min,upper,BATCH.getRaw(),IRON.getRaw());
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
        for(Object value:BLOCKED.getRaw())if(resolveFluid(value)!=null)ids.add((String)value);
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
        var builder=new ModConfigSpec.Builder();
        builder.translation(EXT).push("cauldron_upgrade");
        SPILL=builder.comment("Also spill full registered mod cauldrons. May lead to exploits! Restart required.")
            .translation(EXT+".all").gameRestart().define("all_fluids",false);
        var defaults=CauldronRules.DEFAULTS;
        TRIGGER=builder.comment("Percent chance to destroy one incorrectly submitted ingredient.")
            .translation(EXT+".trigger").gameRestart().defineInRange("failure_chance",defaults.trigger(),0,100);
        MINIMUM=builder.comment("Lowest percent chance to break the cauldron on a destructive failure.")
            .translation(EXT+".minimum").gameRestart().defineInRange("break_chance_min",defaults.minimum(),0,100);
        MAXIMUM=builder.comment("Inclusive upper bound (0-100), or an empty string to use only the minimum.")
            .translation(EXT+".maximum").gameRestart()
            .<Object>define("break_chance_max",defaults.maximum(),CauldronRules::validMaximum);
        BATCH=builder.comment("Destroyed percentage of a batch, rounded up. Zero destroys one item.")
            .translation(EXT+".batch").gameRestart().defineInRange("batch_loss_percent",defaults.batch(),0,100);
        IRON=builder.comment("Drop 1-3 iron ingots when failed brewing destroys the cauldron.")
            .translation(EXT+".iron").gameRestart().define("drop_iron",defaults.dropIron());
        BLOCKED=builder.comment("Registered fluid IDs excluded only from spilling when a full cauldron breaks.")
            .translation(EXT+".blocked").gameRestart()
            .defineListAllowEmpty("blocked_spills",List.<String>of(),()->"",v->v instanceof String);
        builder.pop();
        SPEC=builder.build();
    }
    @SubscribeEvent public static void loaded(ModConfigEvent.Loading event){
        if(event.getConfig().getSpec()!=SPEC)return;
        spill=SPILL.get();
        failures=requestedRules();
        Set<Fluid> blocked=new HashSet<>();
        for(Object raw:BLOCKED.getRaw()){
            Fluid f=resolveFluid(raw);
            if(f!=null)blocked.add(source(f));
        }
        noSpill=Set.copyOf(blocked);
    }
}
