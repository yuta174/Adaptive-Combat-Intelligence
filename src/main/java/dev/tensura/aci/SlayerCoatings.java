package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ArmsArt;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Scoped timed native melee overlays. Base melee and unmarked provider Arms stay unchanged. */
public enum SlayerCoatings implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final Set<String> IDS=Set.of("gravity_dragon_claw","gravity_god_heavy_hand",
        "light_god_radiant_fist","dark_god_nightfall_claws","holy_devil_fists","crystal_devil_gauntlets",
        "sand_devil_fang","wood_dragon_fist","space_devil_void_edge");
    private static final int DURATION=300;
    private static final double COST=6000;
    private static ArcaneSpell hazardSpell(ManasSkillInstance i){
        if(!Settings.scopedHazardCoatings||i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace()))return null;
        return switch(i.getSkillId().getPath()){
            case "nuclear_god_half_life" -> ArcaneSpell.NUCLEAR_GOD_HALF_LIFE;
            case "star_devil_fists" -> ArcaneSpell.STAR_DEVIL_FISTS;
            default -> null;
        };
    }
    static boolean hazard(ManasSkillInstance i){return hazardSpell(i)!=null;}
    static long chargeBit(ManasSkillInstance i){var s=hazardSpell(i);return s==null?Long.MIN_VALUE:SlayerForms.chargeBit(s);}
    static double fee(ManasSkillInstance i){return hazard(i)?COST:Double.NaN;}
    static boolean hazardAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        return hazard(i)&&live(a,t,i)&&!SlayerForms.armed(a)&&budget(a,i)&&ScopedSlayerHazards.pre(a,t,hazardSpell(i));
    }

    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Object,Lease> STATES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> PENDING=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel l;SlayerArts.Striker striker;
        boolean dispatch,entered,paying,paid,installed;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;l=(ServerLevel)a.level();}
    }
    private static final class Lease {
        final Frame f;final long start;boolean revoked;long lastContact=Long.MIN_VALUE,lastDamage=Long.MIN_VALUE;
        Lease(Frame f){this.f=f;start=f.l.getGameTime();}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return IDS;}
    static SlayerCoatings adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&(IDS.contains(id.getPath())&&Settings.scopedSlayerCoatings||hazard(i))
            &&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean shape(Mob a,ManasSkillInstance i){
        if(adapter(i)!=INPUT)return false;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();
            if(!i.getSkillId().equals(magic.spell().location())||!(SlayerForms.art(magic.spell()) instanceof ArmsArt c)||c.getClass()!=ArmsArt.class)return false;
            if(hazard(i)&&(magic.spell()!=hazardSpell(i)||magic.getCastingTime(i,a)!=1||magic.getAuraCost(a,i,0)!=0D
                ||!VerifiedLanes.pinnedCore()||!ScopedSlayerHazards.configured(magic.spell())
                ||!SlayerHazards.school(magic.spell().element())))return false;
            return c.magiculeCost==COST&&c.cooldown==25&&c.durationSeconds==15&&c.bonusDamage==40&&c.bonusShare==.3
                &&c.effectSeconds==3&&magic.getMagiculeCost(a,i,0)==COST&&magic.getDefaultCastTime()==0
                &&magic.getCastingTime(i,a)>=0&&magic.getCastingTime(i,a)<=1
                &&SchoolSlayerArts.canStart(a,magic.spell())&&SchoolSlayerArts.cooldown(magic.spell())==25;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||hazard(i)&&(StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci((Mob)t)
                ||l.getNearestPlayer(a,48)!=null||l.getNearestPlayer(t,48)!=null||i.isSubInstance()||a.isPassenger()||a.isVehicle()
                ||NativeOrigins.changing((Mob)t)||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)
                ||SlayerArts.toggled(a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS))
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||a.isInWaterOrBubble()||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>36
            ||Math.abs(a.getY()-t.getY())>1.2||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||!shape(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var state=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return state!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(state.getMagicule())
            &&state.getMagicule()>=COST+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(hazard(i))return hazardAuthority(a,a.getTarget(),i)&&ScopedGoldDevilCharge.ready(a,i);
        return Settings.scopedSlayerCoatings&&live(a,a.getTarget(),i)&&!SlayerForms.armed(a)&&budget(a,i);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        return t==a.getTarget()&&candidate(a,i)&&DragonDashes.floorPose(a)&&DragonDashes.floorPose(t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 90;}
    public double range(Mob a,ManasSkillInstance i){return 6;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Frame(a,foe,i,key);ACTIVE.set(f);
        try{
            if(hazard(i))return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&f.paid&&f.installed&&i.getCoolDown(0)==25;
            stock.run();return f.paid&&f.installed;
        }
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean ready(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return live(f.a,f.t,f.i)&&!SlayerForms.armed(f.a)&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    public static boolean scoped(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!ready(f)||!budget(f.a,f.i))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||!f.dispatch||f.i!=i||mode!=0||f.paying||f.paid||!ready(f)||!budget(f.a,f.i))return true;
        f.paying=true;
        try{
            if(!hazard(i)){boolean failed=stock.getAsBoolean();f.paid=!failed;return failed;}
            if(!ScopedGoldDevilCharge.released(a)||!hazardAuthority(f.a,f.t,i))return true;
            var ep=TensuraStorages.getExistenceFrom(a);
            if(ep==null||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule()))return true;
            double mp=ep.getMagicule(),ap=ep.getAura();
            f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1.e-5&&ap==ep.getAura();
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||f.i!=k.instance()||f.i.getSkill()!=k.magic()||k.mode()!=0
            ||!f.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!ready(f))return false;
        f.striker=k;
        return hazard(f.i)
            ?ScopedSlayerHazards.cast(k,f.a,f.t,DURATION,()->stock.getAsBoolean()&&f.installed)
            :stock.getAsBoolean()&&f.installed;
    }
    public static Object install(SlayerArts.Striker k,Object id,Object record,int duration,Supplier<Object> stock){
        var f=ACTIVE.get();boolean ours=f!=null&&f.a==k.caster();
        if(ours&&(!f.paid||f.striker!=k||f.installed||!f.a.getUUID().equals(id)||duration!=DURATION
                ||!record.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SlayerForms$Arms"))
                ||!ready(f)||hazard(f.i)&&!ScopedSlayerHazards.owns(k,f.a,f.t)))throw new Declined();
        Object old=stock.get();var prior=STATES.get(old);
        if(prior!=null)prior.revoked=true;
        if(ours){
            var lease=new Lease(f);STATES.put(record,lease);PENDING.put(k,lease);f.installed=true;
        }
        return old;
    }
    private static boolean valid(Lease p){
        Frame f=p.f;long age=f.l.getGameTime()-p.start;
        return !p.revoked&&f.a.level()==f.l&&age>=0&&age<=DURATION&&SlayerForms.armed(f.a)&&live(f.a,f.t,f.i)
            &&(!hazard(f.i)||ScopedSlayerHazards.owns(f.striker,f.a,f.t));
    }
    public static boolean melee(LivingEntity a,LivingEntity t,Object record){
        var p=STATES.get(record);if(p==null)return true;
        if(p.f.a!=a||p.f.t!=t||!valid(p))return false;
        long tick=p.f.l.getGameTime();
        if(tick<=p.lastContact)return false;
        p.lastContact=tick;return true;
    }
    public static boolean pending(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var p=PENDING.get(k);if(p==null)return stock.getAsBoolean();
        if(p.f.t!=t||p.lastContact==Long.MIN_VALUE||p.lastDamage>=p.lastContact||!valid(p)
            ||p.f.l.getGameTime()-p.lastContact>1)return false;
        p.lastDamage=p.lastContact;
        return hazard(p.f.i)?ScopedSlayerHazards.pendingHit(k,t,stock):stock.getAsBoolean();
    }
    public static boolean contact(SlayerArts.Striker k,LivingEntity t,float raw){
        var p=PENDING.get(k);
        return p==null||!hazard(p.f.i)||p.f.striker==k&&p.f.t==t&&p.lastContact==p.f.l.getGameTime()
            &&Float.isFinite(raw)&&raw>0F&&valid(p);
    }
    public static void sweep(Map<?,?> nativeCoats,MinecraftServer server){
        if(STATES.isEmpty()&&PENDING.isEmpty()||!server.isSameThread())return;
        var it=STATES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var p=e.getValue();var f=p.f;
            if(f.l.getServer()!=server)continue;
            Object real=nativeCoats.get(f.a.getUUID());
            if(real!=e.getKey()||!valid(p)){
                p.revoked=true;
                if(real==e.getKey())nativeCoats.remove(f.a.getUUID());
                it.remove();
            }
        }
        PENDING.entrySet().removeIf(e->e.getValue().f.l.getServer()==server
            &&(e.getValue().revoked||e.getValue().f.l.getGameTime()-e.getValue().start>DURATION)
            &&e.getValue().f.l.getGameTime()-Math.max(e.getValue().start,e.getValue().lastContact)>2);
    }
    public static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||STATES.isEmpty()||!(event.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:STATES.values()){
            var f=p.f;
            if(event.getEntity()==f.a&&event.getNewAboutToBeSetTarget()!=f.t||event.getEntity()==f.t&&event.getNewAboutToBeSetTarget()!=f.a)p.revoked=true;
        }
    }
    public static void leave(EntityLeaveLevelEvent event){
        if(STATES.isEmpty()||!(event.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:STATES.values())if(p.f.a==event.getEntity()||p.f.t==event.getEntity())p.revoked=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        STATES.entrySet().removeIf(e->e.getValue().f.l.getServer()==event.getServer());
        PENDING.entrySet().removeIf(e->e.getValue().f.l.getServer()==event.getServer());
    }
}
