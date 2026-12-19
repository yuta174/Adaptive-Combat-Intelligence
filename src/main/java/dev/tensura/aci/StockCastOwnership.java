package dev.tensura.aci;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.GeneralSecurityException;
import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/**
 * A negative veto only, never proof that ACI can claim execution. Always defer
 * on known stock-owned actors with the qualified addon version installed.
 * Read role on each decision and commit, including held-input validation;
 * roles can change after the actor's spawn or after preparation.
 */
final class StockCastOwnership {
    private static final String UTILS_DIGEST="1355bcb85cf7d74994910ab507ead0f87e97975f4146bd0231f06b1cef743b85";
    private static final String NIGHTMARE_DIGEST="46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0";
    private static final ResourceLocation SENTIENT=ResourceLocation.fromNamespaceAndPath("nightmareutils","sentient");
    private static final ResourceLocation SENTIENT_DISINTEGRATE=ResourceLocation.fromNamespaceAndPath("nightmareutils","sentientdisintegrate");
    private record Stock(boolean utilityPresent, boolean utilityPinned, boolean raphaelPinned,
                         Method config, Field enabled, Method isSentient, Method isSentientDisintegrate) {}

    private static final class Resolved {
        private static final Stock STOCK=resolve();
        private static Stock resolve() {
            if(!ModList.get().isLoaded("nightmareutils"))
                return new Stock(false,false,false,null,null,null,null);
            if(!digest("nightmareutils",UTILS_DIGEST))
                return new Stock(true,false,false,null,null,null,null);
            boolean nightmare=NightmaresSupport.matched()&&digest("trnightmare",NIGHTMARE_DIGEST);
            try {
                var loader=StockCastOwnership.class.getClassLoader();
                var api=Class.forName("dev.shadowako.nightmareutils.api.NightmareUtilsApi",false,loader);
                var sentient=Class.forName("dev.shadowako.nightmareutils.service.SentientSkillService",false,loader);
                var config=api.getMethod("autocastConfig");
                var enabled=config.getReturnType().getField("enabled");
                var has=sentient.getMethod("hasSentient",LivingEntity.class);
                var disintegrate=sentient.getMethod("hasSentientDisintegrate",LivingEntity.class);
                if(enabled.getType()==boolean.class&&has.getReturnType()==boolean.class
                        &&disintegrate.getReturnType()==boolean.class)
                    return new Stock(true,true,nightmare,config,enabled,has,disintegrate);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){/* No added casting if the pinned provider cannot be read. */}
            return new Stock(true,true,nightmare,null,null,null,null);
        }
        private static boolean digest(String mod,String hash){
            try{return ModList.get().isLoaded(mod)&&NightmareDiscovery.hasDigest(mod,hash);}
            catch(IOException|GeneralSecurityException|RuntimeException ex){return false;}
        }
    }

    static boolean pinnedPair() {
        return Resolved.STOCK.utilityPinned() && Resolved.STOCK.raphaelPinned() && Resolved.STOCK.config()!=null;
    }
    static boolean reserved(Mob actor) {
        var stock=Resolved.STOCK;
        if(!stock.utilityPresent())return false;
        if(!stock.utilityPinned() || stock.config()==null)return true;
        try {
            // Sentient can toggle native combat skills independently of the autocast config.
            if(!Boolean.FALSE.equals(stock.isSentient().invoke(null,actor))
                    || !Boolean.FALSE.equals(stock.isSentientDisintegrate().invoke(null,actor)))return true;
            var config=stock.config().invoke(null);
            if(config==null)return true;
            return stock.enabled().getBoolean(config) && stock.raphaelPinned()
                && actor.getPersistentData().getBoolean("ego_body");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return true;}
    }
    // The provider can still start a native cast after the live marker clears.
    // Without a pending-work API, never reclaim this loaded object after observing
    // a stock claim. Genuine unload/restart constructs a fresh actor, while the
    // provider gets its own entity-leave cleanup; there is no guessed grace timer.
    static boolean blocksAci(Mob actor) {
        if (!(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return true;
        var memory=(StockClaimMemory)actor;
        if(memory.aci$hasSeenStockClaim())return true;
        if(!reserved(actor))return false;
        memory.aci$rememberStockClaim();
        return true;
    }

    static void observeJoin(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Mob actor)blocksAci(actor);
    }

    static void registerObservations(){
        SkillEvents.UNLOCK_SKILL.register((skill,owner,message)->observeSkill(skill,owner));
        SkillEvents.REMOVE_SKILL.register((skill,owner,message)->observeSkill(skill,owner));
    }

    private static EventResult observeSkill(ManasSkillInstance skill, LivingEntity owner){
        var id=skill.getSkillId();
        // REMOVE_SKILL is dispatched before native storage forgets the learned skill.
        // Do not cancel or change somebody else's native skill transaction.
        if(owner instanceof Mob actor && (SENTIENT.equals(id)||SENTIENT_DISINTEGRATE.equals(id)))blocksAci(actor);
        return EventResult.pass();
    }
    private StockCastOwnership(){}
}
