package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import com.github.hvnbael.trnightmare.feature.spellcraft.*;
import com.github.hvnbael.trnightmare.registry.magic.CustomSpellMagics;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/**
 * One learned inscription, one immutable design snapshot and one native release.
 * These are real CustomSpellMagic instances, never the subordinate teaching list.
 * The provider owns unlocks, the quote, the chant, unison, debit and effects.
 */
public enum ScopedInscribedBursts implements AciApi.Adapter {
    SHIELD(AciApi.Role.BUFF), MEND(AciApi.Role.HEAL), STRIKE(AciApi.Role.DAMAGE), DART(AciApi.Role.DAMAGE);
    public static final String ROOT="com.github.hvnbael.trnightmare.feature.spellcraft.";
    public interface InputHook {}
    public interface BodyHook {}
    private static final String TAG="spellcraft_design";
    private final AciApi.Role role;
    ScopedInscribedBursts(AciApi.Role role){this.role=role;}
    private record Price(int ticks,int cooldown,double cost,float power,float radius,float duration,int ward,float speed,float size,float range){}
    private static final class Plan {
        final WeakReference<ManasSkillInstance> learned;
        final WeakReference<Mob> enemy;
        final CompoundTag inscription;
        final long start;
        final int key;
        final Price price;
        final ScopedInscribedBursts route;
        boolean selected,pressed,revoked;
        Plan(ScopedInscribedBursts route,Mob a,Mob t,ManasSkillInstance i,int key,Price price){
            this.route=route;this.price=price;this.key=key;start=a.level().getGameTime();
            learned=new WeakReference<>(i);enemy=new WeakReference<>(t);inscription=i.getTag().getCompound(TAG).copy();
        }
        boolean same(Mob a,ManasSkillInstance i,int slot){
            long now=a.level().getGameTime();
            return !revoked&&key==slot&&learned.get()==i&&enemy.get()!=null&&enemy.get()==a.getTarget()&&
                now>=start&&now-start<=price.ticks+3&&i.getTag()!=null&&inscription.equals(i.getTag().getCompound(TAG))
                &&price.equals(route.price(a,i));
        }
    }
    private static final WeakHashMap<Mob,Plan> PLANS=new WeakHashMap<>();
    private static final class Call {
        final Plan plan;
        final Mob a,t;
        final ManasSkillInstance i;
        final boolean release;
        boolean entered,attempted,paid,cast,applied;
        Entity body;
        Object context;
        Call(Plan plan,Mob a,ManasSkillInstance i,boolean release){
            this.plan=plan;this.a=a;t=plan.enemy.get();this.i=i;this.release=release;
        }
        boolean bound(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return t!=null&&t==a.getTarget()&&bar!=null&&bar.isAbilityInActivePreset(plan.key,i.getSkill(),0)
                &&PLANS.get(a)==plan&&plan.same(a,i,plan.key);
        }
    }
    private static final ThreadLocal<Call> INPUT=new ThreadLocal<>();
    private static final class Decline extends RuntimeException { Decline(){super(null,null,false,false);} }

