package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Exact caster-centered native Blizzard body and original only; no Chill/cadence correction. */
public enum ScopedBlizzardFields implements AciApi.Adapter {
    ICE("ice_blizzard","io.github.manasmods.tensura.ability.magic.aspectual.ice.IceBlizzardMagic",30_000,17.5f,60,100,0,200),
    SPIRIT("blizzard","io.github.manasmods.tensura.ability.magic.spiritual.water.BlizzardMagic",50_000,15f,2000,20,30,0);
    public static final String ICE_SKILL="io.github.manasmods.tensura.ability.magic.aspectual.ice.IceBlizzardMagic";
    public static final String SPIRIT_SKILL="io.github.manasmods.tensura.ability.magic.spiritual.water.BlizzardMagic";
    public interface InputHook {}
    public interface BodyHook {}
    private static final int CAST=160;
    private static final double RANGE=12D;
    private static final String BODY="BarrierID",CIRCLE="MagicCircleID";
    private final ResourceLocation id;private final String type;
    private final double mp;private final float radius,p1,p2;private final int life,period;
    ScopedBlizzardFields(String path,String type,double mp,float radius,int life,int period,float p1,float p2){
        this.id=ResourceLocation.fromNamespaceAndPath("tensura",path);this.type=type;this.mp=mp;this.radius=radius;
        this.life=life;this.period=period;this.p1=p1;this.p2=p2;
    }
    private static final class Run {
        final ScopedBlizzardFields r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;final long start;
        MagicCircle cue;BlizzardEntity field;Vec3 spawn;
        int tick=-1;boolean pressed,held,releasing,dispatch,entered,attempted,paid,armed,revoked;
        Run(ScopedBlizzardFields r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;this.w=(ServerLevel)a.level();this.start=w.getGameTime();
        }
    }
    private static final Map<Mob,Run> PENDING=new IdentityHashMap<>(),FIELDS=new IdentityHashMap<>();
    private static final Map<Entity,Run> MARKS=new IdentityHashMap<>();
    private static final Set<Entity> RETIRED=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Run> INPUT=new ThreadLocal<>(),CONTACT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    static ScopedBlizzardFields adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof InputHook)||i.getModes()!=1||!Settings.scopedBlizzardFields||!Settings.enabled||!Settings.verifiedDefaults
            ||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.type.equals(i.getSkill().getClass().getName())&&r.id.equals(i.getSkillId()))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i,boolean before){
        if(!(i.getSkill() instanceof Magic m)||m.getDefaultCastTime()!=CAST||m.getMagiculeCost(a,i,0)!=mp||m.getAuraCost(a,i,0)!=0
            ||before&&(m.getCastingTime(i,a)!=CAST||m.isCastingBlocked(i,a)))return false;
        if(this==ICE){
            var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).IceBlizzard;
            return c!=null&&c.castTime==160&&c.castTimeHold==100&&c.magiculeCost==30_000D&&c.magiculeCostHold==5000D
                &&c.blizzardDamage==200f&&c.blizzardRadius==17.5f&&c.chillLevel==2&&c.chillDuration==600
                &&c.blizzardDamageHold==80f&&c.chillLevelHold==1&&c.chillDurationHold==300&&c.maxHold==3&&c.maxHoldMastered==5;
        }
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).Blizzard;
        var spirit=TensuraStorages.getSpiritFrom(a);
        return m instanceof SpiritualMagic s&&s.getElemental()==Element.WATER&&s.getLevel()==SpiritualMagic.SpiritLevel.GREATER
            &&spirit!=null&&spirit.getSpiritLevelId(Element.WATER)>=SpiritualMagic.SpiritLevel.GREATER.getId()
            &&c!=null&&c.castTime==160&&c.castTimeMastered==160&&c.magiculeCost==50_000D&&c.blizzardDamage==30f
            &&c.blizzardRadius==15f&&c.chillDuration==120&&c.blizzardDuration==2000&&c.blizzardDurationMastered==3200
            &&c.icicleDamage==250f&&c.icicleCooldown==10;
    }
    private static boolean area(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
        BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean dry(ServerLevel w){return !w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&!TensuraGameRules.canSkillGrief(w);}
    private static boolean hostile(ScopedBlizzardFields r,Mob a,Mob t,ManasSkillInstance i,boolean before){
        if(r==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!dry(w)||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||a.distanceToSqr(t)>RANGE*RANGE||!a.hasLineOfSight(t)||Math.abs(a.getY()-t.getY())>2
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||!i.canInteractSkill(a)||!r.config(a,i,before))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(r.id).orElse(null)==i&&area(w,a.getBoundingBox().inflate(r.radius+4));
    }
    private static boolean budget(Mob a,ScopedBlizzardFields r){
        var e=TensuraStorages.getExistenceFrom(a);if(e==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=r.mp+Math.max(1D,.1D*max);
    }
    private static boolean vacant(ScopedBlizzardFields r,Mob a){
        if(!(a.level() instanceof ServerLevel w))return false;
        var search=a.getBoundingBox().inflate(r.radius*2+2);
        return area(w,search)&&w.getEntitiesOfClass(BlizzardEntity.class,search,b->b.getOwner()==a).isEmpty();
    }
    private static boolean spare(ManasSkillInstance i){var n=i.getTag();return n==null||n.getInt(BODY)==0&&n.getInt(CIRCLE)==0;}
    private static boolean slot(Run f){var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!hostile(r,a,t,i,true)||!budget(a,r))return false;
        var f=PENDING.get(a);
        return f!=null?f.i==i&&f.t==t&&!f.revoked
            :!FIELDS.containsKey(a)&&spare(i)&&vacant(r,a)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
                &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return RANGE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public double priority(){return 72;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(INPUT.get()!=null||PENDING.containsKey(a)||!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        var f=new Run(adapter(i),a,foe,i,key);if(!slot(f))return false;
        INPUT.set(f);NEXT.put(a,f.start+80);
        try{
            if(!original.getAsBoolean()||!f.pressed||!spare(i)||f.revoked)return false;
            PENDING.put(a,f);return true;
        }catch(Declined|Combat.InputDeclined denied){return false;}
        finally{INPUT.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHold,Runnable nativeRelease){
        var f=PENDING.get(a);
        if(f==null||INPUT.get()!=null||f.i!=i||f.t!=t||f.key!=key||tick!=f.tick+1||tick<0||tick>CAST||!slot(f)||f.revoked
            ||!hostile(f.r,a,f.t,i,true)||!budget(a,f.r)||!i.canActivateSkill(a,0)||i.onCoolDown(0)){
            if(f!=null)end(f);return false;
        }
        f.tick=tick;f.held=false;INPUT.set(f);
        boolean keep=false;
        try{
            if(tick<CAST){keep=nativeHold.getAsBoolean()&&f.held&&!f.revoked&&!f.paid&&f.field==null;return keep;}
            if(f.r==ICE&&(!nativeHold.getAsBoolean()||!f.held||!f.paid||!currentBody(f)))return false;
            f.releasing=true;nativeRelease.run();
            if(f.entered&&f.paid&&!f.revoked&&currentBody(f)&&f.field.getAge()==(f.r==ICE?-20:0)&&hostile(f.r,a,f.t,i,false)
                &&(f.r!=ICE||i.getCoolDown(0)==60)){
                FIELDS.put(a,f);f.armed=true;NEXT.put(a,f.w.getGameTime()+f.r.life+64);
            }
            return false;
        }catch(Declined|Combat.InputDeclined refused){return false;}
        finally{INPUT.remove();if(!keep){PENDING.remove(a,f);if(!f.armed)end(f);}}
    }
    private static Run frame(LivingEntity a,ManasSkillInstance i){var f=INPUT.get();return f!=null&&f.a==a&&f.i==i?f:null;}
    private static void foreign(LivingEntity a){
        if(!(a instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var mark=INPUT.get();if(mark!=null&&mark.a==a){mark.revoked=true;return;}
        var f=PENDING.get(m);if(f==null)f=FIELDS.get(m);if(f!=null)end(f);
    }
    public static boolean nativePress(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a,i);if(f==null){foreign(a);return true;}
        if(f.tick!=-1||f.pressed||key!=f.key||mode!=0||!slot(f))return false;
        f.pressed=true;return true;
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int ticks,int mode){
        var f=frame(a,i);if(f==null){foreign(a);return true;}
        if(f.tick!=ticks||f.held||f.releasing||mode!=0||f.revoked||!slot(f))return false;
        f.held=true;return true;
    }
    public static boolean scopedRelease(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a&&f.releasing;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable original){
        var f=frame(a,i);
        if(f==null||!f.releasing||f.revoked||f.dispatch||f.entered||ticks!=CAST||f.tick!=CAST||f.key!=key||mode!=0
            ||!slot(f)||!hostile(f.r,f.a,f.t,i,true))throw new Declined();
        f.dispatch=true;try{original.run();}finally{f.dispatch=false;}
    }
    public static boolean nativeRelease(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode){
        var f=frame(a,i);if(f==null){foreign(a);return true;}
        if(!f.releasing||!f.dispatch||f.entered||f.revoked||ticks!=CAST||f.tick!=CAST||f.key!=key||mode!=0
            ||!slot(f)||f.r==ICE&&(!f.paid||!currentBody(f)))return false;
        f.entered=true;return true;
    }
    public static boolean activeNativeBlizzard(LivingEntity a,boolean actual){
        var f=INPUT.get();if(f==null||f.a!=a)return actual;
        if(f.r!=SPIRIT||actual||!vacant(f.r,f.a))throw new Declined();
        return false;
    }
    private static boolean during(Run f,boolean commit){
        return f!=null&&f.tick>=0&&(!commit||f.tick==CAST)&&f.pressed&&!f.revoked
            &&(f.held&&!f.releasing||f.dispatch&&f.r==SPIRIT)&&slot(f)&&hostile(f.r,f.a,f.t,f.i,true);
    }
    private static boolean pay(Run f,BooleanSupplier original){
        if(!during(f,true)||f.attempted||f.field!=null||!vacant(f.r,f.a)||!budget(f.a,f.r)
            ||f.i.getOrCreateTag().getInt(BODY)!=0)return true;
        var b=TensuraStorages.getExistenceFrom(f.a);double before=b.getMagicule(),ap=b.getAura();
        f.attempted=true;f.paid=!original.getAsBoolean()&&b==TensuraStorages.getExistenceFrom(f.a)
            &&Math.abs(before-b.getMagicule()-f.r.mp)<1e-6&&b.getAura()==ap;
        return !f.paid||!during(f,true)||f.i.getOrCreateTag().getInt(BODY)!=0;
    }
    public static boolean iceDebit(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        return f.r!=ICE||f.releasing||ap!=0D||mp!=f.r.mp||pay(f,original);
    }
    public static boolean spiritDebit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        return f.i!=i||f.r!=SPIRIT||mode!=0||!f.entered||pay(f,original);
    }
    public static boolean forbiddenAncillary(LivingEntity a,BooleanSupplier original){
        var f=INPUT.get();return f!=null&&f.a==a||original.getAsBoolean();
    }
    private static boolean same(Vec3 a,Vec3 b){return a.distanceToSqr(b)<1e-9;}
    private static boolean identity(Run f,Entity e){
        if(!(e instanceof TensuraProjectile p)||e.level()!=f.w||p.getOwner()!=f.a||p.getMode()!=0||p.getApCost()!=0D||p.getMpCost()!=f.r.mp)return false;
        var i=p.getSkill();return i!=null&&f.r.id.equals(i.getSkillId())&&i.getSkill()==f.i.getSkill();
    }
    private static Vec3 bodyCenter(Run f){return f.a.position().add(0,f.r==SPIRIT?f.a.getBbHeight()/2f-f.r.radius:-f.r.radius,0);}
    private static boolean initial(Run f,BlizzardEntity b){
        return isShape(f,b)&&b.getLife()==f.r.life&&b.getAge()==0&&b.getTickEachHit()==20&&b.getDamage()==f.r.p1
            &&b.getSecondaryDamage()==0f&&same(b.position(),bodyCenter(f))
            &&(f.r==SPIRIT?b.isFollowOwner()&&markedTemplate(f,b):!b.isFollowOwner()&&b.getMobEffect()==null);
    }
    private static boolean isShape(Run f,BlizzardEntity b){
        return b.getClass()==BlizzardEntity.class&&b instanceof BodyHook&&identity(f,b)&&b.getSize()==f.r.radius
            &&b.getBurnTicks()==0&&b.getKnockForce()==0f&&b.isElementalAttack()&&b.getHeight()==0f
            &&b.getElement()==(f.r==SPIRIT?Element.WATER:null)&&!b.shouldCreateParts()&&!b.shouldPush()
            &&b.parts!=null&&b.parts.length==6;
    }
    private static boolean markedTemplate(Run f,BlizzardEntity b){
        var status=b.getMobEffect();
        return status!=null&&status.is(TensuraMobEffects.getReference(TensuraMobEffects.CHILL))
            &&(f.r==SPIRIT?status.getDuration()==120&&status.getAmplifier()==1&&b.isEffectStack()
                :status.getDuration()==2&&status.getAmplifier()==255&&!b.isEffectStack());
    }
    public static boolean body(Level w,Entity e,boolean direct,BooleanSupplier original){
        var f=INPUT.get();if(f==null)return original.getAsBoolean();
        if(!(e instanceof TensuraProjectile p)||p.getOwner()!=f.a)return original.getAsBoolean();
        if(!(p instanceof BlizzardEntity b)||w!=f.w||direct!=(f.r==SPIRIT)||!during(f,true)||!f.paid||f.field!=null
            ||!initial(f,b)||f.i.getOrCreateTag().getInt(BODY)!=0||!vacant(f.r,f.a))throw new Declined();
        f.spawn=b.position();f.field=b;MARKS.put(b,f);
        b.blocksBuilding=false;
        for(var face:b.parts){
            if(face==null||face.getBarrier()!=b)throw new Declined();
            face.blocksBuilding=false;
        }
        if(!original.getAsBoolean()||b.isRemoved()||!during(f,true))throw new Declined();
        return true;
    }
    public static boolean cue(Level w,Entity e,BooleanSupplier original){
        var f=INPUT.get();if(f==null||!(e instanceof MagicCircle c)||c.getOwner()!=f.a)return original.getAsBoolean();
        if(f.r!=ICE||w!=f.w||!during(f,false)||f.cue!=null&&!f.cue.isRemoved()||!identity(f,c)
            ||c.getSize()!=f.r.radius/2||c.getLife()!=25||c.getVariant()!=MagicCircleVariant.ICE
            ||!same(c.position(),f.a.getEyePosition()))throw new Declined();
        if(f.cue!=null)remove(f,f.cue);
        f.cue=c;MARKS.put(c,f);
        if(!original.getAsBoolean()||c.isRemoved()||!during(f,false))throw new Declined();
        return true;
    }
    private static boolean currentBody(Run f){
        var b=f.field;
        return b!=null&&!b.isRemoved()&&MARKS.get(b)==f&&f.w.getEntity(b.getUUID())==b&&isShape(f,b)&&b.getLife()==f.r.life
            &&b.getTickEachHit()==f.r.period&&b.getDamage()==f.r.p1&&b.getSecondaryDamage()==f.r.p2&&markedTemplate(f,b)
            &&(f.r==ICE?!b.isFollowOwner()&&same(b.position(),f.spawn)&&f.i.getOrCreateTag().getInt(BODY)==b.getId()
                :b.isFollowOwner()&&f.i.getOrCreateTag().getInt(BODY)==0
                    &&b.position().distanceToSqr(bodyCenter(f))<=4D)
            &&area(f.w,b.getBoundingBox().inflate(2));
    }
    private static boolean active(Run f){
        return f.armed&&!f.revoked&&FIELDS.get(f.a)==f&&hostile(f.r,f.a,f.t,f.i,false)&&currentBody(f)
            &&f.field.getAge()>= (f.r==ICE?-20:0)&&f.field.getAge()<=f.r.life&&f.w.getGameTime()-f.start<=CAST+f.r.life+64;
    }
    public static boolean marked(Entity e){return MARKS.containsKey(e)||RETIRED.contains(e);}
    public static boolean field(Entity e){return e!=null&&e.getClass()==BlizzardEntity.class&&marked(e);}
    public static boolean allow(Entity body,Entity target){
        var f=MARKS.get(body);return f==null?!RETIRED.contains(body):body==f.field&&target==f.t&&active(f);
    }
    public static void apply(Entity body,LivingEntity t,Runnable original){
        var f=MARKS.get(body);if(f==null){if(!RETIRED.contains(body))original.run();return;}
        var b=f.field;
        if(CONTACT.get()!=null||b==null||!allow(body,t)||b.getAge()<b.getDelayHitTime()||b.getAge()%f.r.period!=0
            ||!b.getBoundingBox().intersects(t.getBoundingBox()))return;
        CONTACT.set(f);try{original.run();}finally{CONTACT.remove();}
    }
    public static boolean withContact(Entity e,Entity t,float damage,float scale,BooleanSupplier original){
        if(!marked(e))return original.getAsBoolean();
        var f=CONTACT.get();
        return f!=null&&f.field==e&&t==f.t&&allow(e,t)&&damage==f.r.p1&&scale==.1f&&original.getAsBoolean();
    }
    public static boolean damage(Entity t,DamageSource s){
        var direct=s==null?null:s.getDirectEntity();if(direct==null||!marked(direct))return true;
        var f=CONTACT.get();
        return f!=null&&f.field==direct&&t==f.t&&allow(direct,t)&&s.getEntity()==f.a&&s.is(TensuraDamageTypes.ICE_ELEMENTAL)
            &&s instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()!=null
            &&x.tensura$getAbilityInstance().getSkill()==f.i.getSkill()&&x.tensura$getAbilityMode()==0;
    }
    public static boolean admitStatus(Entity body,BooleanSupplier original){
        // Pinned Barrier.tick calls applyEffect only on age%period==0; this provider direct Chill call needs residue 5.
        // Fail closed on an impossible foreign/non-tick invocation, never fabricate a reachable Chill or repair provider timing.
        return !marked(body)&&original.getAsBoolean();
    }
    public static boolean retireIfInvalid(Entity e){
        var f=MARKS.get(e);if(f==null)return RETIRED.contains(e);
        if(e==f.field&&active(f)||e==f.cue&&!e.isRemoved()&&(active(f)||PENDING.get(f.a)==f&&!f.revoked))return false;
        end(f);return true;
    }
    private static void remove(Run f,Entity e){
        if(e==null||MARKS.get(e)!=f)return;
        var tag=f.i.getTag();String key=e==f.field?BODY:CIRCLE;
        if(tag!=null&&tag.getInt(key)==e.getId()){tag.remove(key);f.i.markDirty();}
        RETIRED.add(e);MARKS.remove(e,f);if(!e.isRemoved())e.discard();
    }
    private static void end(Run f){
        f.revoked=true;PENDING.remove(f.a,f);FIELDS.remove(f.a,f);remove(f,f.cue);remove(f,f.field);
    }
    private static Set<Run> runs(){var f=new LinkedHashSet<Run>(PENDING.values());f.addAll(FIELDS.values());var input=INPUT.get();if(input!=null)f.add(input);return f;}
    static boolean busy(Mob a){return PENDING.containsKey(a)||FIELDS.containsKey(a);}
    static void abandon(Mob a){var f=PENDING.get(a);if(f!=null&&!f.armed)end(f);}
    static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:runs())if(event.getEntity()==f.a&&event.getNewAboutToBeSetTarget()!=f.t
            ||event.getEntity()==f.t&&event.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:runs())if(event.getEntity()==f.a||event.getEntity()==f.t||event.getEntity()==f.field)end(f);
            else if(event.getEntity()==f.cue)remove(f,f.cue);
    }
    static void post(ServerTickEvent.Post event){
        for(var f:runs())if(f.w.getServer()==event.getServer()){
            if(f.revoked||FIELDS.get(f.a)==f&&!active(f)
                ||PENDING.get(f.a)==f&&(!hostile(f.r,f.a,f.t,f.i,true)||f.w.getGameTime()-f.start>CAST+5))end(f);
        }
    }
    static void stopped(ServerStoppedEvent event){
        for(var f:runs())if(f.w.getServer()==event.getServer())end(f);
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==event.getServer());
    }
}