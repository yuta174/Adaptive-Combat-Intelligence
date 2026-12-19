package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.extra.StickySteelThreadSkill;
import io.github.manasmods.tensura.entity.monster.BlackSpiderEntity;
import io.github.manasmods.tensura.entity.projectile.WebBulletProjectile;
import io.github.manasmods.tensura.item.weapon.ranged.WebCartridgeItem;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.item.TensuraToolItems;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Native two-child Extra Sticky Steel Thread lane, not Steel, Slinger or Arcane. */
public final class StickyThreadPress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:sticky_steel_thread");
    private static final double RANGE=10;
    private static final int LIFE=21, CAP=24;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Write> WRITING=new ThreadLocal<>();
    private static final Map<ServerLevel,Map<UUID,Long>> LEASES=new WeakHashMap<>();
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.CONTROL,0,66,false,false,
        (actor,skill)->RANGE,(actor,skill,range)->ray(actor),StickyThreadPress::eligible,target->null,true);
    private record Tuning(double cost,double aura,int cooldown,int mastered,int web,int silence,double chance){}
    private static final class Cast {
        final Combat.FieldInput input; final ServerLevel level; final int key; final Tuning tuning;
        final WebBulletProjectile[] children=new WebBulletProjectile[2];
        boolean storing,dispatching,entered,debitTried,debited,armed,cueConsumed;
        Runnable firstCue;
        Cast(Combat.FieldInput input,ServerLevel level,int key,Tuning tuning){
            this.input=input;this.level=level;this.key=key;this.tuning=tuning;
        }
    }
    public static final class Mark {
        private final Cast cast; private final long born; private final Vec3 origin; private final boolean cartridge;
        private boolean ticking,routing,impact,hurtMarked,webTried,silenceTried,observed;
        private Vec3 sweptFrom,sweptTo,sweptVelocity;
        private Mark(Cast c,WebBulletProjectile shot,boolean cartridge){
            cast=c;born=c.level.getGameTime();origin=shot.position();this.cartridge=cartridge;
        }
    }
    public interface Carrier {
        Mark aci$threadMark();
        void aci$threadMark(Mark mark);
        boolean aci$threadOrphan();
    }
    private static final class Write {
        final WebBulletProjectile shot; final LivingEntity target; final Entity source; final MobEffectInstance instance;
        boolean entered;
        Write(WebBulletProjectile shot,LivingEntity target,Entity source,MobEffectInstance instance){
            this.shot=shot;this.target=target;this.source=source;this.instance=instance;
        }
    }
    // The pinned adult Black Spider already launches a web/silence spit
    // through its stock fight AI over the entire ACI Sticky Thread range.
    // Juveniles, other casters, and native spit/player inputs are untouched.
    static boolean stockOwns(Mob actor,ManasSkillInstance skill){
        return actor.getClass()==BlackSpiderEntity.class&&!((BlackSpiderEntity)actor).isBaby()
            &&ID.equals(skill.getSkillId());
    }
    static boolean tracked(AciApi.Adapter a){return a==ADAPTER;}
    static AciApi.Adapter adapter(ManasSkillInstance s){return exact(s)?ADAPTER:null;}
    private static boolean exact(ManasSkillInstance s){
        return NativeOwnership.matched()&&ScopedFields.baseVersion()&&ID.equals(s.getSkillId())
            &&s.getSkill().getClass()==StickySteelThreadSkill.class&&s.getModes()==4;
    }
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var s=(StickySteelThreadSkill)skill.getSkill();var cfg=dev.tensura.aci.mixin.StickyThreadConfigAccessor.aci$stickyConfig();
        if(cfg==null||!(TensuraToolItems.STICKY_WEB_CARTRIDGE.get() instanceof WebCartridgeItem ammo))return null;
        double mp=s.getMagiculeCost(actor,skill,0),ap=s.getAuraCost(actor,skill,0),chance=ammo.getSilenceChance();
        int cd=cfg.threadCooldown,mastered=cfg.threadCooldownMastered,web=ammo.getWebbedDuration(),silence=ammo.getSilenceDuration();
        return Double.isFinite(mp)&&mp>0&&mp<=1000&&Double.isFinite(ap)&&ap>=0&&ap<=1000&&cd>=1&&cd<=120
            &&mastered>=1&&mastered<=120&&web>=1&&web<=1200&&silence>=1&&silence<=1200
            &&Double.isFinite(chance)&&chance>=0&&chance<=1200?new Tuning(mp,ap,cd,mastered,web,silence,chance):null;
    }
    private static LivingEntity ray(Mob actor){return ObjectSelectionHelper.getTargetingEntity(actor,RANGE,false,true);}
    private static boolean dry(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)&&level.getFluidState(pos).isEmpty();}
    private static boolean clear(ServerLevel l,Entity actor,Vec3 from,Vec3 to){
        return l.hasChunksAt(BlockPos.containing(from),BlockPos.containing(to))
            &&l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,actor)).getType()==HitResult.Type.MISS;
    }
    private static boolean webbed(LivingEntity t){return t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.WEBBED));}
    private static boolean silenced(LivingEntity t){return t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE));}
    private static boolean sized(LivingEntity t){return t.getBbHeight()<=3||t.getBbWidth()<=3;}
    private static boolean authority(ServerLevel level,Combat.FieldInput i){
        var a=i.actor();var t=i.target();var s=i.skill();
        if(!level.getServer().isSameThread()||!Settings.stickyThread||stockOwns(a,s)||!exact(s)||a.level()!=level||t.level()!=level
            ||level.getEntity(a.getUUID())!=a||level.getEntity(t.getUUID())!=t||!Objects.equals(i.owner(),Combat.owner(a))
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)
            ||s.shouldRemove()||!s.canInteractSkill(a)||a.isShiftKeyDown()||a.isPassenger()||!sized(t)
            ||!dry(level,a.blockPosition())||!dry(level,t.blockPosition())||a.distanceToSqr(t)>(RANGE+2)*(RANGE+2)
            ||!a.getSensing().hasLineOfSight(t)||!clear(level,a,a.getEyePosition(),t.getEyePosition())
            ||NightmaresOgres.matches(a)&&!NightmaresOgres.ownsSkillLane(ID))return false;
        if(i.owner()!=null&&!(level.getEntity(i.owner()) instanceof LivingEntity owner&&owner.isAlive()&&!owner.isRemoved()))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(ID).orElse(null)==s&&NativeOwnership.singleOwnerLane(i);
    }
    private static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance s){
        return t!=null&&a.level() instanceof ServerLevel level&&!webbed(t)
            &&(!silenced(t)||EnergyHelper.getMaxEP(t)<=EnergyHelper.getMaxEP(a))
            &&a.distanceToSqr(t)<=RANGE*RANGE&&authority(level,new Combat.FieldInput(a,t,s,Combat.owner(a)))&&tuning(a,s)!=null;
    }
    private static Map<UUID,Long> leases(ServerLevel level){
        var leases=LEASES.computeIfAbsent(level,ignored->new HashMap<>());
        long now=level.getGameTime();leases.values().removeIf(end->end<=now||end-now>LIFE);
        return leases;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance s,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!eligible(a,t,s)||!(a.level() instanceof ServerLevel l))return false;
        var i=Combat.activeStickyThread(a,t,s,key);var tune=tuning(a,s);var leases=leases(l);
        if(i==null||tune==null||leases.size()>=CAP||leases.containsKey(a.getUUID()))return false;
        var c=new Cast(i,l,key,tune);ACTIVE.set(c);
        try{nativePress.getAsBoolean();return c.armed;}
        finally{if(!c.armed)retire(c);c.firstCue=null;ACTIVE.remove();}
    }
    private static void retire(Cast c){
        for(var child:c.children)if(child!=null&&!child.isRemoved())child.discard();
    }
    private static Cast scope(LivingEntity a){var c=ACTIVE.get();return c!=null&&c.input.actor()==a?c:null;}
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    private static boolean live(Cast c,ManasSkillInstance s,int key,int mode){
        var a=c.input.actor();var t=c.input.target();
        return c.input.skill()==s&&c.key==key&&mode==0&&a.distanceToSqr(t)<=RANGE*RANGE
            &&authority(c.level,c.input)&&c.tuning.equals(tuning(a,s))&&Combat.activeStickyThread(a,t,s,key)!=null;
    }
    private static boolean live(Cast c){return live(c,c.input.skill(),c.key,0);}
    public static boolean storageCall(LivingEntity a,ManasSkillInstance s,int key,int mode,BooleanSupplier original){
        var c=scope(a);if(c==null)return original.getAsBoolean();
        if(c.storing||c.input.skill()!=s||c.key!=key||mode!=0)return false;
        c.storing=true;try{return original.getAsBoolean();}finally{c.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance s,int key,int mode,Runnable original){
        var c=scope(a);if(c==null){original.run();return;}
        if(!c.storing||c.dispatching||!live(c,s,key,mode))return;
        c.dispatching=true;try{original.run();}finally{c.dispatching=false;}
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance s,int key,int mode){
        var c=scope(a);if(c==null)return true;
        if(!c.dispatching||c.entered||s.onCoolDown(mode)||!live(c,s,key,mode))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance s,int key,int mode,BooleanSupplier original){
        var c=scope(a);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,s,key,mode)||ray(c.input.actor())!=c.input.target())return true;
        c.debitTried=true;var out=original.getAsBoolean();c.debited=!out;return out;
    }
    private static Mark mark(Entity shot){return shot instanceof Carrier carrier?carrier.aci$threadMark():null;}
    public static boolean marked(Entity shot){return shot instanceof Carrier carrier&&(carrier.aci$threadMark()!=null||carrier.aci$threadOrphan());}
    private static boolean shape(WebBulletProjectile shot,Mark m){
        var c=m.cast;var ammo=shot.getAmmo();var v=shot.getDeltaMovement();
        return shot.getClass()==WebBulletProjectile.class&&shot.level()==c.level&&shot.getOwner()==c.input.actor()
            &&!shot.isRemoved()&&!shot.isSlinger()&&!shot.isInGround()&&!shot.isPassenger()&&!shot.isVehicle()&&!shot.noPhysics
            &&shot.pickup==AbstractArrow.Pickup.DISALLOWED&&shot.getPierceLevel()==0
            &&shot.getSourceItem().is(TensuraToolItems.WEB_GUN.get())&&shot.getSourceItem().getCount()==1&&ammo.getCount()==1
            &&ammo.is(m.cartridge?TensuraToolItems.STICKY_WEB_CARTRIDGE.get():Items.ARROW)
            &&Double.isFinite(v.lengthSqr())&&v.lengthSqr()>0.0001&&v.lengthSqr()<=2.25
            &&m.origin.distanceToSqr(shot.position())<196&&dry(c.level,shot.blockPosition());
    }
    private static boolean launch(WebBulletProjectile shot,Mark mark){
        var c=mark.cast;var v=shot.getDeltaMovement();var p=shot.position();var a=c.input.actor();
        var to=p.add(v.scale(RANGE+1));
        return shape(shot,mark)&&shot.tickCount==0&&p.equals(mark.origin)
            &&p.distanceToSqr(a.getEyePosition())<=1&&Math.abs(v.lengthSqr()-1)<0.001
            &&v.dot(a.getViewVector(1))>0.999&&clear(c.level,shot,p,p.add(v))
            &&c.input.target().getBoundingBox().inflate(0.32).clip(p,to).filter(hit->clear(c.level,shot,p,hit)).isPresent();
    }
    public static boolean stage(Level level,Entity entity,LivingEntity actor,Predicate<WebBulletProjectile> add){
        var c=scope(actor);
        if(c==null)return false; // Caller preserves unscoped native behavior.
        if(!c.debited||level!=c.level||c.children[1]!=null||!live(c)||ray(c.input.actor())!=c.input.target()
            ||!(entity instanceof WebBulletProjectile shot)||marked(shot))return false;
        var s=c.input.skill();
        if(s.getCoolDown(0)!=(s.isMastered(actor)?c.tuning.mastered:c.tuning.cooldown))return false;
        int index=c.children[0]==null?0:1;
        var m=new Mark(c,shot,index==0);
        if(!launch(shot,m))return false;
        ((Carrier)shot).aci$threadMark(m);c.children[index]=shot;
        if(index==0)return true; // Buffer the first native child until the pair is verified.
        var first=c.children[0];var firstMark=mark(first);var leases=leases(c.level);
        var id=actor.getUUID();var end=m.born+LIFE;
        if(!launch(first,firstMark)||leases.size()>=CAP||leases.putIfAbsent(id,end)!=null)return false;
        try{
            if(!add.test(first)||c.level.getEntity(first.getUUID())!=first||!live(c)
                ||!launch(first,firstMark)||!launch(shot,m)
                ||!add.test(shot)||c.level.getEntity(shot.getUUID())!=shot||c.level.getEntity(first.getUUID())!=first
                ||!live(c)||!launch(first,firstMark)||!launch(shot,m))return false;
            c.armed=true;return true;
        }finally{if(!c.armed){leases.remove(id,end);retire(c);}}
    }
    public static void cue(LivingEntity a,Runnable play){
        var c=scope(a);if(c==null){play.run();return;}
        if(c.cueConsumed)return;
        if(c.children[1]==null){if(c.children[0]!=null)c.firstCue=play;return;}
        c.cueConsumed=true;
        if(c.armed&&live(c)){
            if(c.firstCue!=null)c.firstCue.run();
            if(live(c))play.run();
        }
    }
    private static boolean liveShot(WebBulletProjectile shot,Mark m){
        var c=m.cast;var i=c.input;long age=c.level.getGameTime()-m.born;
        return c.armed&&age>=0&&age<LIFE&&c.level.getEntity(shot.getUUID())==shot&&shape(shot,m)
            &&authority(c.level,i)&&c.tuning.equals(tuning(i.actor(),i.skill()));
    }
    public static void tick(WebBulletProjectile shot,Runnable original){
        var m=mark(shot);
        if(m==null){if(marked(shot))shot.discard();else original.run();return;}
        if(!m.cast.armed||m.ticking)return;
        if(!liveShot(shot,m)){shot.discard();return;}
        m.sweptFrom=shot.position();m.sweptVelocity=shot.getDeltaMovement();m.sweptTo=m.sweptFrom.add(m.sweptVelocity);m.ticking=true;
        try{original.run();}finally{m.ticking=false;m.sweptFrom=null;m.sweptTo=null;m.sweptVelocity=null;}
    }
    public static boolean possibleHit(WebBulletProjectile shot,Entity target){
        if(!marked(shot))return true;
        var m=mark(shot);
        return m!=null&&m.ticking&&target instanceof LivingEntity&&target!=m.cast.input.actor();
    }
    private static boolean physical(WebBulletProjectile shot,Entity target){
        var m=mark(shot);
        if(m==null||target!=m.cast.input.target()||!possibleHit(shot,target)||!liveShot(shot,m)
            ||!shot.position().equals(m.sweptFrom)||!shot.getDeltaMovement().equals(m.sweptVelocity))return false;
        var box=target.getBoundingBox().inflate(0.30);
        return box.contains(m.sweptFrom)||box.clip(m.sweptFrom,m.sweptTo)
            .filter(hit->clear(m.cast.level,shot,m.sweptFrom,hit)).isPresent();
    }
    public static boolean route(WebBulletProjectile shot,HitResult hit){
        var m=mark(shot);
        if(m==null||!m.ticking||m.routing)return false;
        if(!(hit instanceof EntityHitResult entity)||!physical(shot,entity.getEntity())){
            shot.discard();return false;
        }
        m.routing=true;return true;
    }
    public static void routed(WebBulletProjectile shot){
        var m=mark(shot);
        if(m!=null){m.routing=false;if(!shot.isRemoved())shot.discard();}
    }
    public static void hit(WebBulletProjectile shot,Entity target,Runnable original){
        if(!marked(shot)){original.run();return;}
        var m=mark(shot);if(m==null||!m.routing||m.impact||!physical(shot,target))return;
        m.impact=true;
        try{original.run();}finally{m.impact=false;shot.discard();}
    }
    public static void retaliation(WebBulletProjectile shot,LivingEntity victim,Entity source,Runnable original){
        if(!marked(shot)){original.run();return;}
        var m=mark(shot);
        if(m!=null&&m.impact&&!m.hurtMarked&&source==m.cast.input.actor()&&physical(shot,victim)){
            m.hurtMarked=true;original.run();
        }
    }
    private static boolean web(MobEffectInstance effect){return effect.is(TensuraMobEffects.getReference(TensuraMobEffects.WEBBED));}
    private static boolean silence(MobEffectInstance effect){return effect.is(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE));}
    private static boolean admissible(WebBulletProjectile shot,LivingEntity t,MobEffectInstance effect,Entity source){
        var m=mark(shot);
        return m!=null&&m.impact&&m.cartridge&&m.hurtMarked&&source==m.cast.input.actor()&&physical(shot,t)
            &&!t.hasEffect(effect.getEffect())&&effect.getAmplifier()==0
            &&(web(effect)? effect.getDuration()==m.cast.tuning.web&&EnergyHelper.getMaxEP(t)<=EnergyHelper.getMaxEP(m.cast.input.actor())
                 :silence(effect)&&effect.getDuration()==m.cast.tuning.silence);
    }
    public static boolean effect(WebBulletProjectile shot,LivingEntity t,MobEffectInstance effect,Entity source,BooleanSupplier original){
        if(!marked(shot))return original.getAsBoolean();
        var m=mark(shot);
        if(WRITING.get()!=null||!admissible(shot,t,effect,source))return false;
        if(web(effect)){if(m.webTried)return false;m.webTried=true;}
        else{if(m.silenceTried)return false;m.silenceTried=true;}
        WRITING.set(new Write(shot,t,source,effect));
        try{
            var applied=original.getAsBoolean();
            if(applied&&!m.observed&&t.getEffect(effect.getEffect())==effect){
                m.observed=true;Combat.directControlOutcome(m.cast.input.actor(),t,m.cast.input.skill(),true);
            }
            return applied;
        }finally{WRITING.remove();}
    }
    private static boolean contends(Write w,MobEffectInstance effect,Entity source){
        return w.instance==effect||w.source==source&&(web(effect)||silence(effect));
    }
    public static boolean enterWrite(LivingEntity t,MobEffectInstance effect,Entity source){
        var w=WRITING.get();if(w==null||!contends(w,effect,source))return true;
        if(w.entered||w.instance!=effect||w.target!=t||w.source!=source||!admissible(w.shot,t,effect,source))return false;
        w.entered=true;return true;
    }
    public static boolean allowWrite(LivingEntity t,MobEffectInstance effect,Entity source){
        var w=WRITING.get();return w==null||!contends(w,effect,source)
            ||w.instance==effect&&w.target==t&&w.source==source&&w.entered&&admissible(w.shot,t,effect,source);
    }
    public static boolean allowForcedWrite(MobEffectInstance effect,Entity source){
        var w=WRITING.get();return w==null||!contends(w,effect,source);
    }
    private StickyThreadPress(){}
}