    // Optional linkage is limited to this nested class and profile-gated mixins.
    private static final class Native {
        static ScopedInscribedBursts match(ManasSkillInstance i){
            if(i.getSkill().getClass()!=CustomSpellMagic.class)return null;
            var magic=(CustomSpellMagic)i.getSkill();int n=magic.slot();var family=magic.family();
            if(n<1||n>10||family==null||CustomSpellMagics.PER_FAMILY!=10||
                !i.getSkillId().getPath().equals("spell_"+family.id()+"_"+n)||
                CustomSpellMagics.slots(family).get(n-1).get()!=magic)return null;
            var d=CustomSpellMagic.design(i);
            if(d==null||d.school==null||d.element==null||SpellFamily.of(d.school)!=family||
                (d.school!=SpellSchool.ASPECTUAL&&d.school!=SpellSchool.SPIRITUAL&&d.school!=SpellSchool.HOLY)||
                !d.school.elements().contains(d.element)||
                d.level<1||d.level>5||d.spellcraftShape||d.technique!=null||d.awakened||d.construct!=0||
                !d.modifiers.isEmpty()||!d.options.isEmpty()||!d.tuning.isEmpty()||!d.resolvedModifiers().isEmpty()||
                CustomSpellMagic.paysStardust(d)||!d.saveForSkill().equals(i.getTag().getCompound(TAG)))return null;
            if(d.form==SpellForm.PROJECTILE&&d.anchor==SpellAnchor.NATURAL&&d.type==SpellType.OFFENSIVE
                &&BodyHook.class.isAssignableFrom(SpellcraftProjectile.class))return DART;
            if(d.form!=SpellForm.BURST||d.anchor!=SpellAnchor.SELF)return null;
            if(d.type==SpellType.SUPPORTIVE)return MEND;
            if(d.type==SpellType.DEFENSIVE)return SHIELD;
            if(d.type==SpellType.OFFENSIVE)return STRIKE;
            return null;
        }
        static Price plain(CompiledSpell x){
            if(x==null||x.channel!=0||x.echo!=0||x.fall!=0||x.overcast||x.spellcraft||x.explode!=0||x.hexer!=0||
                x.linger!=0||x.split!=0||x.bounce!=0||x.chain!=0||x.count!=1||x.bypass!=0||x.pull||x.judgement||
                x.chantTicks()<1||x.chantTicks()>200||x.cooldownSeconds()<1||!Double.isFinite(x.cost)||x.cost<=0||
                !Float.isFinite(x.power)||x.power<=0||!(x.radius>=0&&x.radius<=10)||!(x.duration>0&&x.duration<=60)||
                SpellProgression.backfireChance(x)!=0)return null;
            if(x.homing!=0||x.gravity!=0||x.pierce!=0||!(x.size>0&&x.size<=1.5F)||
                !(x.speed>0&&x.speed<=3)||!(x.range>0&&x.range<=64))return null;
            return new Price(x.chantTicks(),x.cooldownSeconds(),x.cost,x.power,x.radius,x.duration,x.ward,x.speed,x.size,x.range);
        }
        static boolean inFlight(Flight f,Object ctx){
            return ctx instanceof SpellContext x&&x.instance==f.plan.learned.get()&&x.mode==0&&!x.secondary&&
                x.reflections==0&&x.caster==f.actor.get()&&x.level==x.caster.level()&&x.modifiers.isEmpty()&&
                f.plan.inscription.equals(x.design.saveForSkill())&&f.plan.price.equals(plain(x.spell))&&
                !x.friendly(f.plan.enemy.get());
        }
        static boolean solo(Mob a,Mob t){
            var cfg=com.github.hvnbael.trnightmare.config.ability.magic.NightmareSpellcraftConfig.get();
            if(cfg==null||cfg.unisonRadius!=12D||SpellCounters.active(t)!=null)return false;
            return a.level().getEntitiesOfClass(Mob.class,a.getBoundingBox().inflate(cfg.unisonRadius),
                e->e!=a&&e!=t&&e.isAlive()&&e.getPersistentData().contains("trnightmare_taught_spells")).isEmpty();
        }
        static Price quote(Mob a,ManasSkillInstance i){
            var d=CustomSpellMagic.design(i);var m=(CustomSpellMagic)i.getSkill();
            if(!SpellcraftService.hasSpellcraft(a)||CustomSpellMagic.blocked(d,a)!=null||
                SpellUnison.waiting((ServerLevel)a.level(),a)!=0)return null;
            var data=CustomSpellMagic.data(a);
            if(data==null||i.getSkillId().toString().equals(data.signature))return null;
            var spell=SpellProgression.compile(d,i.getMastery(),i.isMastered(a),data,a);
            SpellProficiency.apply(spell,SpellProficiency.tier(data,d));
            var q=plain(spell);
            return q!=null&&q.ticks==m.getCastingTime(i,a,0)&&q.cost==m.getMagiculeCost(a,i,0)&&
                m.getAuraCost(a,i,0)==0D&&!m.isInstantCast(i,a)?q:null;
        }
        static boolean context(Call c,Object value){
            return value instanceof SpellContext x&&x.level==c.a.level()&&x.caster==c.a&&x.instance==c.i&&x.mode==0&&
                !x.secondary&&x.modifiers.isEmpty()&&c.plan.inscription.equals(x.design.saveForSkill())&&
                c.plan.price.equals(plain(x.spell))&&x.friendly(c.a)&&!x.friendly(c.t);
        }
    }

