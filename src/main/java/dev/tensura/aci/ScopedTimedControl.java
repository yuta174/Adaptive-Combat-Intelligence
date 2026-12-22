package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Draft only: the provider's own targeted timed debuff, transaction and native persistence. */
public enum ScopedTimedControl implements AciApi.Adapter {
    PRISON("tensura:infinity_prison", "io.github.manasmods.tensura.ability.skill.unique.InfinityPrisonSkill",2,26),
    SLEEP("trnightmare:belphegor", "com.github.hvnbael.trnightmare.ability.skill.ultimate.BelphegorSkill",4,12),
    OATH("trnightmare:uriel_lord_of_oath","com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfOathSkill",3,12),
    VOW("trnightmare:uriel_lord_of_vow","com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfVowSkill",4,16);
    public interface Hook {}
    public static final String PRISON_CLASS="io.github.manasmods.tensura.ability.skill.unique.InfinityPrisonSkill";
    public static final String SLEEP_CLASS="com.github.hvnbael.trnightmare.ability.skill.ultimate.BelphegorSkill";
    public static final String OATH_CLASS="com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfOathSkill";
    public static final String VOW_CLASS="com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfVowSkill";
    private static final ClassValue<Optional<Method>> OATH_VOW_CONFIG=new ClassValue<>(){
        protected Optional<Method> computeValue(Class<?> type){
            if(!Trust.NIGHT||!type.getName().equals(OATH_CLASS)&&!type.getName().equals(VOW_CLASS))return Optional.empty();
            try{var cfg=type.getDeclaredMethod("cfg");return cfg.trySetAccessible()?Optional.of(cfg):Optional.empty();}
            catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return Optional.empty();}
        }
    };
    private static final String TAG="tensura_aci_scoped_timed_control_v1";
    private static final String ABI="com.github.hvnbael.trnightmare.ability.skill.ultimate.BelphegorHelper";
    final ResourceLocation id;final String impl;final int modes;final double range;
    ScopedTimedControl(String id,String impl,int modes,double range){
        this.id=ResourceLocation.parse(id);this.impl=impl;this.modes=modes;this.range=range;
    }
    private static final class Trust {
        static final boolean NIGHT=pinNight();
        static boolean pinNight(){
            try {return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private record SleepNative(Method count,Method config){}
    private static final ClassValue<Optional<SleepNative>> SLEEP_NATIVE=new ClassValue<>(){
        protected Optional<SleepNative> computeValue(Class<?> c){
            if(!SLEEP_CLASS.equals(c.getName())||!Trust.NIGHT)return Optional.empty();
            try{
                var cfg=c.getDeclaredMethod("cfg");var helper=Class.forName(ABI,false,c.getClassLoader());
                var count=helper.getDeclaredMethod("countFallenCatastropheConditions",LivingEntity.class,LivingEntity.class);
                return cfg.trySetAccessible()&&count.trySetAccessible()?Optional.of(new SleepNative(count,cfg)):Optional.empty();
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return Optional.empty();}
        }
    };
    private record Quote(double cost,int duration,int cooldown,int amplifier){}
    private record Lease(Mob actor,Mob foe,ManasSkillInstance skill,ScopedTimedControl lane,Holder<MobEffect> kind,MobEffectInstance effect,UUID token,long until){}
    private static final Map<MobEffectInstance,Lease> LEASES=new IdentityHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame{
        final ScopedTimedControl lane;final Mob actor,foe;final ManasSkillInstance skill;final int key;
        final Quote quote;final ServerLevel world; final long tick;
        boolean entered,aimed,attempted,paid,supplied;
        final Map<Holder<MobEffect>,MobEffectInstance> applied=new LinkedHashMap<>();
        MobEffectInstance effect; UUID token;
        Frame(ScopedTimedControl lane,Mob a,Mob b,ManasSkillInstance i,int key,Quote quote){
            this.lane=lane;actor=a;foe=b;skill=i;this.key=key;this.quote=quote;world=(ServerLevel)a.level();tick=world.getGameTime();
        }
    }
    private boolean uriel(){return this==OATH||this==VOW;}
    private Holder<MobEffect> effect(){return TensuraMobEffects.getReference(this==SLEEP?TensuraMobEffects.DROWSINESS:TensuraMobEffects.INFINITE_IMPRISONMENT);}
    private static Holder<MobEffect> interference(){return TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE);}
    private static Holder<MobEffect> antiSkill(){return TensuraMobEffects.getReference(TensuraMobEffects.ANTI_SKILL);}
    private List<Holder<MobEffect>> wants(){
        if(this==VOW)return List.of(effect(),interference(),antiSkill());
        if(this==OATH)return List.of(effect(),interference());
        return List.of(effect());
    }
    private boolean open(Mob t){
        if(wants().stream().anyMatch(t::hasEffect))return false;
        if(this==SLEEP||!Trust.NIGHT)return true;
        var bag=SkillAPI.getSkillsFrom(t);
        return bag!=null&&bag.getSkill(OATH.id).isEmpty()&&bag.getSkill(VOW.id).isEmpty();
    }
    private static boolean enabled(ScopedTimedControl l){
        return Settings.scopedTimedControl&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&(l==PRISON||Trust.NIGHT);
    }
    static ScopedTimedControl adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Hook))return null;
        for(var l:values())if(l.id.equals(i.getSkillId())&&l.impl.equals(i.getSkill().getClass().getName())&&l.modes==i.getModes()&&enabled(l))return l;
        return null;
    }
    private static boolean live(ScopedTimedControl l,Mob a,Mob t,ManasSkillInstance i,boolean fresh){
        if(adapter(i)!=l||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t
            ||fresh&&t.getTarget()!=a||!fresh&&t.getTarget()!=null&&t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>l.range*l.range||!a.hasLineOfSight(t)
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||NativeOrigins.changing(a)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())
            ||!i.canInteractSkill(a))return false;
        if(fresh&&!w.hasChunksAt(BlockPos.containing(a.getEyePosition().subtract(l.range+5,2,l.range+5)),
                BlockPos.containing(a.getEyePosition().add(l.range+5,2,l.range+5))))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(l.id).orElse(null)==i;
    }
    private static boolean exact(Number n,double d){return n!=null&&n.doubleValue()==d;}
    private Quote quote(Mob a,Mob t,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill k)||k.getAuraCost(a,i,0)!=0D||i.isMastered(a))return null;
        try{
            if(this==PRISON){
                var c=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class).InfinityPrison;
                double max=EnergyHelper.getMaxMagicule(t);
                return c!=null&&c.magiculeCostImprison==50000D&&c.magiculeCostImprisonTarget==.5&&c.imprisonRange==30D
                    &&c.imprisonDuration==6000&&c.cooldownImprison==20&&k.getMagiculeCost(a,i,0)==50000D&&Double.isFinite(max)&&max>=0&&max<=1_000_000
                    ?new Quote(50000+.5*max,6000,20,0):null;
            }
            if(uriel()){
                var reader=OATH_VOW_CONFIG.get(i.getSkill().getClass()).orElse(null);if(reader==null)return null;
                var c=reader.invoke(i.getSkill());if(c==null)return null;
                String[] keys={"imprisonCost","imprisonDuration","imprisonCooldown"};
                double[] values=this==OATH?new double[]{45000,300,10}:new double[]{50000,600,15};
                for(int j=0;j<keys.length;j++){
                    var v=c.getClass().getField(keys[j]).get(c);if(!(v instanceof Number x)||!exact(x,values[j]))return null;
                }
                if(this==VOW&&(!(c.getClass().getField("imprisonRange").get(c) instanceof Number x)||!exact(x,range)))return null;
                return new Quote(values[0],(int)values[1]*20,(int)values[2],0);
            }
            var m=SLEEP_NATIVE.get(i.getSkill().getClass()).orElse(null);
            if(m==null||k.getMagiculeCost(a,i,0)!=50000D||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.REST)))return null;
            var c=m.config.invoke(null);if(c==null)return null;
            String[] keys={"fallenCatastropheRange","magiculeCostFallenCatastrophe","fallenCatastropheCooldown","fallenCatastropheDrowsinessDuration"};
            double[] values={12,50000,10,200};
            for(int j=0;j<keys.length;j++){
                var v=c.getClass().getField(keys[j]).get(c);if(!(v instanceof Number x)||!exact(x,values[j]))return null;
            }
            var x=m.count.invoke(null,a,t);if(!(x instanceof Integer count)||count<0||count>2)return null;
            return new Quote(50000,200,10,count==2?3:2);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean funded(Mob a,Quote q){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return q!=null&&ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
          &&ep.getMagicule()>=q.cost+Math.max(1,max*.1);
    }
    private boolean ray(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();double length=this==PRISON?30:range;
        var end=eye.add(a.getViewVector(1f).scale(length));var box=new AABB(eye,end).inflate(2);
        if(!w.getWorldBorder().isWithinBounds(box)||!w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ)))return false;
        return this!=SLEEP?ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,length,.75,false,true,false)==t
            :ObjectSelectionHelper.getTargetingEntity(a,length,false)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var l=adapter(i);if(!(a.getTarget() instanceof Mob t))return false;
        return l!=null&&live(l,a,t,i,true)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&l.open(t)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&funded(a,l.quote(a,t,i));
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public boolean pressed(){return true;}
    @Override public double priority(){return 75;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return range;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double n){
        var q=t instanceof Mob b?quote(a,b,i):null;return q==null?Double.POSITIVE_INFINITY:q.cost;
    }
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob b)||!candidate(a,i)||a.getTarget()!=t)return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());
        return adapter(i).ray(a,b);
    }
    private static boolean slot(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.actor);
        return b!=null&&b.isAbilityInActivePreset(f.key,f.skill.getSkill(),0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        var l=adapter(i);
        if(ACTIVE.get()!=null||l==null||!(t instanceof Mob b)||a.getTarget()!=t||!candidate(a,i)||!l.ray(a,b))return false;
        var q=l.quote(a,b,i);if(q==null)return false;
        var f=new Frame(l,a,b,i,key,q);if(!slot(f))return false;
        NEXT.put(a,f.tick+40);ACTIVE.set(f);
        boolean accepted=false;
        try{
            boolean did=nativePress.getAsBoolean();
            accepted=did&&f.paid&&f.applied.size()==l.wants().size()
                &&f.applied.entrySet().stream().allMatch(e->b.getEffect(e.getKey())==e.getValue()&&authority(e.getValue(),b))
                &&i.getCoolDown(0)==q.cooldown;
            return accepted;
        }finally{try{if(!accepted)discardApplied(f);}finally{ACTIVE.remove();}}
    }
    private static void discardApplied(Frame f){for(var entry:f.applied.entrySet())clear(f.foe,entry.getKey(),entry.getValue());}
    private static Frame frame(LivingEntity e){var f=ACTIVE.get();return f!=null&&f.actor==e?f:null;}
    private static boolean guard(Frame f){return f.world.getGameTime()==f.tick&&live(f.lane,f.actor,f.foe,f.skill,true)&&slot(f);}
    private static boolean offer(Frame f){
        var now=f.lane.quote(f.actor,f.foe,f.skill);
        return guard(f)&&f.lane.open(f.foe)&&f.quote.equals(now)&&f.lane.ray(f.actor,f.foe);
    }
    public static boolean enter(LivingEntity e,ManasSkillInstance i,int key,int mode,ScopedTimedControl l){
        var f=frame(e);if(f==null||i!=f.skill)return true;
        if(f.entered||f.lane!=l||key!=f.key||mode!=0||!offer(f))return false;
        f.entered=true;return true;
    }
    public static <T extends Entity>T aimed(LivingEntity e,T selected){
        var f=frame(e);if(f==null)return selected;
        if(!f.entered||f.aimed||selected!=f.foe||!offer(f))return null;
        f.aimed=true;return selected;
    }
    public static boolean debit(LivingEntity e,ManasSkillInstance i,int mode,double ap,double mp,BooleanSupplier nativePay){
        var f=frame(e);if(f==null)return nativePay.getAsBoolean();
        if(!f.entered||f.attempted||mode!=0||i!=f.skill||ap!=0D||mp!=f.quote.cost
          ||f.lane==PRISON&&!f.aimed||!offer(f)||!funded(f.actor,f.quote))return true;
        var ep=TensuraStorages.getExistenceFrom(e);double before=ep.getMagicule(),aura=ep.getAura();
        f.attempted=true;
        if(nativePay.getAsBoolean())return true;
        f.paid=guard(f)&&ep==TensuraStorages.getExistenceFrom(e)&&ep.getAura()==aura&&Math.abs(before-ep.getMagicule()-mp)<1e-6;
        return !f.paid;
    }
    public static boolean urielDebit(LivingEntity actor,Entity receiver,double mp,boolean force,
            EnergyHelper.DrainType drain,EnergyHelper.GainType gain,ManasSkillInstance i,BooleanSupplier original){
        var f=frame(actor);if(f==null)return original.getAsBoolean();
        if(!f.lane.uriel()||!f.entered||!f.aimed||f.attempted||i!=f.skill||receiver!=null||force
            ||drain!=EnergyHelper.DrainType.MAGICULE||gain!=EnergyHelper.GainType.NONE
            ||mp!=f.quote.cost||!offer(f)||!funded(f.actor,f.quote))return false;
        var ep=TensuraStorages.getExistenceFrom(actor);double before=ep.getMagicule(),aura=ep.getAura();
        f.attempted=true;
        if(!original.getAsBoolean())return false;
        f.paid=guard(f)&&ep==TensuraStorages.getExistenceFrom(actor)&&ep.getAura()==aura&&Math.abs(before-ep.getMagicule()-mp)<1e-6;
        return f.paid;
    }
    public static boolean passRemove(LivingEntity target,Holder<MobEffect> type){
        var f=ACTIVE.get();return f==null||f.lane!=PRISON||!type.equals(f.lane.effect());
    }
    public static boolean timePassOnly(LivingEntity actor,ManasSkillInstance i){
        var f=frame(actor);return f==null||f.skill!=i;
    }
    public static boolean allowLethalFallback(LivingEntity e){return frame(e)==null;}
    public static void markHurt(LivingEntity target,Entity source,Runnable original){
        var f=ACTIVE.get();if(f==null||source!=f.actor){original.run();return;}
        var primary=f.applied.get(f.lane.effect());
        if(primary!=null&&target==f.foe&&primary==target.getEffect(f.lane.effect())&&authority(primary,target))original.run();
    }
    public static boolean apply(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int mode,BooleanSupplier nativeEffect){
        if(!(a instanceof LivingEntity caster))return nativeEffect.getAsBoolean();
        var f=frame(caster);if(f==null||k!=f.skill.getSkill())return nativeEffect.getAsBoolean();
        var kinds=f.lane.wants();int index=f.applied.size();
        if(!f.aimed||!f.paid||f.effect!=null||!guard(f)||t!=f.foe||mode!=0||index>=kinds.size()
            ||f.applied.entrySet().stream().anyMatch(x->t.getEffect(x.getKey())!=x.getValue()||!authority(x.getValue(),t)))return false;
        var kind=kinds.get(index);
        if(!e.is(kind)||e.getAmplifier()!=f.quote.amplifier||e.getDuration()!=f.quote.duration||t.hasEffect(kind))return false;
        if(f.lane==SLEEP&&!f.quote.equals(f.lane.quote(f.actor,f.foe,f.skill)))return false;
        f.effect=e;f.token=UUID.randomUUID();f.supplied=false;
        try{
            if(!nativeEffect.getAsBoolean()||!f.supplied||t.getEffect(kind)!=e)return false;
            if(!guard(f)){clear(t,kind,e);return false;}
            LEASES.put(e,new Lease(f.actor,f.foe,f.skill,f.lane,kind,e,f.token,f.tick+f.quote.duration+1L));
            f.applied.put(kind,e);return true;
        }finally{f.effect=null;f.token=null;f.supplied=false;}
    }
    private static TensuraMobEffectInstance meta(MobEffectInstance e){return (TensuraMobEffectInstance)(Object)e;}
    private static CompoundTag data(MobEffectInstance e){
        if(e==null)return null;var d=meta(e).tensura$getTag();
        return d!=null&&d.contains(TAG,Tag.TAG_COMPOUND)?d.getCompound(TAG):null;
    }
    public static boolean nativeInstall(LivingEntity t,MobEffectInstance e,UUID source,ManasSkill k,int mode){
        var f=ACTIVE.get();if(f==null||f.effect!=e)return true;
        var nativeSlot=meta(e).tensura$getSourceAbility();
        if(f.supplied||source==null||!f.actor.getUUID().equals(source)||t!=f.foe||k!=f.skill.getSkill()||mode!=0
            ||!source.equals(meta(e).tensura$getSource())||nativeSlot==null||nativeSlot.getSkill()!=k||nativeSlot.getMode()!=0
            ||!guard(f)||t.hasEffect(e.getEffect()))return false;
        var d=new CompoundTag();d.putUUID("token",f.token);d.putUUID("caster",source);d.putUUID("foe",t.getUUID());
        d.putString("id",f.lane.id.toString());d.putLong("until",f.tick+f.quote.duration+1L);
        d.putInt("amp",f.quote.amplifier);meta(e).tensura$getOrCreateTag().put(TAG,d);
        f.supplied=true;return true;
    }
    public static CompoundTag beforeMerge(MobEffectInstance e){var d=data(e);return d==null?null:d.copy();}
    public static void afterMerge(MobEffectInstance e,MobEffectInstance incoming,CompoundTag d,int oldAmp,int oldDuration){
        if(d==null||!e.is(incoming.getEffect()))return;
        // Native copies can overwrite its custom tag independent of visible duration/strength.
        var tags=meta(e).tensura$getTag();tags=tags==null?new CompoundTag():tags.copy();
        var wins=(incoming.getAmplifier()>oldAmp||incoming.getAmplifier()==oldAmp
            &&(incoming.isInfiniteDuration()||oldDuration>=0&&incoming.getDuration()>oldDuration))
            &&e.getAmplifier()==incoming.getAmplifier()&&e.getDuration()==incoming.getDuration();
        if(wins){tags.remove(TAG);LEASES.remove(e);}else tags.put(TAG,d);
        meta(e).tensura$setTag(tags);
    }
    private static boolean authority(MobEffectInstance e,LivingEntity victim){
        var d=data(e);if(d==null)return true;
        var lease=LEASES.get(e);if(lease==null||lease.foe!=victim||victim.getEffect(lease.kind)!=e
            ||!d.hasUUID("token")||!lease.token.equals(d.getUUID("token"))||!d.hasUUID("caster")||!d.hasUUID("foe")
            ||!lease.actor.getUUID().equals(d.getUUID("caster"))||!victim.getUUID().equals(d.getUUID("foe"))
            ||!lease.lane.id.toString().equals(d.getString("id"))||d.getLong("until")!=lease.until||e.isInfiniteDuration()
            ||d.getInt("amp")!=e.getAmplifier()||lease.actor.level().getGameTime()>=lease.until)return false;
        var slot=meta(e).tensura$getSourceAbility();
        return lease.actor.getUUID().equals(meta(e).tensura$getSource())&&slot!=null&&slot.getSkill()==lease.skill.getSkill()&&slot.getMode()==0
            &&live(lease.lane,lease.actor,lease.foe,lease.skill,false);
    }
    public static boolean periodic(LivingEntity e,ScopedTimedControl l){
        var effect=e.getEffect(l.effect());return data(effect)==null||authority(effect,e);
    }
    public static boolean drowsyDamage(LivingEntity e,DamageSource s){
        var effect=e.getEffect(SLEEP.effect());if(data(effect)==null)return true;
        var f=LEASES.get(effect);return f!=null&&authority(effect,e)&&s!=null&&s.getEntity()==f.actor;
    }
    private static void clear(LivingEntity target,Holder<MobEffect> kind,MobEffectInstance e){
        if(target.getEffect(kind)!=e||data(e)==null)return;
        LEASES.remove(e); // disables native delayed writes immediately even if another mod vetoes removal
        if((Object)e instanceof dev.tensura.aci.mixin.ScopedTimedControlEffectState state&&state.aci$hidden()!=null){
            // Let the ordinary native tick promote any genuine stock hidden effect; do not erase its queue.
            if(e.getDuration()>1||e.isInfiniteDuration())state.aci$duration(1);
            return;
        }
        target.removeEffect(kind);
    }
    private static void review(LivingEntity t){
        if(!(t instanceof Zombie)||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        LEASES.entrySet().removeIf(pair->pair.getValue().foe==t&&t.getEffect(pair.getValue().kind)!=pair.getKey());
        for(var kind:List.of(PRISON.effect(),SLEEP.effect(),interference(),antiSkill())){
            var e=t.getEffect(kind);if(data(e)!=null&&!authority(e,t))clear(t,kind,e);
        }
    }
    static void pre(EntityTickEvent.Pre event){if(event.getEntity() instanceof Zombie t)review(t);}
    static void join(EntityJoinLevelEvent event){if(event.getEntity() instanceof Zombie t)review(t);}
    static void leave(EntityLeaveLevelEvent event){
        for(var f:new ArrayList<>(LEASES.values()))if(f.actor==event.getEntity()||f.foe==event.getEntity())clear(f.foe,f.kind,f.effect);
    }
    static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(LEASES.values())){
            var newTarget=event.getNewAboutToBeSetTarget();
            if(event.getEntity()==f.actor&&newTarget!=f.foe||event.getEntity()==f.foe&&newTarget!=null&&newTarget!=f.actor)
                clear(f.foe,f.kind,f.effect);
        }
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){LEASES.clear();NEXT.clear();}
}
