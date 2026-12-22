package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.GalatineHelper;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.GalatineSkill;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import dev.tensura.aci.mixin.ScopedTruthDuelMixins;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.registry.entity.HumanEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Exact native normal ambient-phase Sun Cleaver; does not author an ultimate source or insert Galatine into storage. */
public final class ScopedSunCleaver {
    private ScopedSunCleaver(){}
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.ultimate.GalatineSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:galatine");
    private static final String LAST="galatine_last_hit",OVERRIDE="galatine_override_phase",UNTIL="galatine_override_until";
    private static final int CD=8;
    private static final double MP=5000D,RANGE=3D;
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    public interface Woven {}
    private static final class Frame {
        final DwarfEntity a;final Zombie t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;final long at;
        GalatineSkill.SunPhase phase;float raw;AbilitySlot borrowed;
        DamageSource source;
        boolean authorized,entered,picked,paid,used,landed,committed,marker,kb,knocking,moved;
        Frame(DwarfEntity a,Zombie t,ManasSkillInstance i,int k,int p){
            this.a=a;this.t=t;this.i=i;this.key=k;preset=p;w=(ServerLevel)a.level();at=w.getGameTime();
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedSunCleaver
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==5
            &&i.getSkill() instanceof GalatineSkill&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE);
    }
    private static boolean resident(ServerLevel w,Mob e){
        return e.isAlive()&&!e.isRemoved()&&!e.isBaby()&&!e.isInvulnerable()&&e.isPickable()&&e.level()==w
            &&w.getEntity(e.getId())==e&&w.getEntity(e.getUUID())==e&&w.hasChunkAt(e.blockPosition())
            &&!e.isInLiquid()&&!e.isVehicle()&&!e.isPassenger()&&!NativeOrigins.changing(e)
            &&NativeOwnership.confirmedUnowned(e)&&!SerpentLance.summoned(e)&&!Grimoire.isThrall(e)&&w.getNearestPlayer(e,32D)==null;
    }
    private static boolean live(Frame f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(!matches(i)||a.getClass()!=DwarfEntity.class||a.getType()!=HumanEntityTypes.DWARF.get()
            ||t.getClass()!=Zombie.class||t.getType()!=EntityType.ZOMBIE||!w.getServer().isSameThread()||w.getGameTime()!=f.at
            ||!resident(w,a)||!resident(w,t)||a.getTarget()!=t||t.getTarget()!=null&&t.getTarget()!=a||!a.shouldDoGuarding()
            ||ScopedTruthDuelMixins.Maps.aci$truthBonds().containsKey(t.getUUID())
            ||ScopedTruthDuelMixins.Maps.aci$truthQuestions().containsKey(t.getUUID())||!a.canAttack(t)||!t.canAttack(a)
            ||!a.hasLineOfSight(t)||Combat.friendly(a,t)||SpellcraftPriority.blocks(a)
            ||Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())||a.isNoAi()||t.isNoAi()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||a.hasInfiniteMaterials()||StockCastOwnership.blocksAci(a)||Combat.operatorDisabled(a)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||!a.getAttributes().hasAttribute(Attributes.ENTITY_INTERACTION_RANGE)||a.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)!=2D
            ||!a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            ||t.getAbsorptionAmount()!=0F||!t.getMainHandItem().isEmpty()||!t.getOffhandItem().isEmpty()||!ScopedNuclearProtection.clear(t)
            ||a.distanceToSqr(t)>RANGE*RANGE||a.distanceToSqr(t)<.64D||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean movement(Frame f,Vec3 v){
        if(!finite(v)||v.lengthSqr()>9D)return false;
        var b=f.t.getBoundingBox().move(0D,.04D,0D).expandTowards(v).inflate(.01D,0D,.01D);
        return loaded(f.w,b)&&f.w.noCollision(f.t,b);
    }
    private static boolean room(Frame f){
        var d=f.t.position().subtract(f.a.position()).multiply(1D,0D,1D);
        var old=f.t.getDeltaMovement();
        return d.lengthSqr()>.25D&&finite(old)&&old.lengthSqr()<.36D&&f.t.onGround()
            &&movement(f,d.normalize().scale(2.6D).add(0D,.7D,0D));
    }
    private static float amount(Frame f){
        var c=GalatineHelper.cfg();var phase=GalatineSkill.effectivePhase(f.i,f.w);
        if(c==null||phase!=GalatineSkill.phaseAt(f.w))return Float.NaN;
        double multiplier=switch(phase){
            case SUNRISE -> c.cleaverSunrise; case DAY -> c.cleaverDay; case NOON -> c.cleaverNoon;
            case AFTERNOON -> c.cleaverAfternoon; case SUNSET -> c.cleaverSunset; case NIGHT -> c.cleaverNight;
        };
        var tag=f.i.getTag();
        if(c.cleaverMpCost!=MP||c.cleaverCooldown!=CD||c.cleaverSunrise!=3D||c.cleaverDay!=5D||c.cleaverNoon!=12D
            ||c.cleaverAfternoon!=5D||c.cleaverSunset!=2D||c.cleaverNight!=.5D
            ||tag!=null&&tag.contains(OVERRIDE)&&tag.getLong(UNTIL)>f.at)return Float.NaN;
        return (float)(f.a.getAttributeValue(Attributes.ATTACK_DAMAGE)*multiplier);
    }
    private static boolean funds(Frame f){
        var e=TensuraStorages.getExistenceFrom(f.a);var o=TensuraStorages.getExistenceFrom(f.t);
        double max=EnergyHelper.getMaxMagicule(f.a);
        return e!=null&&o!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&Double.isFinite(e.getEP())&&Double.isFinite(o.getEP())&&o.getEP()<=Math.max(1D,e.getEP())
            &&Double.isFinite(max)&&max>0D&&e.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    private static boolean line(Frame f,boolean nativePick){
        var start=f.a.getEyePosition();var end=f.t.getBoundingBox().getCenter();
        if(!finite(start)||!finite(end)||!loaded(f.w,new AABB(start,end).inflate(2))
            ||f.w.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a)).getType()!=HitResult.Type.MISS)return false;
        return !nativePick||ObjectSelectionHelper.getTargetingEntity(f.a,RANGE,false)==f.t;
    }
    private static boolean ready(Frame f){
        if(!live(f)||!funds(f)||!line(f,false)||!room(f)||f.i.onCoolDown(0)||!f.i.canActivateSkill(f.a,0))return false;
        var s=(GalatineSkill)f.i.getSkill();float n=amount(f);
        return s.canLearnSkill(f.i,f.a)&&s.getMagiculeCost(f.a,f.i,0)==MP&&s.getAuraCost(f.a,f.i,0)==0D
            &&Float.isFinite(n)&&n>0F&&n<=32F&&f.t.getHealth()>n+1F&&f.t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)<1D;
    }
    private static Frame draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(!matches(i)||!(a instanceof DwarfEntity d)||!(t instanceof Zombie z)||!(a.level() instanceof ServerLevel))return null;
        var b=TensuraStorages.getAbilityFrom(a);return b==null?null:new Frame(d,z,i,key,b.getActivePreset());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);
        return f!=null&&f.at>=RETRY.getOrDefault(a,Long.MIN_VALUE)&&ready(f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        var f=draft(a,t,i,-1);if(f==null)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return line(f,true);
    }
    private static boolean slot(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);if(b==null||b.getActivePreset()!=f.preset||f.borrowed==null)return false;
        var slots=b.getAbilitySlots(f.preset);
        return f.key>=0&&f.key<slots.size()&&slots.get(f.key)==f.borrowed&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static void tick(Mob a){
        // Dwarf is intentionally not admitted to the generic BossPolicy caster switch; exact native guard lane only.
        if(a.getClass()!=DwarfEntity.class||!Settings.enabled||!Settings.scopedSunCleaver||ACTIVE.get()!=null
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||(a.tickCount+a.getId())%10!=0)return;
        var book=SkillAPI.getSkillsFrom(a);var t=a.getTarget();
        if(book==null||t==null||!book.getHeldSkills().isEmpty())return;
        var i=book.getSkill(ID).orElse(null);if(!aim(a,t,i))return;
        var plan=NativeSlot.choose(a,i,0,true);
        if(plan==null||!plan.temporary())return;
        var f=draft(a,t,i,plan.index());if(f==null)return;
        f.phase=GalatineSkill.effectivePhase(i,f.w);f.raw=amount(f);ACTIVE.set(f);
        try{
            plan.perform(a,i,0,()->{
                var ability=TensuraStorages.getAbilityFrom(a);
                if(ability==null||ability.getActivePreset()!=plan.preset())return false;
                var slots=ability.getAbilitySlots(plan.preset());if(f.key<0||f.key>=slots.size())return false;
                f.borrowed=slots.get(f.key);
                if(!slot(f)||!ready(f)||!line(f,true))return false;
                // Actual Manas activation with its existing veto/replacement semantics. This instant mode has no kept native held action.
                var choice=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(choice,a,f.key,0).isFalse()||choice.get()!=i
                    ||!slot(f)||!ready(f)||!line(f,true)||!book.getHeldSkills().isEmpty())return false;
                f.authorized=true;i.onPressed(a,f.key,0);
                if(f.committed&&i.getCoolDown(0)==CD)Combat.directOutcome(a,t,ID,f.marker&&f.kb&&f.moved);
                return f.paid&&f.used&&i.getCoolDown(0)==CD;
            });
        }catch(Declined no){/* retain any already collected actual cost, do not replay */}
        finally{ACTIVE.remove();if(f.paid)RETRY.put(a,f.at+CD*20L);}
    }
    public static void enter(ManasSkillInstance i,LivingEntity a,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        if(!f.authorized||f.entered||f.i!=i||mode!=0||!ready(f)||!slot(f)||!line(f,true)||f.raw!=amount(f))throw new Declined();
        f.entered=true;stock.run();
    }
    public static LivingEntity select(LivingEntity a,double range,boolean p,Supplier<LivingEntity> stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.get();
        if(!f.entered||f.picked||range!=RANGE||p||!slot(f)||!ready(f))throw new Declined();
        var out=stock.get();if(out!=f.t)throw new Declined();f.picked=true;return out;
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.i!=i||mode!=0||!f.entered||!f.picked||f.paid||!slot(f)||!ready(f)||!line(f,true)||amount(f)!=f.raw)return true;
        var x=TensuraStorages.getExistenceFrom(a);if(x==null)return true;
        double mp=x.getMagicule(),ap=x.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x&&Math.abs(mp-x.getMagicule()-MP)<1e-6D&&x.getAura()==ap;
        return !f.paid;
    }
    private static boolean source(Frame f,DamageSource d){
        return d instanceof TensuraDamageSource t&&d.is(DamageTypes.PLAYER_ATTACK)&&d.getDirectEntity()==f.a&&d.getEntity()==f.a
            &&t.tensura$getAbilityInstance()==f.i&&t.tensura$getAbilityMode()==0&&t.tensura$getSkillType()==Skill.SkillType.ULTIMATE;
    }
    private static boolean rawCurrent(Frame f){
        return f.paid&&f.used&&f.source!=null&&live(f)&&slot(f)&&line(f,false)&&GalatineSkill.effectivePhase(f.i,f.w)==f.phase;
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null)return stock.getAsBoolean();
        if(t!=f.t||!source(f,d)||f.used||!f.paid||!f.picked||!live(f)||!slot(f)||!line(f,true)||n!=f.raw||amount(f)!=n||!room(f))return false;
        f.used=true;f.source=d;float hp=t.getHealth();
        try{
            f.landed=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,n,()->f.source==d&&rawCurrent(f),stock);
            f.committed=f.landed&&t.getHealth()<hp;return f.landed;
        }finally{f.source=null;}
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var f=ACTIVE.get();return f!=null&&d!=null&&f.source==d&&(t!=f.t||!rawCurrent(f));
    }
    public static void nativeMarker(CompoundTag tag,String label,UUID id,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(!f.landed||f.marker||!live(f)||!slot(f)||tag!=f.i.getTag()||!LAST.equals(label)||!id.equals(f.t.getUUID()))throw new Declined();
        stock.run();f.marker=true;
    }
    public static void damageMarker(CompoundTag tag,String label,UUID id,ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.source!=d||f.a!=a||f.i!=i){stock.run();return;}
        if(t==f.t&&tag==i.getTag()&&LAST.equals(label)&&id.equals(t.getUUID())&&rawCurrent(f))stock.run();
    }
    public static void push(LivingEntity a,LivingEntity t,float push,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        if(!f.landed||!f.marker||f.kb||push!=2F||t!=f.t||!live(f)||!slot(f)||!line(f,false))throw new Declined();
        f.kb=true;f.knocking=true;
        try{stock.run();}finally{f.knocking=false;}
    }
    public static void motion(LivingEntity t,double dx,double dy,double dz,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.knocking||t!=f.t){stock.run();return;}
        if(f.moved||!f.kb||!live(f)||!slot(f)||!movement(f,new Vec3(dx,dy,dz)))return;
        f.moved=true;stock.run();
    }
}