    static ScopedInscribedBursts adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedInscribedBursts||
            !Settings.nativeSpellcraftPriority||!Settings.nightmaresMagic||i==null||i.getSkillId()==null||
            !"trnightmare".equals(i.getSkillId().getNamespace())||!(i.getSkill() instanceof InputHook)||i.getModes()!=1||
            !VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())return null;
        var n=i.getTag();
        if(n==null||!n.contains(TAG,Tag.TAG_COMPOUND)||n.contains("spellcraft_channel"))return null;
        try{return Native.match(i);}catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean stockIdle(Mob a){
        try{return !dev.tensura.aci.mixin.ScopedSpellcraftPriorityAccess.aci$getChants().containsKey(a.getUUID());}
        catch(RuntimeException|AssertionError|LinkageError unavailable){return false;}
    }
    private boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!w.players().isEmpty()||
            t==null||t.getClass()!=Zombie.class||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||
            !ScopedNightmareSlotReactions.ordinary(a,t)||StockCastOwnership.blocksAci(t)||
            !Combat.ordinaryMovementMob(a)||Combat.operatorDisabled(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            SpellcraftPriority.blocks(a)||!stockIdle(a)||a.getPersistentData().contains("trnightmare_taught_spells")||
            t.getPersistentData().contains("trnightmare_taught_spells")||a.isUsingItem()||a.isShiftKeyDown()||
            a.isSleeping()||a.isBaby()||t.isBaby()||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()||
            a.hasInfiniteMaterials()||t.isInvulnerable()||a.isInvulnerable()||!a.hasLineOfSight(t)||
            a.distanceToSqr(t)>144||i.isSubInstance()||i.getParentSkill()!=null||i.isTemporarySkill()||
            i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||
            i.getTag()==null||!i.getTag().contains(TAG,Tag.TAG_COMPOUND))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getOwner()==a&&b==i.getOwningStorage()&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private boolean clear(Mob a,Mob t,Price p){
        if(!selfOnly()&&!Native.solo(a,t))return false;
        if(this==DART){
            double dist=a.distanceToSqr(t);
            if(dist<16D||dist>144D||dist>p.range*p.range||!t.isPickable())return false;
            var space=a.getBoundingBox().minmax(t.getBoundingBox()).inflate(3);
            return a.level().getEntitiesOfClass(LivingEntity.class,space,x->x!=a&&x!=t&&x.isAlive()).isEmpty()
                &&a.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,space).isEmpty();
        }
        if(p.radius<1)return false;
        if(this==STRIKE&&a.getBoundingBox().getCenter().distanceTo(t.getBoundingBox().getCenter())>p.radius)return false;
        return a.level().getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().inflate(p.radius+2),
            e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private boolean useful(Mob a){
        return switch(this){
            case MEND -> !a.isInvertedHealAndHarm()&&a.getHealth()<=.7F*a.getMaxHealth()&&a.getHealth()<a.getMaxHealth();
            case SHIELD -> a.getAbsorptionAmount()==0&&!a.hasEffect(MobEffects.ABSORPTION)&&!a.hasEffect(MobEffects.DAMAGE_RESISTANCE);
            case STRIKE,DART -> a.getTarget()!=null&&a.getTarget().invulnerableTime==0;
        };
    }
    private Price price(Mob a,ManasSkillInstance i){
        if(adapter(i)!=this||!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||!useful(a)||
            i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||
            a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=1D)return null;
        try{
            var p=Native.quote(a,i);var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
            if(p==null||e==null||!Double.isFinite(max)||max<=0||!Double.isFinite(e.getMagicule())||
                e.getMagicule()<p.cost+Math.max(1D,max*.1D)||!Double.isFinite(e.getAura())||e.getAura()<0||!clear(a,t,p))return null;
            return p;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var r=adapter(i);return r!=null&&r.price(a,i)!=null;}
    public AciApi.Role role(){return role;}
    public boolean selfOnly(){return this!=STRIKE&&this!=DART;}
    public int mode(){return 0;}
    public double priority(){return this==MEND?92:this==SHIELD?74:72;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public int castTicks(Mob a,ManasSkillInstance i){
        return adapter(i)==this?((Magic)i.getSkill()).getCastingTime(i,a):-1;
    }
    public LivingEntity select(Mob a,ManasSkillInstance i){return selfOnly()?a:a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==select(a,i)&&price(a,i)!=null;}
    boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!eligible(a,target,i))return false;
        if(this!=DART)return true;
        a.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target.getBoundingBox().getCenter());
        a.setYHeadRot(a.getYRot());
        return facing(a,target);
    }
    private static boolean facing(Mob a,LivingEntity t){
        return a.getLookAngle().dot(t.getBoundingBox().getCenter().subtract(a.getEyePosition()).normalize())>.994D;
    }
    boolean begin(Mob a,LivingEntity target,ManasSkillInstance i,int slot,BooleanSupplier stock){
        if(INPUT.get()!=null||!(a.getTarget() instanceof Mob t)||!aim(a,target,i))return false;
        var q=price(a,i);var b=SkillAPI.getSkillsFrom(a);
        if(q==null||b==null||!b.getHeldSkills().isEmpty())return false;
        var plan=new Plan(this,a,t,i,slot,q);
        var c=new Call(plan,a,i,false);
        PLANS.put(a,plan);INPUT.set(c);
        try{
            plan.pressed=stock.getAsBoolean()&&plan.selected&&c.bound()&&b.getHeldSkills().size()==1&&
                b.getHeldSkills().stream().anyMatch(h->h.matches(i.getSkill(),0,slot));
            return plan.pressed;
        }catch(Decline refused){return false;}
        finally{INPUT.remove();if(!plan.pressed)PLANS.remove(a,plan);}
    }
    public static Object selected(LivingEntity a,ManasSkillInstance i,Object result){
        var c=INPUT.get();if(c==null||c.a!=a)return result;
        if(c.release||c.plan.selected||c.i!=i||result!=i||!c.bound())throw new Decline();
        c.plan.selected=true;return result;
    }
    static void retire(ManasSkillInstance i){
        if(i!=null)PLANS.values().removeIf(p->p.learned.get()==i);
    }
    static void end(Mob a,ManasSkillInstance i){
        var plan=PLANS.get(a);if(plan!=null&&plan.learned.get()==i)PLANS.remove(a,plan);
    }
    boolean current(Mob a,ManasSkillInstance i,int slot,int duration){
        var p=PLANS.get(a);
        return p!=null&&p.route==this&&p.pressed&&duration>=0&&duration<=p.price.ticks&&p.same(a,i,slot);
    }
    public static boolean hold(ManasSkillInstance i,LivingEntity a,int ticks,int mode){
        if(!(a instanceof Mob mob))return true;
        var p=PLANS.get(mob);
        if(p==null||p.learned.get()!=i)return true;
        // Never enroll in the provider's charged, sustained or unison stages.
        return mode==0&&ticks>=0&&ticks<p.price.ticks&&p.same(mob,i,p.key);
    }
    boolean finish(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable release){
        var p=PLANS.get(a);
        if(INPUT.get()!=null||p==null||p.route!=this||!p.pressed||t!=select(a,i)||!p.same(a,i,slot))return false;
        var c=new Call(p,a,i,true);INPUT.set(c);
        try{
            release.run();
            if(!c.paid||!c.cast||!c.applied||p.revoked||i.getCoolDown(0)!=p.price.cooldown)return false;
            if(this==DART){
                var f=BODIES.get(c.body);
                if(f==null||c.body.isRemoved()||f.plan!=p)return false;
                f.committed=true;
            }
            return true;
        }catch(Decline refused){return false;}
        finally{
            INPUT.remove();PLANS.remove(a,p);
            if(c.body!=null){
                var f=BODIES.get(c.body);
                if(f==null||!f.committed){BODIES.remove(c.body);c.body.discard();}
            }
        }
    }
    public static boolean release(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        if(!(a instanceof Mob mob))return true;
        var p=PLANS.get(mob);var c=INPUT.get();
        if(c==null||c.a!=a)return p==null||p.learned.get()!=i;
        if(!c.release||c.entered||c.plan!=p||c.i!=i||mode!=0||p.key!=key||ticks!=p.price.ticks||!c.bound())return false;
        return c.entered=true;
    }
    public static boolean spend(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeSpend){
        var c=INPUT.get();if(c==null||c.a!=a)return nativeSpend.getAsBoolean();
        if(c.i!=i||mode!=0||!c.entered||c.attempted||!c.bound()||c.plan.route==DART&&!facing(c.a,c.t))return true;
        c.attempted=true;
        var x=TensuraStorages.getExistenceFrom(a);
        double mp=x.getMagicule(),ap=x.getAura();
        if(nativeSpend.getAsBoolean())return true;
        c.paid=x==TensuraStorages.getExistenceFrom(a)&&ap==x.getAura()&&
            Math.abs(mp-x.getMagicule()-c.plan.price.cost)<=1e-6;
        return !c.paid;
    }
    private static boolean locked(Call c){
        var p=c.plan;
        return c.paid&&!p.revoked&&p.enemy.get()==c.t&&p.route.pair(c.a,c.t,c.i)&&p.route.useful(c.a)&&
            p.inscription.equals(c.i.getTag().getCompound(TAG))&&p.route.clear(c.a,c.t,p.price);
    }
    public static void invoke(Object context,LivingEntity actor,Runnable nativeCast){
        var c=INPUT.get();if(c==null||c.a!=actor){nativeCast.run();return;}
        if(c.cast||!locked(c)||!Native.context(c,context))return;
        c.cast=true;c.context=context;
        try{nativeCast.run();}
        finally{c.context=null;}
    }
    private static final String MARK="tensura_aci_inscribed_dart";
    private static final class Flight {
        final WeakReference<Mob> actor;
        final WeakReference<Object> context;
        final Plan plan;
        final long last;
        boolean committed,spent;
        Flight(Call c,Object ctx){
            actor=new WeakReference<>(c.a);context=new WeakReference<>(ctx);plan=c.plan;
            last=c.a.level().getGameTime()+32;
        }
    }
    private static final WeakHashMap<Entity,Flight> BODIES=new WeakHashMap<>();
    public static boolean insert(Object context,ServerLevel level,Entity entity,BooleanSupplier nativeInsert){
        var c=INPUT.get();if(c==null||c.context!=context)return nativeInsert.getAsBoolean();
        if(c.plan.route!=DART||c.body!=null||!locked(c)||!Native.context(c,context)||c.a.level()!=level||
            !(entity instanceof net.minecraft.world.entity.projectile.Projectile p)||!(entity instanceof BodyHook)||
            p.getOwner()!=c.a||p.level()!=level||p.isRemoved()||p.getPersistentData().contains(MARK)||
            p.distanceToSqr(c.a)>16||p.getDeltaMovement().lengthSqr()<=0)return false;
        c.body=p;
        var f=new Flight(c,context);
        BODIES.put(p,f);
        p.getPersistentData().putBoolean(MARK,true);
        if(!nativeInsert.getAsBoolean()||p.isRemoved()||level.getEntity(p.getUUID())!=p||
            p.getOwner()!=c.a||c.plan.revoked||!c.plan.route.pair(c.a,c.t,c.i)||BODIES.get(p)!=f)return false;
        c.applied=true;
        return true;
    }
    private static boolean flying(Entity e,Flight f){
        if(f==null||!f.committed||f.spent||f.plan.revoked||e.isRemoved()||
            !(e.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getGameTime()>f.last||
            !(e instanceof net.minecraft.world.entity.projectile.Projectile p))return false;
        var a=f.actor.get();var i=f.plan.learned.get();var t=f.plan.enemy.get();
        if(a==null||i==null||t==null||a.level()!=w||p.getOwner()!=a||adapter(i)!=DART||
            !DART.pair(a,t,i)||!f.plan.inscription.equals(i.getTag().getCompound(TAG)))return false;
        var step=e.getDeltaMovement();
        if(!Double.isFinite(step.lengthSqr())||step.lengthSqr()>16D)return false;
        var box=e.getBoundingBox().expandTowards(step).inflate(2.5D);
        return w.getWorldBorder().isWithinBounds(box)&&w.getEntitiesOfClass(LivingEntity.class,box,
            x->x!=a&&x!=t&&x.isAlive()).isEmpty();
    }
    public static boolean advance(Entity e){
        if(e.level().isClientSide()||!e.getPersistentData().contains(MARK)&&!BODIES.containsKey(e))return true;
        if(flying(e,BODIES.get(e)))return true;
        BODIES.remove(e);e.discard();return false;
    }
    public static void strike(Entity e,Object ctx,LivingEntity victim,Runnable nativeStrike){
        var f=BODIES.get(e);
        if(f==null&&!e.getPersistentData().contains(MARK)){nativeStrike.run();return;}
        if(!flying(e,f)||f.context.get()!=ctx||f.plan.enemy.get()!=victim||
            !Native.inFlight(f,ctx))return;
        f.spent=true;
        nativeStrike.run();
    }
    static void targetChange(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=event.getEntity();var next=event.getNewAboutToBeSetTarget();
        for(var entry:PLANS.entrySet()){
            var a=entry.getKey();var p=entry.getValue();
            if(a!=null&&(who==a&&next!=p.enemy.get()||who==p.enemy.get()&&next!=a))p.revoked=true;
        }
        for(var f:BODIES.values()){
            var a=f.actor.get();var t=f.plan.enemy.get();
            if(who==a&&next!=t||who==t&&next!=a)f.plan.revoked=true;
        }
    }
    public static boolean affect(Object context,LivingEntity victim){
        var c=INPUT.get();
        if(c==null||c.context!=context)return true;
        if(c.plan.route==DART||c.applied||victim!=(c.plan.route==STRIKE?c.t:c.a)||!locked(c))return false;
        return c.applied=true;
    }
}
