package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Genuine learned, race-qualified elemental release toggles. Manas/Tensura owns all ticks and combat responses. */
final class NightmareElementRelease {
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.skill.intrinsic.";
    private record Route(ResourceLocation id,String type){
        Route(String path,String suffix){this(ResourceLocation.fromNamespaceAndPath("trnightmare",path),PREFIX+suffix);}
        boolean exact(ManasSkillInstance i){
            return i!=null&&id.equals(i.getSkillId())&&i.getSkill()!=null&&type.equals(i.getSkill().getClass().getName());
        }
    }
    private static final List<Route> ROUTES=List.of(
        new Route("fire_ki_release","axolotl.FireKiReleaseSkill"),new Route("water_ki_release","axolotl.WaterKiReleaseSkill"),
        new Route("steel_ki_release","axolotl.SteelKiReleaseSkill"),new Route("poison_ki_release","axolotl.PoisonKiReleaseSkill"),
        new Route("dark_magic_release","DarkMagicReleaseSkill"),new Route("holy_magic_release","HolyMagicReleaseSkill"));
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&NightmareDefenseStancesHash.matches();
    }
    private static final class NightmareDefenseStancesHash {
        static boolean matches(){
            try{return NightmareDiscovery.hasDigest("trnightmare",NightmareDefenseStances.PIN);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static final class Lease {
        final Mob actor,opponent;final SkillStorage book;final ManasSkillInstance skill;final Route route;
        int arm;
        boolean owns,foreign,closing;
        Lease(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){actor=a;opponent=t;book=b;skill=i;route=r;}
    }
    // At most one native stance we activated per actor. Never claim a stance already toggled elsewhere.
    private static final Map<Mob,Lease> ACTORS=new IdentityHashMap<>();
    private static final Map<ManasSkillInstance,Lease> BITS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&Settings.scopedElementRelease&&!Settings.legacyNativeAdapters&&Pins.EXACT;}
    private static boolean pair(Mob a,Mob t,ServerLevel w){
        return a!=null&&t!=null&&t.level()==w&&a.level()==w&&!a.isBaby()&&!t.isBaby()&&!a.isPassenger()&&!a.isVehicle()
            &&a.distanceToSqr(t)<=256D&&a.hasLineOfSight(t)&&w.getNearestPlayer(a,32D)==null&&w.getNearestPlayer(t,32D)==null
            &&Combat.ordinaryMovementMob(a)&&Combat.ordinaryMovementMob(t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&ScopedNightmareSlotReactions.ordinary(a,t)&&!SpellcraftPriority.blocks(a)&&!StockCastOwnership.blocksAci(t);
    }
    private static boolean learned(Route r,Mob a,SkillStorage b,ManasSkillInstance i){
        return b!=null&&b.getOwner()==a&&SkillAPI.getSkillsFrom(a)==b&&r.exact(i)&&b.getSkill(r.id).orElse(null)==i
            &&i.getOwningStorage()==b&&i.getParentSkill()==null&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&i instanceof ScopedMeleeMitigation.BitWoven&&i.getModes()==1&&Double.isFinite(i.getMastery())&&i.getMastery()>=0
            &&i.getSkill() instanceof TensuraSkill s&&s.getAuraCost(a,i,0)==0D&&s.getMagiculeCost(a,i,0)==0D
            &&i.canInteractSkill(a)&&i.canBeToggled(a);
    }
    static void tick(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var live=ACTORS.get(a);
        if(live!=null){
            if(live.closing)return;
            if(!live.owns||live.foreign||!live.skill.isToggled()||!enabled()
                ||a.getTarget()!=live.opponent||live.opponent.getTarget()!=a||!a.isAlive()||!live.opponent.isAlive()
                ||(((w.getGameTime()+a.getId())&15L)==0&&(!pair(a,live.opponent,w)||!learned(live.route,a,live.book,live.skill))))close(live);
            return;
        }
        if(!enabled()||((w.getGameTime()+a.getId())&15L)!=0||!(a.getTarget() instanceof Mob t)||!pair(a,t,w))return;
        var b=SkillAPI.getSkillsFrom(a);if(b==null||!b.getHeldSkills().isEmpty())return;
        for(var r:ROUTES){var i=b.getSkill(r.id).orElse(null);if(i!=null&&i.isToggled())return;}
        for(var r:ROUTES){
            var i=b.getSkill(r.id).orElse(null);
            if(!learned(r,a,b,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0))continue;
            var f=new Lease(a,t,b,i,r);
            ACTORS.put(a,f);BITS.put(i,f);
            try{
                boolean accepted=ExtraToggles.change(a,b,i,true,()->{
                    if(f.foreign||!pair(a,t,w)||!learned(r,a,b,i)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
                    f.arm=1;return true;
                });
                if(!accepted||!f.owns||f.foreign||!i.isToggled())close(f);
            }catch(RuntimeException|LinkageError failure){close(f);throw failure;}
            return;
        }
    }
    private static void close(Lease f){
        if(f.closing)return;f.closing=true;
        try{
            if(!f.owns||f.foreign||!f.skill.isToggled())return;
            var request=Changeable.of(f.skill);
            boolean off=false;
            try{off=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(request,f.actor).isFalse()&&request.get()==f.skill;}
            finally{
                // Do not trap an ACI-owned bit after a race/config change or removal. All six exact
                // native OFF bodies inherit the no-op; never run a vetoed or foreign OFF callback.
                if(f.owns&&!f.foreign&&f.skill.isToggled()){
                    f.arm=2;f.skill.setToggled(false);
                    if(!f.foreign&&!f.skill.isToggled()&&off)f.skill.onToggleOff(f.actor);
                    if(f.book.getSkill(f.route.id).orElse(null)==f.skill)f.book.checkAndMarkDirty(f.skill);
                }
            }
        }finally{f.arm=0;ACTORS.remove(f.actor,f);BITS.remove(f.skill,f);}
    }
    static void bit(ManasSkillInstance i,boolean value,boolean setter,Runnable stock){
        var f=BITS.get(i);
        if(f==null){stock.run();return;}
        if(setter&&!f.foreign&&f.arm==(value?1:2)){
            f.arm=0;f.owns=value;stock.run();return;
        }
        f.foreign=true;f.owns=false;stock.run();
    }
    static boolean saveBit(ManasSkillInstance i,String key,boolean value){
        var f=BITS.get(i);
        return f!=null&&f.owns&&!f.foreign&&"Toggled".equals(key)?false:value;
    }
    static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread()&&event.getEntity() instanceof Mob a){
            var f=ACTORS.get(a);if(f!=null)close(f);
        }
    }
    static void stopped(ServerStoppedEvent event){
        for(var f:List.copyOf(ACTORS.values()))if(f.actor.level() instanceof ServerLevel w&&w.getServer()==event.getServer())close(f);
    }
    private NightmareElementRelease(){}
}
