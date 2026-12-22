package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedSpellcraftPriorityAccess;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Stock ownership veto, never a numbered spell-slot or new execution route. */
public final class SpellcraftPriority {
    public static final String PROVIDER="com.github.hvnbael.trnightmare.feature.spellcraft.SpellSubordinates";
    private static final String TAUGHT="trnightmare_taught_spells";
    private record Seen(ServerLevel level,long time){}
    private static final Map<Mob,Seen> FINISH_TICK=new WeakHashMap<>();
    private static final ThreadLocal<Mob> CALLBACK=new ThreadLocal<>();

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nativeSpellcraftPriority&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    static boolean blocks(Mob a){
        if(!enabled()||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        if(CALLBACK.get()==a)return true;
        var seen=FINISH_TICK.get(a);
        if(seen!=null){
            if(seen.level()==w&&seen.time()==w.getGameTime())return true;
            FINISH_TICK.remove(a);
        }
        try{
            return ScopedSpellcraftPriorityAccess.aci$getChants().containsKey(a.getUUID());
        }catch(RuntimeException|LinkageError|AssertionError unavailable){
            // Actor has real provider teaching state but the pinned active ledger is unavailable.
            // Do not assume it is safe to run concurrently.
            return a.getPersistentData().contains(TAUGHT);
        }
    }
    public static void chant(ServerLevel level,Mob actor,Object row,Runnable nativeChant){
        if(!enabled()||row==null||actor.level()!=level||!level.getServer().isSameThread()){nativeChant.run();return;}
        var previous=CALLBACK.get();CALLBACK.set(actor);
        try{
            nativeChant.run();
        }finally{
            // The provider removes its entry before attempting the native bill and effects. Keep
            // ownership for this single callback tick, never across later idle/cooldown time.
            FINISH_TICK.put(actor,new Seen(level,level.getGameTime()));
            if(previous==null)CALLBACK.remove();else CALLBACK.set(previous);
        }
    }
    private SpellcraftPriority(){}
}
