package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.extra.BlackLightningSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import net.minecraft.world.entity.monster.Zombie;
import io.github.manasmods.tensura.entity.magic.lightning.BlackLightningBolt;
import io.github.manasmods.tensura.entity.magic.lightning.TensuraLightningBolt;
import io.github.manasmods.tensura.entity.monster.DirewolfEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class BlackLightningPress {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:black_lightning");
    private static final double RANGE=24, NATIVE_RAY=60;
    private static final int LIFE=26, LIVE_LIMIT=32;
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    // Keys and expiration ticks only: no value can keep an unloaded level alive.
    private static final Map<ServerLevel,Map<UUID,Long>> LEASES=new WeakHashMap<>();
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,72,false,false,
        (actor,skill)->RANGE,(actor,skill,range)->ray(actor),BlackLightningPress::eligible,target->null,true);
    private static final StandardCast.Profile MYSTIC=new StandardCast.Profile(AciApi.Role.DAMAGE,0,72,false,false,
        (a,i)->24D,(a,i,r)->a.getTarget(),BlackLightningPress::eligible,t->null,true);
    private static final StandardCast.Profile MYSTIC_AREA=new StandardCast.Profile(AciApi.Role.DAMAGE,0,72,false,false,
        (a,i)->4D,(a,i,r)->a.getTarget(),BlackLightningPress::eligible,t->null,true);
    private record Tuning(double mp,double ap,float radius,float primary,float secondary,int cooldown){}
    private static final class Cast {
        final Combat.FieldInput input; final int key; final Tuning tuning; final ServerLevel level;
        final MysticLightningRoutes.Lane mystic;final int nativeCooldown;
        TensuraLightningBolt pending;
        boolean storing,dispatching,entered,debitTried,debited,selected,insertionTried,inserted;
        Cast(Combat.FieldInput input,int key,Tuning tuning,ServerLevel level){
            this.input=input;this.key=key;this.tuning=tuning;this.level=level;
            mystic=MysticLightningRoutes.lane(input.skill());
            nativeCooldown=mystic==null?tuning.cooldown:input.skill().isMastered(input.actor())?mystic.masterCd:mystic.cd;
        }
    }
    public static final class Mark {
        final Combat.FieldInput input; final Tuning tuning; final ServerLevel level; final Vec3 origin; final long born;
        final MysticLightningRoutes.Lane mystic;
        final ScopedCoreThunder.Lease thunder;
        final ScopedThunderOrb.Cast orb;
        final ManasSkillInstance orbMetadata;
        int orbComponents;
        boolean armed,hitting,hurting,attempted,observed;
        Mark(Cast c,Vec3 origin){input=c.input;tuning=c.tuning;level=c.level;this.origin=origin;born=level.getGameTime();mystic=c.mystic;thunder=null;orb=null;orbMetadata=null;}
        Mark(ScopedCoreThunder.Lease t,Combat.FieldInput input,ServerLevel w){
            thunder=t;this.input=input;level=w;origin=t.boltPoint();born=w.getGameTime();mystic=null;orb=null;orbMetadata=null;
            tuning=new Tuning(ScopedCoreThunder.COST,0D,ScopedCoreThunder.RADIUS,0F,ScopedCoreThunder.MAGIC_HIT,3);
        }
        Mark(ScopedThunderOrb.Cast q,TensuraLightningBolt b){
            orb=q;thunder=null;mystic=null;orbMetadata=b.getSkill();
            input=new Combat.FieldInput(q.actor,q.foe,q.skill,null);level=q.world;origin=b.position();born=level.getGameTime();
            tuning=new Tuning(ScopedThunderOrb.COST/10D,0D,ScopedThunderOrb.RADIUS/2F,ScopedThunderOrb.PRIMARY,ScopedThunderOrb.SECONDARY,0);
        }
        boolean normal(){return mystic!=null||thunder!=null||orb!=null;}
    }
    public interface Carrier {
        Mark aci$blackLightningMark();
        void aci$blackLightningMark(Mark mark);
        boolean aci$blackLightningOrphan();
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    static AciApi.Adapter adapter(ManasSkillInstance skill){
        var r=MysticLightningRoutes.lane(skill);return r==null?(exact(skill)?ADAPTER:null):r.area?MYSTIC_AREA:MYSTIC;
    }
    static boolean isMysticAdapter(AciApi.Adapter a){return a==MYSTIC||a==MYSTIC_AREA;}
    static boolean tracked(AciApi.Adapter a){return a==ADAPTER||isMysticAdapter(a);}
    private static double range(ManasSkillInstance i){var r=MysticLightningRoutes.lane(i);return r==null?RANGE:r.reach;}
    static boolean mysticCandidate(Mob a,ManasSkillInstance i){
        var r=MysticLightningRoutes.lane(i);return r!=null&&MysticLightningRoutes.ready(a,a.getTarget(),i,r);
    }
    // Direwolf's native fight task already owns this skill: its start condition
    // checks learned Black Lightning, not variant, taming, rider, or Manas cooldown.
    // This is a veto on ACI input only. Native wolf combat/rider actions are untouched.
    static boolean stockOwns(Mob actor, ManasSkillInstance skill) {
        return actor instanceof DirewolfEntity && ID.equals(skill.getSkillId());
    }

    static boolean enabled(Mob actor, ManasSkillInstance skill) {
        if(MysticLightningRoutes.lane(skill)!=null)return actor.getClass()==Zombie.class&&!StockCastOwnership.blocksAci(actor);
        return !stockOwns(actor,skill)&&Settings.legacyNativeAdapters&&Settings.blackLightning;
    }

    private static boolean exact(ManasSkillInstance skill){
        return MysticLightningRoutes.lane(skill)!=null||NativeOwnership.matched()&&ScopedFields.baseVersion()&&ID.equals(skill.getSkillId())
            &&skill.getSkill().getClass()==BlackLightningSkill.class&&skill.getModes()==5;
    }
    private static Tuning tuning(Mob actor,ManasSkillInstance skill){
        var r=MysticLightningRoutes.lane(skill);
        if(r!=null)return MysticLightningRoutes.config(actor,skill,r)?new Tuning(r.mp,0D,r.radius,r.damage,0F,r.cd):null;
        var c=BlackLightningSkill.CONFIG;
        if(c==null)return null;
        double mp=c.magiculeCost,ap=((BlackLightningSkill)skill.getSkill()).getAuraCost(actor,skill,0);
        if(!Double.isFinite(mp)||mp<=0||mp>10_000||!Double.isFinite(ap)||ap<0||ap>10_000
            ||!Float.isFinite(c.defaultRange)||c.defaultRange<=0||c.defaultRange>8
            ||!Float.isFinite(c.defaultLightningDamage)||c.defaultLightningDamage<=0||c.defaultLightningDamage>100
            ||!Float.isFinite(c.defaultMagicDamage)||c.defaultMagicDamage<=0||c.defaultMagicDamage>100
            ||c.defaultCooldown<1||c.defaultCooldown>600)return null;
        return new Tuning(mp,ap,c.defaultRange,c.defaultLightningDamage,c.defaultMagicDamage,c.defaultCooldown);
    }
    private static LivingEntity ray(LivingEntity actor){return ObjectSelectionHelper.getTargetingEntity(actor,NATIVE_RAY,false,false);}
    private static boolean dry(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)&&level.getFluidState(pos).isEmpty();}
    private static boolean authority(ServerLevel level,Combat.FieldInput input){
        var actor=input.actor();var target=input.target();var skill=input.skill();
        if(!level.getServer().isSameThread()||!enabled(actor,skill)||!exact(skill)||actor.level()!=level||target.level()!=level
            ||level.getEntity(actor.getUUID())!=actor||level.getEntity(target.getUUID())!=target
            ||!Objects.equals(input.owner(),Combat.owner(actor))||!Combat.ordinaryMovementMob(actor)
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||!skill.canInteractSkill(actor)||skill.shouldRemove()
            ||actor.isShiftKeyDown()||actor.isPassenger()||actor.isInWaterOrBubble()||target.isInWaterOrBubble()
            ||!dry(level,target.blockPosition())
            ||NightmaresOgres.matches(actor)&&!NightmaresOgres.ownsSkillLane(ID))return false;
        // A disconnected/dead owner is not equivalent to an unowned mob.
        if(input.owner()!=null&&!(level.getEntity(input.owner()) instanceof LivingEntity owner&&owner.isAlive()&&!owner.isRemoved()))return false;
        var r=MysticLightningRoutes.lane(skill);if(r!=null&&!MysticLightningRoutes.live(actor,target,skill,r))return false;
        var s=SkillAPI.getSkillsFrom(actor);
        return s!=null&&s.getSkill(r==null?ID:skill.getSkillId()).orElse(null)==skill&&NativeOwnership.singleOwnerLane(input);
    }
    private static boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
        return target!=null&&actor.level() instanceof ServerLevel level
            &&authority(level,new Combat.FieldInput(actor,target,skill,Combat.owner(actor)))
            &&actor.distanceToSqr(target)<=range(skill)*range(skill)&&tuning(actor,skill)!=null;
    }
    private static Map<UUID,Long> leases(ServerLevel level){
        var leases=LEASES.computeIfAbsent(level,ignored->new HashMap<>());
        long now=level.getGameTime();
        leases.values().removeIf(end->end<=now||end-now>LIFE);
        return leases;
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance skill,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!eligible(actor,target,skill)||!(actor.level() instanceof ServerLevel level))return false;
        var input=Combat.activeBlackLightning(actor,target,skill,key);var tuning=tuning(actor,skill);
        if(input==null||tuning==null)return false;
        var leases=leases(level);
        if(leases.size()>=LIVE_LIMIT||leases.containsKey(actor.getUUID()))return false;
        var c=new Cast(input,key,tuning,level);
        if(c.mystic!=null&&(!MysticLightningRoutes.ready(actor,target,skill,c.mystic)||!MysticLightningRoutes.selection(actor,target,c.mystic)))return false;
        ACTIVE.set(c);
        try{
            boolean dispatched=nativePress.getAsBoolean();
            if(c.mystic==null)return c.inserted;
            if(!dispatched||!c.inserted||c.pending==null||skill.getCoolDown(0)!=c.nativeCooldown
                ||!live(c,skill,key,0)||!shape(c.pending,mark(c.pending)))return false;
            mark(c.pending).armed=true;return true;
        }catch(Declined ignored){return false;}
        finally{
            if(c.pending!=null&&!mark(c.pending).armed){leases.remove(actor.getUUID(),mark(c.pending).born+LIFE);c.pending.discard();}
            ACTIVE.remove();
        }
    }
    private static Cast scope(LivingEntity actor){var c=ACTIVE.get();return c!=null&&c.input.actor()==actor?c:null;}
    public static boolean scoped(LivingEntity actor){return scope(actor)!=null;}
    private static boolean live(Cast c,ManasSkillInstance skill,int key,int mode){
        var actor=c.input.actor();var target=c.input.target();
        return c.input.skill()==skill&&c.key==key&&mode==0&&authority(c.level,c.input)
            &&actor.distanceToSqr(target)<=range(skill)*range(skill)
            &&c.tuning.equals(tuning(actor,skill))&&Combat.activeBlackLightning(actor,target,skill,key)!=null;
    }
    public static boolean storageCall(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);
        if(c==null)return original.getAsBoolean();
        if(c.storing||c.input.skill()!=skill||c.key!=key||mode!=0)return false;
        c.storing=true;
        try{return original.getAsBoolean();}
        finally{c.storing=false;}
    }
    public static void nativeDispatch(LivingEntity actor,ManasSkillInstance skill,int key,int mode,Runnable original){
        var c=scope(actor);if(c==null){original.run();return;}
        if(!c.storing||c.dispatching||!live(c,skill,key,mode))return;
        c.dispatching=true;
        try{original.run();}finally{c.dispatching=false;}
    }
    public static boolean claim(LivingEntity actor,ManasSkillInstance skill,int key,int mode){
        var c=scope(actor);if(c==null)return true;
        if(!c.dispatching||c.entered||skill.onCoolDown(mode)||!live(c,skill,key,mode))return false;
        c.entered=true;return true;
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier original){
        var c=scope(actor);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.debitTried||!live(c,skill,key,mode))return true;
        if(c.mystic!=null){
            var a=c.input.actor();var t=c.input.target();
            if(!MysticLightningRoutes.ready(a,t,skill,c.mystic)||!MysticLightningRoutes.selection(a,t,c.mystic))return true;
            c.debitTried=true;var ep=TensuraStorages.getExistenceFrom(a);
            double mp=ep.getMagicule(),ap=ep.getAura();
            if(original.getAsBoolean())return true;
            c.debited=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-c.mystic.mp)<1e-6&&ap==ep.getAura();
            return !c.debited;
        }
        if(ray(actor)!=c.input.target())return true;
        c.debitTried=true;var exhausted=original.getAsBoolean();c.debited=!exhausted;return exhausted;
    }
    public static LivingEntity select(LivingEntity actor,ManasSkillInstance skill,int key,int mode,double range,
                                      boolean first,boolean second,Supplier<LivingEntity> original){
        var c=scope(actor);if(c==null)return original.get();
        if(!c.debited||c.selected||(c.mystic==null?range!=NATIVE_RAY:c.mystic.area||range!=30D)||first||second||!live(c,skill,key,mode))throw new Declined();
        var selected=original.get();
        if(selected!=c.input.target()||!live(c,skill,key,mode))throw new Declined();
        c.selected=true;return selected;
    }
    public static <T extends LivingEntity> List<T> areaSelect(LivingEntity actor,ManasSkillInstance i,int k,int m,
            Class<T> type,AABB bounds,Predicate<? super T> predicate,Function<Predicate<? super T>,List<T>> original){
        var c=scope(actor);if(c==null)return original.apply(predicate);
        AABB expected=actor.getBoundingBox().inflate(5D);
        if(c.mystic!=MysticLightningRoutes.Lane.DISSONANCE||!c.debited||c.selected||!live(c,i,k,m)
            ||!type.isInstance(c.input.target())||bounds.minX!=expected.minX||bounds.minY!=expected.minY||bounds.minZ!=expected.minZ
            ||bounds.maxX!=expected.maxX||bounds.maxY!=expected.maxY||bounds.maxZ!=expected.maxZ)throw new Declined();
        var t=type.cast(c.input.target());
        if(!bounds.intersects(t.getBoundingBox())||!MysticLightningRoutes.loaded(c.level,bounds))throw new Declined();
        var selected=original.apply(e->e==t&&predicate.test(e));
        if(selected.size()!=1||selected.getFirst()!=t||!live(c,i,k,m))throw new Declined();
        c.selected=true;return selected;
    }
    private static boolean shape(TensuraLightningBolt bolt,Mark m){
        var t=m.tuning;
        return (!m.normal()?bolt.getClass()==BlackLightningBolt.class
            :(m.thunder!=null&&m.thunder.purple?bolt.getClass().getName().equals(ScopedCoreThunder.PURPLE_BOLT)
              :bolt.getClass()==io.github.manasmods.tensura.entity.magic.lightning.LightningBolt.class)&&bolt.getCause()==null)
            &&bolt.level()==m.level&&bolt.getOwner()==m.input.actor()
            &&bolt.getMode()==0&&bolt.position().equals(m.origin)
            &&(m.orb==null?bolt.getSkill()==m.input.skill()
                :m.orbMetadata!=null&&bolt.getSkill()==m.orbMetadata&&m.orbMetadata.getSkill()==m.input.skill().getSkill()
                 &&ScopedThunderOrb.ID.equals(m.orbMetadata.getSkillId()))
            &&bolt.getRadius()==t.radius&&bolt.getTensuraDamage()==t.primary&&bolt.getSecondaryDamage()==t.secondary
            &&bolt.getMpCost()==t.mp&&bolt.getApCost()==t.ap&&bolt.getAdditionalVisual()==(m.orb!=null?2:m.thunder!=null?1:m.mystic==null?5:m.mystic.visual)
            &&!bolt.isInWaterOrBubble()
            &&(m.thunder!=null&&m.thunder.purple?bolt.isElementalAttack()&&bolt.getElement()==io.github.manasmods.tensura.ability.magic.Element.DARKNESS
                    :!bolt.isElementalAttack()&&bolt.getElement()==null)
            &&dry(m.level,bolt.blockPosition());
    }
    public static boolean spawn(Level level,Entity entity,LivingEntity actor,ManasSkillInstance skill,int key,int mode,BooleanSupplier add){
        var c=scope(actor);if(c==null)return add.getAsBoolean();
        if(c.insertionTried||!c.selected||!c.debited||c.level!=level||!live(c,skill,key,mode)||(c.mystic==null&&skill.getCoolDown(0)!=c.tuning.cooldown)
            ||!(entity instanceof TensuraLightningBolt bolt))return false;
        c.insertionTried=true;
        var mark=new Mark(c,c.input.target().position());
        if(!shape(bolt,mark)||(c.mystic==null?ray(actor)!=c.input.target()
            :!MysticLightningRoutes.selection(c.input.actor(),c.input.target(),c.mystic)))return false;
        var leases=leases(c.level);
        if(leases.size()>=LIVE_LIMIT||leases.putIfAbsent(actor.getUUID(),mark.born+LIFE)!=null)return false;
        if(!(bolt instanceof Carrier carrier)){leases.remove(actor.getUUID(),mark.born+LIFE);return false;}
        carrier.aci$blackLightningMark(mark);
        try{
            if(!add.getAsBoolean()||c.level.getEntity(bolt.getUUID())!=bolt||!shape(bolt,mark)||!live(c,skill,key,mode))return false;
            mark.armed=c.mystic==null;c.pending=bolt;c.inserted=true;return true;
        }finally{
            if(!c.inserted){leases.remove(actor.getUUID(),mark.born+LIFE);bolt.discard();}
        }
    }
    static boolean thunderRoom(ServerLevel w,Mob a){
        var tracked=leases(w);return tracked.size()<LIVE_LIMIT&&!tracked.containsKey(a.getUUID());
    }
    static boolean admitThunder(ScopedCoreThunder.Lease t,TensuraLightningBolt b,BooleanSupplier original){
        var w=t.world.get();var a=t.actor.get();var foe=t.foe.get();var i=t.skill.get();
        if(w==null||a==null||foe==null||i==null||t.revoked||!t.paid||!thunderRoom(w,a)||!(b instanceof Carrier carrier))return false;
        var m=new Mark(t,new Combat.FieldInput(a,foe,i,null),w);
        if(m.origin==null||!shape(b,m)||carrier.aci$blackLightningMark()!=null)return false;
        var tracked=leases(w);
        if(tracked.putIfAbsent(a.getUUID(),m.born+LIFE)!=null)return false;
        carrier.aci$blackLightningMark(m);
        boolean ok=false;
        try{ok=original.getAsBoolean()&&w.getEntity(b.getUUID())==b&&!b.isRemoved()&&shape(b,m)&&!t.revoked;return ok;}
        finally{if(!ok){tracked.remove(a.getUUID(),m.born+LIFE);b.discard();}}
    }
    static boolean armThunder(TensuraLightningBolt b,ScopedCoreThunder.Lease t){
        var m=mark(b);
        if(m==null||m.thunder!=t||b.isRemoved()||m.level.getEntity(b.getUUID())!=b
            ||!shape(b,m)||!ScopedCoreThunder.bodyLive(t))return false;
        m.armed=true;return true;
    }
    static void abortThunder(TensuraLightningBolt b,ScopedCoreThunder.Lease t){
        var m=mark(b);if(m!=null&&m.thunder==t&&!m.armed){
            leases(m.level).remove(m.input.actor().getUUID(),m.born+LIFE);b.discard();
        }
    }
    static boolean admitOrb(ScopedThunderOrb.Cast q,TensuraLightningBolt b,BooleanSupplier original){
        if(!ScopedThunderOrb.boltLive(q,b)||!thunderRoom(q.world,q.actor)||!(b instanceof Carrier carrier)
            ||carrier.aci$blackLightningMark()!=null)return false;
        var m=new Mark(q,b);if(!shape(b,m))return false;
        var room=leases(q.world);
        if(room.putIfAbsent(q.actor.getUUID(),m.born+LIFE)!=null)return false;
        carrier.aci$blackLightningMark(m);boolean ok=false;
        try{
            ok=original.getAsBoolean()&&q.world.getEntity(b.getUUID())==b&&!b.isRemoved()&&shape(b,m)&&ScopedThunderOrb.boltLive(q,b);
            m.armed=ok;return ok;
        }finally{if(!ok){room.remove(q.actor.getUUID(),m.born+LIFE);b.discard();}}
    }
    private static boolean bodyAuthority(Mark m){
        if(m.orb!=null)return ScopedThunderOrb.boltLive(m.orb,m.orb.bolt);
        if(m.thunder!=null)return ScopedCoreThunder.bodyLive(m.thunder);
        return authority(m.level,m.input)&&m.tuning.equals(tuning(m.input.actor(),m.input.skill()));
    }
    public static boolean cue(LivingEntity actor){var c=scope(actor);return c==null||c.inserted;}
    private static Mark mark(TensuraLightningBolt bolt){return ((Carrier)bolt).aci$blackLightningMark();}
    public static boolean marked(TensuraLightningBolt bolt){
        return mark(bolt)!=null||((Carrier)bolt).aci$blackLightningOrphan();
    }
    public static boolean skipTick(TensuraLightningBolt bolt,int nativeLife){
        var m=mark(bolt);
        if(m==null){
            if(!marked(bolt))return false;
            bolt.discard();return true;
        }
        if(!m.armed)return true;
        if(m.normal()&&nativeLife!=3&&nativeLife!=2){bolt.discard();return true;}
        long age=m.level.getGameTime()-m.born;
        if(nativeLife<=2){
            if(!m.observed&&m.attempted&&recipient(bolt,m.input.target()))
                Combat.blackLightningOutcome(m.input.actor(),m.input.target(),m.input.skill(),false);
            bolt.discard();return true;
        }
        if(age<0||age>=(m.normal()?3:LIFE)||bolt.isRemoved()||!shape(bolt,m)||!bodyAuthority(m)){
            bolt.discard();return true;
        }
        // Visual-only blocks vanilla hits and fire. Stopping before life=2 also blocks rod,
        // copper and strike game events, which ignore that flag.
        bolt.setVisualOnly(true);
        return false;
    }
    private static boolean recipient(TensuraLightningBolt bolt,Entity target){
        var m=mark(bolt);
        return m!=null&&m.armed&&!bolt.isRemoved()&&target==m.input.target()
            &&target.distanceToSqr(bolt)<m.tuning.radius*m.tuning.radius
            &&(m.orb!=null||m.thunder!=null||m.input.actor().distanceToSqr(target)<=range(m.input.skill())*range(m.input.skill()))
            &&shape(bolt,m)&&bodyAuthority(m);
    }
    public static <T extends LivingEntity> List<T> recipients(TensuraLightningBolt bolt,Class<T> type,AABB box,Predicate<? super T> nativeTest){
        var m=mark(bolt);
        if(m==null||!type.isInstance(m.input.target()))return List.of();
        T target=type.cast(m.input.target());
        return box.intersects(target.getBoundingBox())&&recipient(bolt,target)&&nativeTest.test(target)?List.of(target):List.of();
    }
    public static boolean impactCue(TensuraLightningBolt bolt,int life){
        if(!marked(bolt))return true;
        var m=mark(bolt);
        return m!=null&&life==(m.normal()?2:19)&&recipient(bolt,m.input.target());
    }
    public static boolean damage(TensuraLightningBolt bolt,Entity target,BooleanSupplier original){
        if(!marked(bolt))return original.getAsBoolean();
        var m=mark(bolt);
        if(m==null||m.hitting||!recipient(bolt,target))return false;
        m.hitting=true;
        try{return original.getAsBoolean();}
        finally{m.hitting=false;}
    }
    public static boolean allowHurt(Entity target,DamageSource source){
        if(!(source.getDirectEntity() instanceof TensuraLightningBolt bolt)||!marked(bolt))return true;
        var m=mark(bolt);
        return m!=null&&m.hitting&&!m.hurting&&source.getEntity()==m.input.actor()&&recipient(bolt,target)
            &&(!m.normal()||source instanceof TensuraDamageSource ds&&ds.tensura$getAbilityMode()==0
                &&(m.orb!=null?ds.tensura$getAbilityInstance()==m.orbMetadata
                    &&(source.is(TensuraDamageTypes.MAGIC_GENERIC)||source.is(TensuraDamageTypes.LIGHTNING))
                    :ds.tensura$getAbilityInstance()==m.input.skill()
                     &&source.is(m.thunder==null?TensuraDamageTypes.LIGHTNING
                                           :m.thunder.purple?ScopedCoreThunder.PURPLE_DAMAGE:TensuraDamageTypes.MAGIC_GENERIC)));
    }
    private static double spirit(LivingEntity target){
        var x=TensuraStorages.getExistenceFrom(target);
        return x==null?0:x.getSpiritualHealth();
    }
    public static boolean hurt(Entity target,DamageSource source,BooleanSupplier original){
        if(!(source.getDirectEntity() instanceof TensuraLightningBolt bolt)||!marked(bolt))return original.getAsBoolean();
        if(!allowHurt(target,source))return false;
        var m=mark(bolt);var living=m.input.target();
        float health=living.getHealth(),absorption=living.getAbsorptionAmount();double spirit=spirit(living);
        if(m.orb!=null){
            int type=source.is(TensuraDamageTypes.MAGIC_GENERIC)?1:2;
            if((m.orbComponents&type)!=0)return false;m.orbComponents|=type;
        }else if(m.normal()&&m.attempted)return false;
        m.hurting=true;m.attempted=true;
        boolean result;
        try{result=original.getAsBoolean();}finally{m.hurting=false;}
        if(!m.observed&&(living.getHealth()<health||living.getAbsorptionAmount()<absorption||spirit(living)<spirit||!living.isAlive())){
            m.observed=true;
            Combat.blackLightningOutcome(m.input.actor(),living,m.input.skill(),true);
        }
        return result;
    }
    private BlackLightningPress(){}
}
