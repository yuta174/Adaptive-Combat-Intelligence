package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public enum ScopedAspectualJails implements AciApi.Adapter {
    WATER("water_jail","io.github.manasmods.tensura.ability.magic.aspectual.water.WaterJailMagic",WaterJailEntity.class,60,3,80,40,25000,1000),
    AIR("airflow_shut","io.github.manasmods.tensura.ability.magic.aspectual.wind.AirflowShutMagic",AirJailEntity.class,100,5,200,20,3000,1300);
    private static final String WATER_CLASS_LITERAL="io.github.manasmods.tensura.ability.magic.aspectual.water.WaterJailMagic";
    private static final String AIR_CLASS_LITERAL="io.github.manasmods.tensura.ability.magic.aspectual.wind.AirflowShutMagic";
    public static final String WATER_SKILL=WATER_CLASS_LITERAL,AIR_SKILL=AIR_CLASS_LITERAL;
    public interface InputHook {}
    public interface BodyHook {}
    public interface AirHook {}
    public interface PartHook {}
    private static final String CIRCLE="MagicCircleID", BODY="BarrierID";
    private static final double TARGET_RANGE=20, ACI_RANGE=17;
    private final ResourceLocation id; private final String type;private final Class<? extends BarrierEntity> body;
    private final int ticks,life,period;private final float size;private final double cost,commit;
    ScopedAspectualJails(String path,String type,Class<? extends BarrierEntity> body,int ticks,float size,int life,int period,double cost,double commit){
        this.id=ResourceLocation.fromNamespaceAndPath("tensura",path);this.type=type;this.body=body;this.ticks=ticks;
        this.size=size;this.life=life;this.period=period;this.cost=cost;this.commit=commit;
    }
    private static final class Cast{
        final ScopedAspectualJails r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;final long start;
        Vec3 point;MagicCircle circle;BarrierEntity field;
        boolean entered,offered,first,attemptedSecond,second,revoked,armed;
        int tick=-1;boolean enteredHold;
        Cast(ScopedAspectualJails r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private record Hit(Cast cast,Entity field,LivingEntity target,Hit previous){}
    private static final ThreadLocal<Cast> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Hit> IMPACT=new ThreadLocal<>();
    private static final Map<Mob,Cast> PENDING=new IdentityHashMap<>();
    private static final Map<Entity,Cast> MARKS=new IdentityHashMap<>();
    private static final Set<Entity> RETIRED=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<Mob,Cast> FIELDS=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    static ScopedAspectualJails adapter(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof InputHook)||i.getModes()!=1||!Settings.scopedAspectualJails
            ||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||m.getDefaultCastTime()!=ticks||m.getCastingTime(i,a)!=ticks
            ||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0||m.isCastingBlocked(i,a))return false;
        var s=ConfigRegistry.getConfig(AspectualMagicConfig.class);
        if(this==WATER){
            var c=s.WaterJail;
            return c!=null&&c.castTime==60&&c.castTimeHold==40&&c.magiculeCost==25000D&&c.magiculeCostHold==1000D
                &&c.range==20D&&c.jailSize==3f&&c.magicDamage==100f&&c.bladeDamage==50f&&c.maxHold==120;
        }
        var c=s.AirflowShut;
        return c!=null&&c.castTime==100&&c.castTimeMastered==80&&c.castTimeHold==20&&c.magiculeCost==3000D
            &&c.magiculeCostHold==1300D&&c.range==20D&&c.sphereSize==5f&&c.sphereDuration==200&&c.silenceLevel==1&&c.silenceDuration==100;
    }
    private static boolean box(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
        BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean live(ScopedAspectualJails r,Mob a,Mob t,ManasSkillInstance i,boolean casting){
        if(r==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||t.level()!=w||a.getTarget()!=t||t.getTarget()!=a||TensuraGameRules.canSkillGrief(w)
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()
            ||a.distanceToSqr(t)>ACI_RANGE*ACI_RANGE||!a.hasLineOfSight(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(r.id).orElse(null)==i&&(!casting||r.config(a,i))
            &&box(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(12));
    }
    private boolean useful(Mob t){
        if(this!=AIR)return true;
        var b=SkillAPI.getSkillsFrom(t);
        return b!=null&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE))
            &&b.getLearnedSkills().stream().anyMatch(i->i.getSkill() instanceof Magic&&!i.isTemporarySkill()&&!i.isSubInstance()
                &&!i.shouldRemove()&&i.getMastery()>=0&&i.canInteractSkill(t));
    }
    private static boolean afforded(Mob a,double cost){
        var e=TensuraStorages.getExistenceFrom(a);
        if(e==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=cost+Math.max(1,max*.1);
    }
    private static boolean spare(ManasSkillInstance i){
        var n=i.getTag();return n==null||n.getInt(CIRCLE)==0&&n.getInt(BODY)==0;
    }
    private static boolean slot(Cast f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean ray(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();var end=eye.add(a.getViewVector(1f).scale(TARGET_RANGE));
        return box(w,new AABB(eye,end).inflate(2))&&ObjectSelectionHelper.getTargetingEntity(a,TARGET_RANGE,false,true)==t;
    }
    private static boolean anchored(Cast f){
        var n=f.i.getTag();
        return f.point!=null&&n!=null&&n.contains("circleX")&&n.contains("circleY")&&n.contains("circleZ")
            &&f.point.equals(new Vec3(n.getDouble("circleX"),n.getDouble("circleY"),n.getDouble("circleZ")))
            &&f.t.position().distanceToSqr(f.point)<=f.r.size*f.r.size*.36;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!live(r,a,t,i,true)||!r.useful(t))return false;
        var pending=PENDING.get(a);
        return pending!=null?pending.i==i&&!pending.revoked&&pending.t==t&&anchored(pending)
            &&afforded(a,r.cost+r.commit)
            :!FIELDS.containsKey(a)&&spare(i)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
                &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&afforded(a,r.cost+r.commit);
    }
    @Override public AciApi.Role role(){return this==AIR?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return ACI_RANGE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double priority(){return 72;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double base){return cost+commit;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,foe.getEyePosition());
        var p=PENDING.get(a);return p==null?ray(a,foe):p.t==t&&anchored(p);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(INPUT.get()!=null||PENDING.containsKey(a)||!(t instanceof Mob foe)||a.getTarget()!=t||!aim(a,t,i))return false;
        var f=new Cast(adapter(i),a,foe,i,key);if(!slot(f))return false;
        INPUT.set(f);NEXT.put(a,f.start+40);
        try{
            if(!nativePress.getAsBoolean()||!f.entered||f.revoked||!anchored(f)||!spare(i))return false;
            PENDING.put(a,f);return true;
        }catch(Declined|Combat.InputDeclined declined){return false;}
        finally{INPUT.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier nativeHold,Runnable release){
        var f=PENDING.get(a);
        if(f==null||INPUT.get()!=null||f.i!=i||f.t!=t||f.key!=key||tick!=f.tick+1||tick<0||tick>f.r.ticks
            ||!slot(f)||f.revoked||!anchored(f)||!live(f.r,a,f.t,i,true)||!i.canActivateSkill(a,0)||i.onCoolDown(0)||!afforded(a,f.r.cost+f.r.commit)){
            if(f!=null)end(f);return false;
        }
        f.tick=tick;f.enteredHold=false;INPUT.set(f);
        boolean keep=false;
        try{
            boolean nativeContinues=nativeHold.getAsBoolean();
            if(tick<f.r.ticks){keep=nativeContinues&&!f.revoked&&f.field==null&&!f.first&&!f.second;return keep;}
            if(nativeContinues&&!f.revoked&&f.first&&f.second&&f.field!=null&&postShape(f)){
                release.run();
                if(!f.revoked&&postShape(f)&&live(f.r,a,f.t,i,false)){
                    f.armed=true;FIELDS.put(a,f);
                    NEXT.put(a,f.w.getGameTime()+f.r.life+40);
                }
            }
            return false;
        }catch(Declined|Combat.InputDeclined declined){return false;}
        finally{
            INPUT.remove();
            if(!keep){
                PENDING.remove(a,f);
                if(!f.armed)end(f);
            }
        }
    }
    private static Cast frame(LivingEntity a,ManasSkillInstance i){var f=INPUT.get();return f!=null&&f.a==a&&f.i==i?f:null;}
    private static void foreignInput(LivingEntity a){
        if(!(a instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=INPUT.get();if(f!=null&&f.a==a){f.revoked=true;return;}
        var owned=PENDING.get(m);if(owned==null)owned=FIELDS.get(m);
        if(owned!=null)end(owned);
    }
    public static boolean nativePress(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a,i);
        if(f==null){foreignInput(a);return true;}
        if(f.tick!=-1||f.entered||f.key!=key||mode!=0||!slot(f))return false;
        f.entered=true;return true;
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var f=frame(a,i);
        if(f==null){foreignInput(a);return true;}
        if(f.tick!=tick||mode!=0||f.revoked||!f.entered||f.enteredHold||!slot(f)||!anchored(f))return false;
        f.enteredHold=true;return true;
    }
    public static LivingEntity selected(LivingEntity a,ManasSkillInstance i,LivingEntity actual){
        var f=frame(a,i);if(f==null)return actual;
        if(f.tick!=-1||!f.entered||f.point!=null||actual!=f.t||!live(f.r,f.a,f.t,f.i,true)||!ray(f.a,f.t))throw new Declined();
        f.point=f.t.position();return actual;
    }
    private static boolean scoped(Cast f,boolean physical){
        return f!=null&&f.tick>=0&&(!physical||f.tick==f.r.ticks)&&f.entered&&f.enteredHold&&!f.revoked&&slot(f)
            &&anchored(f)&&live(f.r,f.a,f.t,f.i,true);
    }
    public static boolean firstDebit(LivingEntity a,double ap,double mp,BooleanSupplier original){
        var f=INPUT.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(!scoped(f,true)||f.offered||f.first||f.field!=null||f.i.getOrCreateTag().getInt(BODY)!=0||!ownedCue(f)||ap!=0||mp!=f.r.cost||!afforded(f.a,f.r.cost+f.r.commit))return true;
        var e=TensuraStorages.getExistenceFrom(a);double before=e.getMagicule(),aura=e.getAura();
        f.offered=true;boolean fail=original.getAsBoolean();
        f.first=!fail&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-e.getMagicule()-mp)<1e-6&&e.getAura()==aura;
        return !f.first||!scoped(f,true)||f.i.getOrCreateTag().getInt(BODY)!=0||!ownedCue(f);
    }
    public static boolean firstHoldDebit(LivingEntity a,ManasSkillInstance i,double ap,double mp,BooleanSupplier original){
        var f=frame(a,i);if(f==null)return original.getAsBoolean();
        if(!scoped(f,true)||!f.first||f.attemptedSecond||f.field==null||!postShape(f)||ap!=0||mp!=f.r.commit||!afforded(f.a,f.r.commit))return true;
        var e=TensuraStorages.getExistenceFrom(a);double before=e.getMagicule(),aura=e.getAura();
        f.attemptedSecond=true;boolean fail=original.getAsBoolean();
        f.second=!fail&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-e.getMagicule()-mp)<1e-6&&e.getAura()==aura;
        return !f.second||!scoped(f,true);
    }
    private static Vec3 center(Cast f,boolean field){
        double dy=(double).2f+(field?(double)(f.r.size/-5f):0D);
        return f.point.add(0,dy,0);
    }
    private static boolean identity(Cast f,Entity e){
        if(!(e instanceof TensuraProjectile p)||e.level()!=f.w||p.getOwner()!=f.a||p.getMode()!=0)return false;
        var i=p.getSkill();
        return i!=null&&f.r.id.equals(i.getSkillId())&&i.getSkill()==f.i.getSkill();
    }
    public static boolean physicalBody(Level w,Entity e,BooleanSupplier original){
        var f=INPUT.get();if(f==null)return original.getAsBoolean();
        if(!(e instanceof BarrierEntity b)||b.getOwner()!=f.a)return original.getAsBoolean();
        if(w!=f.w||!scoped(f,true)||!f.first||f.field!=null||!identity(f,e)||e.getClass()!=f.r.body
            ||!atom(e.position(),center(f,true))||b.getLife()!=f.r.life||b.getSize()!=f.r.size/1.5f
            ||b.getApCost()!=0D||b.getMpCost()!=f.r.cost||!(e instanceof BodyHook)||f.r==AIR&&!(e instanceof AirHook)
            ||b.getDamage()!=(f.r==WATER?50f:0f)||f.i.getOrCreateTag().getInt(BODY)!=0)throw new Declined();
        f.field=b;MARKS.put(e,f);
        if(!AspectualJailBodyRules.arm(e))throw new Declined();
        if(!original.getAsBoolean()||e.isRemoved()||!scoped(f,true)){e.discard();throw new Declined();}
        return true;
    }
    public static boolean visualBody(Level w,Entity e,BooleanSupplier original){
        var f=INPUT.get();if(f==null||!(e instanceof MagicCircle c)||c.getOwner()!=f.a)return original.getAsBoolean();
        if(w!=f.w||!scoped(f,false)||!identity(f,e)||f.circle!=null&&!f.circle.isRemoved()
            ||c.getVariant()!=(f.r==WATER?MagicCircleVariant.WATER:MagicCircleVariant.WIND)
            ||!atom(e.position(),center(f,false))||c.getSize()!=f.r.size)throw new Declined();
        if(f.circle!=null)remove(f,f.circle);
        f.circle=c;MARKS.put(e,f);
        if(!original.getAsBoolean()||e.isRemoved()||!scoped(f,false)){e.discard();throw new Declined();}
        return true;
    }
    private static boolean ownedCue(Cast f){
        var tag=f.i.getTag();if(tag==null)return false;
        if(f.circle==null||f.circle.isRemoved())return tag.getInt(CIRCLE)==0;
        return MARKS.get(f.circle)==f&&f.w.getEntity(f.circle.getUUID())==f.circle&&tag.getInt(CIRCLE)==f.circle.getId();
    }
    private static boolean atom(Vec3 a,Vec3 b){return a.distanceToSqr(b)<1e-10;}
    private static boolean postShape(Cast f){
        var b=f.field;
        return b!=null&&!b.isRemoved()&&f.w.getEntity(b.getUUID())==b&&MARKS.get(b)==f&&identity(f,b)&&atom(b.position(),center(f,true))
            &&b.getTickEachHit()==f.r.period&&f.i.getOrCreateTag().getInt(BODY)==b.getId()&&b.getLife()==f.r.life
            &&(f.r==AIR||b.getSecondaryDamage()==100f);
    }
    public static boolean marked(Entity e){return MARKS.containsKey(e)||RETIRED.contains(e);}
    private static boolean active(Cast f){
        return f.armed&&!f.revoked&&FIELDS.get(f.a)==f&&postShape(f)&&live(f.r,f.a,f.t,f.i,false)
            &&f.field.getAge()<f.r.life;
    }
    public static boolean allow(Entity e,Entity target){
        var f=MARKS.get(e);return f==null?!RETIRED.contains(e):e==f.field&&target==f.t&&active(f);
    }
    public static boolean water(Entity e){var f=MARKS.get(e);return f!=null&&f.field==e&&f.r==WATER;}
    public static boolean air(Entity e){var f=MARKS.get(e);return f!=null&&f.field==e&&f.r==AIR;}
    public static boolean airTarget(Entity body,LivingEntity t){return !marked(body)||air(body)&&allow(body,t);}
    public static void withBody(Entity body,LivingEntity t,Runnable original){
        var f=MARKS.get(body);if(f==null){if(!RETIRED.contains(body))original.run();return;}if(!allow(body,t))return;
        var old=IMPACT.get();IMPACT.set(new Hit(f,body,t,old));try{original.run();}finally{if(old==null)IMPACT.remove();else IMPACT.set(old);}
    }
    public static boolean withBody(Entity body,LivingEntity t,BooleanSupplier original){
        var f=MARKS.get(body);if(f==null)return !RETIRED.contains(body)&&original.getAsBoolean();if(!allow(body,t))return false;
        var old=IMPACT.get();IMPACT.set(new Hit(f,body,t,old));try{return original.getAsBoolean();}finally{if(old==null)IMPACT.remove();else IMPACT.set(old);}
    }
    public static boolean damageSource(Entity body,LivingEntity t,DamageSource s){
        var f=MARKS.get(body);if(f==null)return !RETIRED.contains(body);
        return allow(body,t)&&s!=null&&s.getEntity()==f.a&&s.getDirectEntity()==body
            &&(s.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.WATER_BLADE)
                ||s.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.WATER_ELEMENTAL))
            &&s instanceof TensuraDamageSource ts&&ts.tensura$getAbilityInstance()!=null
            &&ts.tensura$getAbilityInstance().getSkill()==f.i.getSkill()&&ts.tensura$getAbilityMode()==0;
    }
    public static boolean attackWrite(Entity t,DamageSource s){
        var h=IMPACT.get();
        if(h==null){var direct=s==null?null:s.getDirectEntity();return direct==null||!marked(direct);}
        if(s==null||s.getDirectEntity()!=h.field)return s==null||s.getDirectEntity()==null||!marked(s.getDirectEntity());
        return h.target==t&&damageSource(h.field,h.target,s);
    }
    public static boolean silence(Entity field,LivingEntity t,net.minecraft.world.effect.MobEffectInstance effect,Entity owner,ManasSkill ability,int mode,BooleanSupplier original){
        if(!marked(field))return original.getAsBoolean();
        var f=MARKS.get(field);
        return f!=null&&f.r==AIR&&allow(field,t)&&owner==f.a&&ability==f.i.getSkill()&&mode==0
            &&effect.is(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE))
            &&ScopedNightmareHybridStatus.runSourcedTyped(f,f.a,t,ability,mode,effect,100,0,()->allow(field,t),original);
    }
    public static boolean retireIfInvalid(Entity e){
        var f=MARKS.get(e);if(f==null)return RETIRED.contains(e);
        if(e==f.field&&active(f)||e==f.circle&&!e.isRemoved()&&(active(f)||PENDING.get(f.a)==f&&!f.revoked))return false;
        end(f);return true;
    }
    public static void retire(Entity e){var f=MARKS.get(e);if(f!=null)end(f);}
    private static void clear(Cast f,String key,Entity e){
        var n=f.i.getTag();
        if(e!=null&&n!=null&&MARKS.get(e)==f&&n.getInt(key)==e.getId()){n.remove(key);f.i.markDirty();}
    }
    private static void remove(Cast f,Entity e){
        if(e==null||MARKS.get(e)!=f)return;
        if(e==f.circle)clear(f,CIRCLE,e);
        if(e==f.field)clear(f,BODY,e);
        RETIRED.add(e);MARKS.remove(e,f);
        if(!e.isRemoved())e.discard();
    }
    private static void end(Cast f){
        f.revoked=true;PENDING.remove(f.a,f);FIELDS.remove(f.a,f);
        remove(f,f.circle);remove(f,f.field);
        ScopedNightmareHybridStatus.revoke(f);
    }
    static boolean busy(Mob a){return PENDING.containsKey(a)||FIELDS.containsKey(a);}
    static void abandon(Mob a){var f=PENDING.get(a);if(f!=null&&!f.armed)end(f);}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var bag=new LinkedHashSet<Cast>();bag.addAll(PENDING.values());bag.addAll(FIELDS.values());
        var f=INPUT.get();if(f!=null)bag.add(f);
        for(var x:bag)if(e.getEntity()==x.a&&e.getNewAboutToBeSetTarget()!=x.t||e.getEntity()==x.t&&e.getNewAboutToBeSetTarget()!=x.a)x.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var bag=new LinkedHashSet<Cast>();bag.addAll(PENDING.values());bag.addAll(FIELDS.values());
        for(var f:bag)if(f.a==e.getEntity()||f.t==e.getEntity()||f.field==e.getEntity())end(f);
            else if(f.circle==e.getEntity())remove(f,f.circle);
    }
    static void post(ServerTickEvent.Post event){
        for(var f:new ArrayList<>(PENDING.values()))
            if(f.w.getServer()==event.getServer()&&(f.revoked||f.w.getGameTime()-f.start>f.r.ticks+5||!live(f.r,f.a,f.t,f.i,true)))end(f);
        for(var f:new ArrayList<>(FIELDS.values()))if(f.w.getServer()==event.getServer()&&!active(f))end(f);
    }
    static void stopped(ServerStoppedEvent event){
        PENDING.values().removeIf(f->f.w.getServer()==event.getServer());FIELDS.values().removeIf(f->f.w.getServer()==event.getServer());
        for(var f:new LinkedHashSet<>(MARKS.values()))if(f.w.getServer()==event.getServer())end(f);
        NEXT.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==event.getServer());
    }
}