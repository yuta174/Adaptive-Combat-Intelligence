package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import io.github.manasmods.tensura.entity.magic.beam.BloodRayProjectile;
import io.github.manasmods.tensura.entity.magic.beam.DarknessCannonProjectile;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native BeamProjectile start with measured native billing, fixed original-foe corridor and one burst. */
public enum ScopedCoreBeams implements AciApi.Adapter {
    DARK("darkness_cannon","io.github.manasmods.tensura.ability.magic.spiritual.darkness.DarknessCannonMagic",0,1,80,35000,20,250,1F),
    BLOOD("blood_mist","io.github.manasmods.tensura.ability.skill.intrinsic.BloodMistSkill",1,2,0,10000,40,50,.2F);
    public static final String DARK_TYPE="io.github.manasmods.tensura.ability.magic.spiritual.darkness.DarknessCannonMagic";
    public static final String BLOOD_TYPE="io.github.manasmods.tensura.ability.skill.intrinsic.BloodMistSkill";
    private static final String MARK="tensura_aci_native_core_beam";
    private final ResourceLocation id;
    private final String type;
    private final int mode,modes,tick,mp,reach,strength;
    private final float width;
    ScopedCoreBeams(String path,String type,int mode,int modes,int tick,int mp,int reach,int strength,float width){
        this.id=ResourceLocation.parse("tensura:"+path);this.type=type;this.mode=mode;this.modes=modes;
        this.tick=tick;this.mp=mp;this.reach=reach;this.strength=strength;this.width=width;
    }
    private record Scope(WeakReference<Mob> a,WeakReference<Mob> foe,WeakReference<ManasSkillInstance> i,
                         ScopedCoreBeams r,ServerLevel world,long start,Vec3 pos,float yaw,float pitch) {}
    private static final class Lease{
        final Scope scope;boolean revoked,armed,opened;
        Lease(Scope s){scope=s;}
    }
    private static final class Start{
        final Mob a,t;final ManasSkillInstance i;final ScopedCoreBeams r;final int key,clock;
        boolean factory,paid,basePaid,hpPaid,revoked;
        BeamProjectile body;Lease lease;
        Start(ScopedCoreBeams r,Mob a,Mob t,ManasSkillInstance i,int key,int ticks){this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;clock=ticks;}
    }
    private static final class Rejected extends RuntimeException { Rejected(){super(null,null,false,false);} }
    private static final ThreadLocal<Start> IN=new ThreadLocal<>();
    private static final ThreadLocal<BeamProjectile> IMPACT=new ThreadLocal<>();
    private static final WeakHashMap<BeamProjectile,Lease> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    public static ScopedCoreBeams adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.scopedCoreBeams||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!VerifiedLanes.resistanceProfile()||!(i.getSkill() instanceof TensuraSkill))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName())&&r.modes==i.getModes())return r;
        return null;
    }
    private boolean nativeRequirements(Mob a,ManasSkillInstance i){
        var s=(TensuraSkill)i.getSkill();
        if(s.getAuraCost(a,i,mode)!=0||s.getMagiculeCost(a,i,mode)!=mp)return false;
        if(this==DARK){
            var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).DarknessCannon;
            if(!(s instanceof SpiritualMagic sp))return false;
            var spiritual=TensuraStorages.getSpiritFrom(a);
            var grade=spiritual==null?null:spiritual.getSpiritLevel(sp.getElemental());
            return grade!=null&&grade.compareTo(sp.getLevel())>=0&&sp.getCastingTime(i,a)==tick&&c.castTime==tick
                &&c.castTimeMastered==40&&c.magiculeCost==mp&&c.damage==strength&&c.range==reach
                &&c.witherDuration==600&&c.hungerDuration==600&&c.insanityDuration==200&&c.witherLevel==2&&c.hungerLevel==2&&c.durabilityBreak==1000;
        }
        var c=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).BloodMist;
        var state=TensuraStorages.getExistenceFrom(a);double ep=EnergyHelper.getMaxEP(a);
        // Provider checks this prerequisite in native nextMode, not again onHeld.
        return state!=null&&!state.isSpiritualForm()&&Double.isFinite(ep)&&ep>=c.rayAcquirement
            &&s.getModeId(i,mode).equals("blood_mist.ray")&&c.rayAcquirement==500000&&c.rayMagiculeCost==mp
            &&c.rayDamage==strength&&c.rayRange==reach&&c.rayHPCost==10;
    }
    private static boolean live(ScopedCoreBeams r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||a==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||!a.canAttack(t)||!t.canAttack(a)||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.isInLiquid()||t.isInLiquid()||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<4*4||a.distanceToSqr(t)>(r.reach-2)*(r.reach-2)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!r.nativeRequirements(a,i))return false;
        var skills=SkillAPI.getSkillsFrom(a);
        return skills!=null&&skills.getSkill(r.id).orElse(null)==i;
    }
    private static boolean emptyBody(ManasSkillInstance i){
        return i.getTag()==null||i.getTag().getInt("BeamID")==0;
    }
    private static boolean budget(Mob a,int due){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=due+Math.max(1,max*.1)&&x.getAura()>=0;
    }
    private static boolean hasDirect(ScopedCoreBeams r,Mob a,Mob t,Vec3 origin,Vec3 end){
        var w=(ServerLevel)a.level();var point=t.getBoundingBox().inflate(r.width*.10).clip(origin,end);
        return point.isPresent()&&DirectVoiceCannon.loaded(w,origin,end)&&DirectVoiceCannon.clear(w,a,origin,point.get());
    }
    public static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i)||!emptyBody(i)||i.onCoolDown(r.mode)
            ||!i.canActivateSkill(a,r.mode)||a.level().getGameTime()<NEXT.getOrDefault(a,0L)
            ||r==DARK&&t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INSANITY))
            ||r==BLOOD&&(a.hasInfiniteMaterials()||a.getHealth()<=21)||!budget(a,r==BLOOD?2*r.mp:r.mp))return false;
        Vec3 p=a.getEyePosition();return hasDirect(r,a,t,p,p.add(t.getBoundingBox().getCenter().subtract(p).normalize().scale(r.reach)));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return mode;}
    public double priority(){return 65;}
    public double range(Mob a,ManasSkillInstance i){return reach-2;}
    public int castTicks(Mob a,ManasSkillInstance i){return Math.max(1,tick);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t==null||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    private static boolean active(Start f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),f.r.mode)
            &&live(f.r,f.a,f.t,f.i)&&emptyBody(f.i)&&!f.i.onCoolDown(f.r.mode)&&f.i.canActivateSkill(f.a,f.r.mode);
    }
    static boolean hold(ScopedCoreBeams r,Mob a,LivingEntity target,ManasSkillInstance i,int key,int clock,BooleanSupplier original){
        if(IN.get()!=null||!(target instanceof Mob t)||adapter(i)!=r||!aim(a,t,i)||clock<0||clock>r.tick)return false;
        var f=new Start(r,a,t,i,key,clock);if(!active(f))return false;IN.set(f);
        try{
            boolean keep=original.getAsBoolean();
            if(f.lease!=null){
                if(!keep||f.revoked||!live(r,a,t,i)||f.body.isRemoved())f.lease.revoked=true;
                else f.lease.armed=true;
            }
            return clock<r.tick&&keep;
        }catch(Rejected scopedStop){return false;}
        finally{
            if(f.body!=null&&i.getTag()!=null&&i.getTag().getInt("BeamID")==f.body.getId()){
                i.getTag().remove("BeamID");i.markDirty();
            }
            if(f.lease!=null&&!f.lease.armed)f.body.discard();
            IN.remove();
        }
    }
    public static boolean begin(LivingEntity a,ManasSkillInstance i,int mode,int clock){
        var f=IN.get();if(f==null||f.a!=a)return true;
        if(f.i!=i||f.r.mode!=mode||f.clock!=clock||clock!=f.r.tick||f.factory||!active(f)||!budget(f.a,f.r.mp)
            ||f.r==BLOOD&&(!f.basePaid||!f.hpPaid))return false;
        f.factory=true;return true;
    }
    private static boolean nativeMp(Start f,double cost,BooleanSupplier original){
        var e=TensuraStorages.getExistenceFrom(f.a);
        if(e==null)return false;
        double a=e.getAura(),m=e.getMagicule();
        return !original.getAsBoolean()&&Math.abs(m-e.getMagicule()-cost)<=1.e-6&&e.getAura()==a;
    }
    public static boolean firstBloodFee(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=IN.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.r!=BLOOD||f.i!=i||mode!=1||f.clock!=0||f.basePaid||f.factory||!active(f)||!budget(f.a,2*f.r.mp))return true;
        NEXT.put(f.a,f.a.level().getGameTime()+120);
        f.basePaid=nativeMp(f,f.r.mp,original);
        return !f.basePaid;
    }
    public static boolean bloodHealth(LivingEntity a,DamageSource src,float amount,BooleanSupplier original){
        var f=IN.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.r!=BLOOD||!f.basePaid||f.hpPaid||f.factory||amount!=10||!src.is(TensuraDamageTypes.BLOOD_DRAIN)
            ||a.getHealth()<=21||!active(f))return false;
        float before=a.getHealth();
        f.hpPaid=original.getAsBoolean()&&before-a.getHealth()==10&&a.isAlive();
        return f.hpPaid;
    }
    public static boolean bodyDebit(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var f=IN.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!f.factory||f.paid||ap!=0||mp!=f.r.mp||!active(f)||!budget(f.a,f.r.mp))return true;
        NEXT.put(f.a,f.a.level().getGameTime()+(f.r==DARK?240:120));
        f.paid=nativeMp(f,mp,original);return !f.paid;
    }
    public static boolean activeFor(LivingEntity a){var f=IN.get();return f!=null&&f.a==a;}
    private static boolean payload(ScopedCoreBeams r,BeamProjectile b){
        var i=b.getSkill();
        return i!=null&&r.id.equals(i.getSkillId())&&b.getMode()==r.mode&&b.getLife()==21&&b.getRange()==r.reach
            &&b.getDamage()==r.strength&&b.getSize()==r.width&&b.getSecondaryDamage()==0&&b.getExplosionRadius()==0
            &&b.getMpCost()==r.mp&&b.getApCost()==0&&b.getBurnTicks()==0&&(r==DARK?b.getClass()==DarknessCannonProjectile.class:b.getClass()==BloodRayProjectile.class);
    }
    private static boolean ray(ScopedCoreBeams r,Mob a,Mob t,BeamProjectile b){
        var start=b.position();double c=Math.cos(b.getPitch());
        var end=start.add(new Vec3(Math.cos(b.getYaw())*c,Math.sin(b.getPitch()),Math.sin(b.getYaw())*c).scale(b.getRange()));
        return hasDirect(r,a,t,start,end);
    }
    public static boolean body(Level w,Entity e,BooleanSupplier original){
        var f=IN.get();if(f==null||!(e instanceof BeamProjectile b)||b.getOwner()!=f.a)return original.getAsBoolean();
        if(!f.paid||f.body!=null||w!=f.a.level()||!payload(f.r,b)||!active(f)||!ray(f.r,f.a,f.t,b))throw new Rejected();
        b.setFollowingOwner(false);
        b.getPersistentData().putBoolean(MARK,true);
        f.body=b;
        f.lease=new Lease(new Scope(new WeakReference<>(f.a),new WeakReference<>(f.t),new WeakReference<>(f.i),f.r,
            (ServerLevel)w,w.getGameTime(),b.position(),b.getYaw(),b.getPitch()));
        BODIES.put(b,f.lease);
        boolean ok=false;
        try{
            ok=original.getAsBoolean()&&((ServerLevel)w).getEntity(b.getUUID())==b&&!b.isRemoved()&&!f.revoked;
            if(!ok)throw new Rejected(); // Native factory ignores a false add result before writing BeamID.
            return true;
        }
        finally{if(!ok){f.lease.revoked=true;BODIES.remove(b);b.discard();}}
    }
    public static boolean marked(Entity b){return b instanceof BeamProjectile&&b.level() instanceof ServerLevel&&b.getPersistentData().getBoolean(MARK);}
    public static boolean valid(Entity body){
        if(!marked(body))return true;
        var b=(BeamProjectile)body;var l=BODIES.get(b);if(l==null||!l.armed||l.revoked||b.isRemoved())return false;
        var s=l.scope;var a=s.a.get();var t=s.foe.get();var i=s.i.get();
        return b.level()==s.world&&s.world.getGameTime()-s.start<4&&s.world.getEntity(b.getUUID())==b&&b.getOwner()==a
            &&!b.isFollowingOwner()&&payload(s.r,b)&&b.position().equals(s.pos)&&b.getYaw()==s.yaw&&b.getPitch()==s.pitch
            &&live(s.r,a,t,i)&&ray(s.r,a,t,b);
    }
    public static boolean allow(Entity b,Entity t){
        if(!marked(b))return true;
        var l=BODIES.get((BeamProjectile)b);
        return l!=null&&t==l.scope.foe.get()&&(!l.opened||IMPACT.get()==b)&&valid(b);
    }
    public static boolean contact(BeamProjectile b,Entity t,BooleanSupplier original){
        if(!marked(b))return original.getAsBoolean();
        if(IMPACT.get()!=null||!allow(b,t))return false;
        var l=BODIES.get(b);l.opened=true;IMPACT.set(b);
        try{return original.getAsBoolean();}
        finally{IMPACT.remove();l.revoked=true;}
    }
    static void target(LivingChangeTargetEvent event){
        if(event.isCanceled())return;
        var f=IN.get();
        if(f!=null&&(event.getEntity()==f.a&&event.getNewAboutToBeSetTarget()!=f.t
            ||event.getEntity()==f.t&&event.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        for(var l:BODIES.values()){
            var a=l.scope.a.get();var t=l.scope.foe.get();
            if(event.getEntity()==a&&event.getNewAboutToBeSetTarget()!=t||event.getEntity()==t&&event.getNewAboutToBeSetTarget()!=a)l.revoked=true;
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        var x=e.getEntity();var f=IN.get();
        if(f!=null&&(x==f.a||x==f.t))f.revoked=true;
        if(x instanceof BeamProjectile b)BODIES.remove(b);
        else for(var l:BODIES.values())if(x==l.scope.a.get()||x==l.scope.foe.get())l.revoked=true;
    }
}
