package dev.tensura.aci;

import dev.tensura.aci.mixin.SnakeEyeConfigAccessor;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.SnakeEyeSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import net.minecraft.world.entity.monster.Zombie;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

public final class SnakeEyeChannel {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:snake_eye");
    static final int MODE=2,PULSES=8;
    private static final int MAX_DURATION=2*PULSES, WINDOW=PULSES+3, WORLD_LIMIT=24;
    private static final Map<ServerLevel,Map<UUID,Long>> WINDOWS=new WeakHashMap<>();
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> ACTIVE=new ThreadLocal<>();
    // Weak target and a short-lived value with no caster/target object references.
    private static final Map<LivingEntity,Channel> EFFECTS=new WeakHashMap<>();
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.CONTROL,MODE,72,false,false,
        (actor,skill)->range(),(actor,skill,range)->ray(actor,range),SnakeEyeChannel::eligible,target->null,false,PULSES);
    private record Tuning(double range,int increase,double mp,double ap){}
    static final class Channel {
        Tuning tuning;
        MobEffectInstance installed;
        int next,installedDuration;
        long lastTick=Long.MIN_VALUE;
        boolean paid,revoked,credited,pinned;
        WeakReference<Mob> actor;
    }
    private static final class Start {
        final Combat.FieldInput input;final int key;
        boolean storing,dispatched;
        Start(Combat.FieldInput input,int key){this.input=input;this.key=key;}
    }
    private static final class Pulse {
        final Channel channel;final Combat.FieldInput input;final int key,tick;final Tuning tuning;
        final MobEffectInstance previous;final int previousDuration;
        final Vec3 eyes,gaze;
        boolean claimed,triedDebit,selected,attempted,applied,writeOpened;
        MobEffectInstance pending;
        Runnable cue;
        Pulse(Channel channel,Combat.FieldInput input,int key,int tick,Tuning tuning){
            this.channel=channel;this.input=input;this.key=key;this.tick=tick;this.tuning=tuning;
            previous=input.target().getEffect(effect());previousDuration=previous==null?0:previous.getDuration();
            eyes=input.actor().getEyePosition();gaze=input.actor().getLookAngle();
        }
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    static boolean tracked(AciApi.Adapter a){return a==ADAPTER;}
    static AciApi.Adapter adapter(ManasSkillInstance skill){return exact(skill)?ADAPTER:null;}
    private static boolean pinned(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.pinnedSnakeEye
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    static boolean pinnedSkill(ManasSkillInstance i){return pinned()&&i!=null&&exact(i);}
    static boolean pinnedCandidate(Mob a,ManasSkillInstance i){
        return pinnedSkill(i)&&a.getTarget()!=null&&eligible(a,a.getTarget(),i);
    }
    private static boolean selected(){
        return pinned()||Settings.snakeEye;
    }
    private static boolean pinnedPair(Mob a,LivingEntity target,ManasSkillInstance i,ServerLevel w){
        if(a.getClass()!=GoblinEntity.class||target.getClass()!=Zombie.class||a.getTarget()!=target||((Mob)target).getTarget()!=a
            ||a.isBaby()||((Mob)target).isBaby()||a.isNoAi()||((Mob)target).isNoAi()||a.isVehicle()||target.isVehicle()
            ||target.isPassenger()||!target.isPickable()||target.isInvulnerable()||!a.hasLineOfSight(target)||a.distanceToSqr(target)>144
            ||NativeOrigins.changing(a)||NativeOrigins.changing((Mob)target)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(target)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)target)||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||i.getMastery()<0||i.isMastered(a)||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(target,48)!=null)return false;
        double ep=EnergyHelper.getMaxEP(a),targetEp=EnergyHelper.getMaxEP(target);
        return Double.isFinite(ep)&&ep>0&&Double.isFinite(targetEp)&&targetEp>=0;
    }
    private static boolean funds(Mob a,Tuning t){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=t.mp+Math.max(1,max*.1)&&e.getAura()>=t.ap;
    }
    private static boolean exact(ManasSkillInstance skill){
        return NativeOwnership.matched()&&ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())
            &&skill.getSkill().getClass()==SnakeEyeSkill.class&&skill.getModes()==5;
    }
    public static Holder<MobEffect> effect(){return TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);}
    private static double range(){
        var c=SnakeEyeConfigAccessor.aci$snakeConfig();
        return c!=null&&Double.isFinite(c.maxRange)&&c.maxRange>=1&&c.maxRange<=20?c.maxRange:0;
    }
    private static LivingEntity ray(LivingEntity actor,double range){return ObjectSelectionHelper.getTargetingEntity(actor,range,false);}
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var c=SnakeEyeConfigAccessor.aci$snakeConfig();
        double reach=range();
        if(c==null||reach==0||c.increaseTick<=MAX_DURATION||c.increaseTick>10000||!Double.isFinite(c.magiculeCost)
            ||c.magiculeCost<=0||c.magiculeCost>1000)return null;
        double aura=((SnakeEyeSkill)skill.getSkill()).getAuraCost(actor,skill,MODE);
        if(pinned()&&(reach!=20||c.increaseTick!=300||c.magiculeCost!=80||aura!=0
            ||((SnakeEyeSkill)skill.getSkill()).getMagiculeCost(actor,skill,MODE)!=80))return null;
        return Double.isFinite(aura)&&aura>=0&&aura<=1000?new Tuning(reach,c.increaseTick,c.magiculeCost,aura):null;
    }
    private static boolean authority(Combat.FieldInput input){
        var actor=input.actor();var target=input.target();var skill=input.skill();
        if(!(actor.level() instanceof ServerLevel level)||target.level()!=level||!level.getServer().isSameThread()
            ||!selected()||!exact(skill)||level.getEntity(actor.getUUID())!=actor||level.getEntity(target.getUUID())!=target
            ||!Objects.equals(input.owner(),Combat.owner(actor))||!Combat.ordinaryMovementMob(actor)
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||!Combat.stillTargets(actor,target)||skill.shouldRemove()
            ||!skill.canInteractSkill(actor)||!skill.canActivateSkill(actor,MODE)||skill.onCoolDown(MODE)||actor.isShiftKeyDown()||actor.isPassenger()
            ||NightmaresOgres.matches(actor)&&!NightmaresOgres.ownsSkillLane(ID))return false;
        if(pinned()&&(input.owner()!=null||!pinnedPair(actor,target,skill,level)))return false;
        if(input.owner()!=null&&!(level.getEntity(input.owner()) instanceof LivingEntity owner&&owner.isAlive()&&!owner.isRemoved()))return false;
        var s=SkillAPI.getSkillsFrom(actor);
        return s!=null&&s.getSkill(ID).orElse(null)==skill&&NativeOwnership.singleOwnerLane(input);
    }
    private static boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
        if(!selected()||target==null||actor.distanceToSqr(target)>range()*range()
            ||!authority(new Combat.FieldInput(actor,target,skill,Combat.owner(actor)))||target.getEffect(effect())!=null)return false;
        var tune=tuning(actor,skill);return tune!=null&&(!pinned()||funds(actor,tune));
    }
    private static boolean exactSlot(Combat.FieldInput input,int key){
        var a=TensuraStorages.getAbilityFrom(input.actor());
        return a!=null&&a.isAbilityInActivePreset(key,input.skill().getSkill(),MODE);
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier original){
        if(START.get()!=null||ACTIVE.get()!=null||!eligible(actor,target,skill)||ray(actor,range())!=target)return false;
        var input=Combat.activeSnakeEye(actor,target,skill,key);
        if(input==null)return false;
        var level=(ServerLevel)actor.level();var now=level.getGameTime();
        var windows=WINDOWS.computeIfAbsent(level,ignored->new HashMap<>());
        windows.values().removeIf(end->end<=now||end-now>WINDOW);
        if(windows.size()>=WORLD_LIMIT||windows.putIfAbsent(actor.getUUID(),now+WINDOW)!=null)return false;
        var start=new Start(input,key);START.set(start);boolean admitted=false;
        try{
            admitted=original.getAsBoolean()&&start.dispatched&&authority(input)&&target.getEffect(effect())==null;
            return admitted;
        }finally{
            START.remove();
            if(!admitted)windows.remove(actor.getUUID(),now+WINDOW);
        }
    }
    private static Start starting(LivingEntity actor){var s=START.get();return s!=null&&s.input.actor()==actor?s:null;}
    private static Pulse active(LivingEntity actor){var p=ACTIVE.get();return p!=null&&p.input.actor()==actor?p:null;}
    public static boolean scoped(LivingEntity actor){return starting(actor)!=null||active(actor)!=null;}
    public static boolean storageCall(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var s=starting(actor);
        if(s==null||s.storing||s.input.skill()!=skill||s.key!=key||mode!=MODE)return false;
        s.storing=true;
        try{return original.getAsBoolean();}finally{s.storing=false;}
    }
    public static void nativeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable original){
        var s=starting(actor);
        if(s==null||!s.storing||s.dispatched||s.input.skill()!=skill||s.key!=key||mode!=MODE
            ||!authority(s.input)||!exactSlot(s.input,key)||ray(actor,range())!=s.input.target())return;
        s.dispatched=true;original.run();
    }
    static boolean pulse(Channel channel,Combat.FieldInput input,int key,int ticks,BooleanSupplier original){
        if(ACTIVE.get()!=null||START.get()!=null||channel.revoked||ticks<0||ticks>=PULSES||ticks!=channel.next
            ||!authority(input)||!exactSlot(input,key))return false;
        var actor=input.actor();var target=input.target();var now=actor.level().getGameTime();var tune=tuning(actor,input.skill());
        if(tune==null||actor.distanceToSqr(target)>tune.range*tune.range||
            now==channel.lastTick||ticks>0&&(!channel.paid||now!=channel.lastTick+1||!tune.equals(channel.tuning)))return false;
        if(ticks==0){
            var x=TensuraStorages.getExistenceFrom(actor);
            if(x==null||!Double.isFinite(x.getMagicule())||!Double.isFinite(x.getAura())||x.getMagicule()<tune.mp||x.getAura()<tune.ap)return false;
            if(pinned()&&!funds(actor,tune))return false;
            channel.pinned=pinned();channel.actor=channel.pinned?new WeakReference<>(actor):null;
            channel.tuning=tune;
        }
        if(channel.pinned&&!pinned())return false;
        var p=new Pulse(channel,input,key,ticks,tune);
        if(!previous(p))return false;
        channel.lastTick=now;ACTIVE.set(p);
        try{
            boolean result=original.getAsBoolean();
            if(!result||!p.applied)return false;
            channel.next++;
            if(!channel.credited){
                channel.credited=true;Combat.snakeEyeOutcome(actor,target,input.skill());
                if(p.cue!=null&&live(p))p.cue.run();
            }
            return channel.next<PULSES;
        }catch(Declined ignored){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean live(Pulse p){
        return !p.channel.revoked&&authority(p.input)&&exactSlot(p.input,p.key)
            &&p.tuning.equals(tuning(p.input.actor(),p.input.skill()))&&p.input.actor().distanceToSqr(p.input.target())<=p.tuning.range*p.tuning.range
            &&p.input.actor().level().getGameTime()==p.channel.lastTick
            &&p.eyes.equals(p.input.actor().getEyePosition())&&p.gaze.equals(p.input.actor().getLookAngle());
    }
    private static boolean previous(Pulse p){
        var active=p.input.target().getEffect(effect());
        if(active!=p.previous)return false;
        if(p.tick==0)return active==null;
        return active!=null&&active==p.channel.installed&&EFFECTS.get(p.input.target())==p.channel
            &&active.getDuration()==p.previousDuration&&p.previousDuration>0&&p.previousDuration<=p.channel.installedDuration
            &&status(p,active,p.previousDuration)&&!p.channel.revoked;
    }
    private static boolean status(Pulse p,MobEffectInstance instance,int duration){
        return instance.is(effect())&&instance.getDuration()==duration&&instance.getAmplifier()==0&&instance.isAmbient()
            &&!instance.isVisible()&&instance.showIcon()&&source(p,instance);
    }
    private static boolean source(Pulse p,MobEffectInstance instance){
        var sourced=(TensuraMobEffectInstance)(Object)instance;var ability=sourced.tensura$getSourceAbility();
        return p.input.actor().getUUID().equals(sourced.tensura$getSource())&&ability!=null
            &&ability.getSkill()==p.input.skill().getSkill()&&ability.getMode()==MODE;
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int tick,int mode){
        if(!scoped(actor))return true;
        var p=active(actor);
        if(p==null||p.claimed||p.input.skill()!=skill||p.tick!=tick||mode!=MODE||!live(p)||!previous(p))return false;
        p.claimed=true;return true;
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int tick,int mode,BooleanSupplier original){
        if(!scoped(actor))return original.getAsBoolean();
        var p=active(actor);
        if(p==null||!p.claimed||p.triedDebit||tick!=0||mode!=MODE||p.input.skill()!=skill||!live(p)||!previous(p)||ray(actor,p.tuning.range)!=p.input.target())return true;
        p.triedDebit=true;
        if(!p.channel.pinned){var exhausted=original.getAsBoolean();p.channel.paid=!exhausted;return exhausted;}
        var a=p.input.actor();var store=TensuraStorages.getExistenceFrom(a);
        if(store==null||!funds(a,p.tuning))return true;
        double before=store.getMagicule(),aura=store.getAura();
        p.channel.paid=!original.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==store
            &&Math.abs(before-store.getMagicule()-p.tuning.mp)<1.e-5&&store.getAura()==aura;
        return !p.channel.paid;
    }
    public static LivingEntity selection(LivingEntity actor,double range,boolean multi,Supplier<LivingEntity> original){
        if(!scoped(actor))return original.get();
        var p=active(actor);
        if(p==null||!p.claimed||!p.channel.paid||p.selected||multi||range!=p.tuning.range||!live(p)||!previous(p))throw new Declined();
        var found=original.get();
        if(found!=p.input.target())throw new Declined();
        p.selected=true;return found;
    }
    public static boolean install(LivingEntity target,MobEffectInstance effect,Entity source,ManasSkill skill,int mode,BooleanSupplier original){
        if(!(source instanceof LivingEntity actor)||!scoped(actor))return original.getAsBoolean();
        var p=active(actor);
        if(p==null||!p.selected||p.attempted||target!=p.input.target()||skill!=p.input.skill().getSkill()||mode!=MODE
            ||!live(p)||!previous(p)||!effect.is(effect())||effect.getAmplifier()!=0||effect.getDuration()!=p.previousDuration+2
            ||effect.getDuration()>MAX_DURATION)return false;
        p.attempted=true;p.pending=effect;
        boolean result;
        try{result=original.getAsBoolean();}finally{p.pending=null;}
        var written=target.getEffect(effect());
        if(!result||p.channel.revoked||written==null||written!=(p.previous==null?effect:p.previous)||!status(p,written,p.previousDuration+2))return false;
        p.applied=true;p.channel.installed=written;p.channel.installedDuration=written.getDuration();
        EFFECTS.put(target,p.channel);
        return true;
    }
    public static boolean enterWrite(LivingEntity target,MobEffectInstance incoming,Entity source){
        var p=ACTIVE.get();
        if(p==null||p.pending!=incoming){
            if(target.level() instanceof ServerLevel level&&level.getServer().isSameThread()&&!EFFECTS.isEmpty()
                &&incoming.is(effect())){
                var c=EFFECTS.remove(target);
                if(c!=null)c.revoked=true;
            }
            return true;
        }
        if(p.writeOpened||target!=p.input.target()||source!=p.input.actor())return false;
        p.writeOpened=true;
        return true;
    }
    public static boolean allowWrite(LivingEntity target,MobEffectInstance incoming,Entity source){
        var p=ACTIVE.get();
        if(p==null||p.pending!=incoming)return true;
        return p.selected&&target==p.input.target()&&source==p.input.actor()&&live(p)&&previous(p)
            &&status(p,incoming,p.previousDuration+2)&&ray(p.input.actor(),p.tuning.range)==target;
    }
    public static void externalMerge(LivingEntity target,MobEffectInstance current,MobEffectInstance incoming){
        if(!(target.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var p=ACTIVE.get();
        if(p!=null&&p.input.target()==target&&p.pending!=null&&incoming!=p.pending
            &&(current==p.pending||current==p.previous))p.channel.revoked=true;
        if(EFFECTS.isEmpty()||!incoming.is(effect()))return;
        var c=EFFECTS.get(target);
        if(c==null||c.installed!=current)return;
        if(p!=null&&p.channel==c&&p.pending==incoming)return;
        c.revoked=true;EFFECTS.remove(target);
    }
    public static void sound(LivingEntity actor,Runnable original){
        if(!scoped(actor)){original.run();return;}
        var p=active(actor);
        if(p!=null&&p.selected&&p.tick==0&&p.cue==null)p.cue=original;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var changed=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        var p=ACTIVE.get();if(p!=null&&p.channel.pinned&&(p.input.actor()==changed&&p.input.target()!=next
            ||p.input.target()==changed&&p.input.actor()!=next))p.channel.revoked=true;
        for(var entry:EFFECTS.entrySet()){
            var c=entry.getValue();var a=c.actor==null?null:c.actor.get();
            if(c.pinned&&a!=null&&(a==changed&&entry.getKey()!=next||entry.getKey()==changed&&a!=next))c.revoked=true;
        }
    }
    static void finish(Channel c,LivingEntity target){
        if(c!=null&&target!=null&&EFFECTS.get(target)==c)EFFECTS.remove(target);
    }
    private SnakeEyeChannel(){}
}
