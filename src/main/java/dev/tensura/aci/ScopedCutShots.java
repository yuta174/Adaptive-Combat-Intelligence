package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import dev.tensura.aci.mixin.ScopedCutConfigs;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.damagesource.DamageSource;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Single native sword press or fully chanted space cut. No synthetic shot or damage. */
public final class ScopedCutShots {
    private ScopedCutShots(){}
    public static final String FUSION="io.github.manasmods.tensura.ability.skill.unique.FusionistSkill";
    public interface FusionHook {}
    public interface RoundHook {}
    private static final WeakHashMap<Entity,Boolean> ROUNDS=new WeakHashMap<>();
    static boolean fusion(ManasSkillInstance i){return i!=null&&i.getSkill()!=null&&FUSION.equals(i.getSkill().getClass().getName());}
    public static boolean round(Entity e){
        return e instanceof io.github.manasmods.tensura.entity.projectile.magic.FusionistProjectile&&ProjectileSpells.cutShot(e);
    }
    private static int ammo(ManasSkillInstance i){
        var t=i.getTag();
        return t!=null&&t.contains("matters",net.minecraft.nbt.Tag.TAG_INT)&&!t.contains("mineId")
            &&!t.contains("mineX")&&!t.contains("mineY")&&!t.contains("mineZ")?t.getInt("matters"):-1;
    }
    private static boolean tuneRound(ManasSkillInstance i,Mob a){
        var root=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class);
        var c=root==null?null:root.Fusionist;
        return c!=null&&c.projectileMatterCost==1&&c.projectileBlastRadius==6&&c.magiculeCostProjectile==200D
            &&i.getSkill() instanceof TensuraSkill s&&s.getMagiculeCost(a,i,2)==200D&&s.getAuraCost(a,i,2)==0D
            &&"fusionist.projectile".equals(s.getModeId(i,2));
    }
    private static boolean roundBody(Entity e,Mob a,ManasSkillInstance i){
        if(!(e instanceof io.github.manasmods.tensura.entity.projectile.magic.FusionistProjectile p)
            ||!(e instanceof RoundHook)||p.getClass()!=io.github.manasmods.tensura.entity.projectile.magic.FusionistProjectile.class
            ||p.getOwner()!=a||p.isRemoved()||!round(p)||p.getMode()!=2||p.getSpeed()!=1.5F||p.getSize()!=.25F
            ||p.getMpCost()!=200D||p.getApCost()!=0D||p.getDamage()!=0F||p.getSecondaryDamage()!=0F
            ||p.getExplosionRadius()!=6F||p.getHitRadius()!=0F||p.getBurnTicks()!=0||p.getEffectRange()!=0F
            ||p.isPiercingBlock()||p.isPiercingEntity()||p.getMobEffect()!=null||p.getHomingTarget()!=null||p.noPhysics)return false;
        var payload=p.getSkill();
        return payload!=null&&payload.getSkill()==i.getSkill()&&i.getSkillId().equals(payload.getSkillId());
    }
    private static boolean roundPair(Mob a,Mob t,ManasSkillInstance i,ServerLevel w){
        var book=SkillAPI.getSkillsFrom(a);
        return t.isAlive()&&a.isAlive()&&!a.hasInfiniteMaterials()&&!t.hasInfiniteMaterials()&&t.isPickable()
            &&!t.isInvulnerable()&&!a.isInvulnerable()&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(t)
            &&!SpellcraftPriority.blocks(a)&&!Combat.operatorDisabled(a)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&a.hasLineOfSight(t)&&Combat.ordinaryMovementMob(a)&&w.getDifficulty()!=net.minecraft.world.Difficulty.HARD
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&w.players().isEmpty()
            &&i.getParentSkill()==null&&i.canInteractSkill(a)&&!i.isMastered(a)&&Double.isFinite(i.getMastery())
            &&book!=null&&book.getOwner()==a&&book==i.getOwningStorage()&&tuneRound(i,a);
    }
    private static boolean readyRound(Mob a,Mob t,ManasSkillInstance i){
        return ammo(i)>0&&i.getMastery()+3D<i.getMaxMastery()
            &&ScopedNativeAuraVolleys.blastSite((ServerLevel)a.level(),a,t,a,t.getEyePosition(),6F);
    }
    public static final String SLASH="io.github.manasmods.tensura.ability.battlewill.melee.AuraSlashArt";
    public static final String CUT="io.github.manasmods.tensura.ability.magic.aspectual.space.DimensionCutterMagic";
    public static final String CANNON="io.github.manasmods.tensura.ability.battlewill.projectile.OgreSwordCannonArt";
    public static final String FIRE="io.github.manasmods.tensura.ability.magic.aspectual.fire.FireBallMagic";
    public static final String BURDEN="io.github.manasmods.tensura.ability.magic.aspectual.gravity.BurdenMagic";
    public static final String FLOAT="io.github.manasmods.tensura.ability.magic.aspectual.gravity.FloatMagic";
    private static final String POWER="PowerScale";
    private static final ThreadLocal<Entity> CONTACT=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Charge> CHARGES=new WeakHashMap<>();
    private static final class Charge {
        final ManasSkillInstance skill; final Mob foe; final int key; final long begin;
        int last=-1, acquired;
        Charge(Mob a,Mob t,ManasSkillInstance i,int k){skill=i;foe=t;key=k;begin=a.level().getGameTime();}
    }
    private static final String PROJECTILES="io.github.manasmods.tensura.entity.projectile.magic.";
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Entity,Flight> SHOTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<Entity,Boolean> ECHO_ARMED=new WeakHashMap<>();
    private static final class EchoDeclined extends RuntimeException {EchoDeclined(){super(null,null,false,false);}}
    private record Flight(WeakReference<Mob> caster,WeakReference<Mob> foe,
                          WeakReference<ManasSkillInstance> learned,long end){}
    private static final class Frame {
        final Mob caster,target;
        final ManasSkillInstance skill;
        final int key,mode;
        boolean tried,paid,spawn,inserted,echoEntered,roundEntered; Entity roundBody;int beforeAmmo; float echoPoints;Entity echoBody;
        Frame(Mob a,Mob t,ManasSkillInstance i,int k){caster=a;target=t;skill=i;key=k;mode=ScopedCutShots.mode(i);}
    }
    static boolean shape(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||i.getSkillId()==null)return false;
        String name=i.getSkill().getClass().getName();
        return switch(i.getSkillId().toString()){
            case "tensura:fusionist" -> Settings.scopedFusionistRound&&i.getModes()==3&&FUSION.equals(name)
                &&i.getSkill() instanceof FusionHook&&RoundHook.class.isAssignableFrom(io.github.manasmods.tensura.entity.projectile.magic.FusionistProjectile.class)
                &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
            case "tensura:aura_slash" -> Settings.scopedCutShots&&i.getModes()==1&&SLASH.equals(name);
            case "tensura:dimension_cutter" -> Settings.scopedCutShots&&i.getModes()==1&&CUT.equals(name);
            case "tensura:ogre_sword_cannon" -> Settings.scopedCutShots&&i.getModes()==1&&CANNON.equals(name);
            case "tensura:fire_ball" -> Settings.scopedCutShots&&i.getModes()==1&&FIRE.equals(name);
            case "tensura:burden" -> Settings.gravitySpheres&&i.getModes()==1&&BURDEN.equals(name);
            case "tensura:reflector" -> ReflectorEchoRoutes.matches(i);
            case "tensura:float" -> Settings.gravitySpheres&&i.getModes()==2&&FLOAT.equals(name)
                &&i.getSkill() instanceof Magic spell&&"float.projectile".equals(spell.getModeId(i,1));
            default -> false;
        };
    }
    static boolean slash(ManasSkillInstance i){return shape(i)&&SLASH.equals(i.getSkill().getClass().getName());}
    static boolean echo(ManasSkillInstance i){return ReflectorEchoRoutes.matches(i);}
    static boolean pressed(ManasSkillInstance i){return slash(i)||echo(i)||fusion(i)&&shape(i);}
    static boolean bodyClass(String type){return FUSION.equals(type)||ReflectorEchoRoutes.IMPL.equals(type)|| SLASH.equals(type)||CUT.equals(type)||CANNON.equals(type)||FIRE.equals(type)||BURDEN.equals(type)||FLOAT.equals(type);}
    public static boolean cannon(ManasSkillInstance i){return shape(i)&&CANNON.equals(i.getSkill().getClass().getName());}
    static boolean isCannon(ManasSkillInstance i){return i!=null&&CANNON.equals(i.getSkill().getClass().getName())
        &&i.getSkillId()!=null&&"tensura:ogre_sword_cannon".equals(i.getSkillId().toString());}
    private static boolean fireball(ManasSkillInstance i){return shape(i)&&FIRE.equals(i.getSkill().getClass().getName());}
    private static boolean sphere(ManasSkillInstance i){return BURDEN.equals(i.getSkill().getClass().getName())||FLOAT.equals(i.getSkill().getClass().getName());}
    static int mode(ManasSkillInstance i){return fusion(i)?2:FLOAT.equals(i.getSkill().getClass().getName())?1:0;}
    private static double reach(ManasSkillInstance i){return cannon(i)||echo(i)?8:12;}
    private static boolean pinned(ManasSkillInstance i,Mob a){
        if(fusion(i))return tuneRound(i,a);
        if(echo(i))return ReflectorEchoRoutes.tune(a,i);
        if(slash(i)){var c=ScopedCutConfigs.Slash.aci$config();return c.auraCost==50&&c.attackMultiplier==1;}
        if(cannon(i)){var c=ScopedCutConfigs.Cannon.aci$config();return c.auraCost==200&&c.maxMultiplier==5&&c.holdTime==40
            &&c.baseMultiplier==1.5&&c.bonusMultiplier==.5&&a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)>0
            &&a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)<=64;}
        if(fireball(i)){var c=ScopedCutConfigs.Fire.aci$config();return c.magiculeCost==30000&&c.castTime==60&&c.cooldown==3
            &&c.fireDamage==30&&c.magicDamage==100&&c.explosionRadius==3&&((Magic)i.getSkill()).getCastingTime(i,a)==60;}
        if(sphere(i)){
            if(mode(i)==1){
                var c=ScopedCutConfigs.FloatSphere.aci$config();return c.magiculeCost==100&&c.castTime==40
                    &&c.projectileDamage==25&&c.projectileLevel==1&&c.projectileDuration==200&&((Magic)i.getSkill()).getCastingTime(i,a)==40;
            }
            var c=ScopedCutConfigs.Burden.aci$config();return c.magiculeCost==50&&c.castTime==80&&c.burdenDuration==600&&c.burdenLevel==3
                &&c.slownessDuration==600&&c.slownessLevel==2&&((Magic)i.getSkill()).getCastingTime(i,a)==80;
        }
        var c=ScopedCutConfigs.Cut.aci$config();return c.magiculeCost==20000&&c.castTime==120&&c.cooldown==3
            &&c.spatialDamage==50&&c.size==2&&((Magic)i.getSkill()).getCastingTime(i,a)==120;
    }
    private static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        if(!shape(i)||a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||t.level()!=l
            ||!VerifiedLanes.resistanceProfile()||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isVehicle()||t.isVehicle()
            ||a.isPassenger()||t.isPassenger()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
            ||NativeOrigins.changing(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||l.getNearestPlayer(a,48)!=null||l.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)
            ||fusion(i)&&!roundPair(a,t,i,l)
            ||!ProjectileSpells.supportsBasicTrajectory(a)||!a.getOffhandItem().isEmpty()
            ||(slash(i)||cannon(i))&&!a.getMainHandItem().is(ItemTags.SWORDS))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i&&a.distanceToSqr(t)<=256
            &&clear(l,a,a.getEyePosition(),t.getEyePosition(),a,t);
    }
    private static boolean clear(ServerLevel l,Entity p,Vec3 start,Vec3 end,Mob a,Mob t){
        if(!Double.isFinite(start.distanceToSqr(end))||start.distanceToSqr(end)>400)return false;
        AABB box=new AABB(start,end).inflate(1.5);
        return l.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
            &&l.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS
            &&l.getEntities(p,box,e->e!=a&&e!=t&&!(e instanceof Projectile)&&!(e instanceof net.minecraft.world.entity.item.ItemEntity)).isEmpty();
    }
    private static boolean sphereTerrain(Mob t,ManasSkillInstance i){
        if(!sphere(i))return true;
        if(mode(i)==0)return !t.hasEffect(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.BURDEN));
        var w=(ServerLevel)t.level();
        var headroom=t.getBoundingBox().expandTowards(0,14,0).inflate(.4,0,.4);
        return !t.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)&&!t.isInLiquid()
            &&w.getWorldBorder().isWithinBounds(headroom)
            &&w.hasChunksAt(BlockPos.containing(headroom.minX,headroom.minY,headroom.minZ),BlockPos.containing(headroom.maxX,headroom.maxY,headroom.maxZ))
            &&w.noCollision(t,headroom)&&w.getFluidState(t.blockPosition()).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(echo(i))return a.getTarget() instanceof Mob t&&stable(a,t,i)
            &&a.distanceToSqr(t)>=3.0625&&a.distanceToSqr(t)<=64
            &&i.canActivateSkill(a,0)&&!i.onCoolDown(0)&&ReflectorEchoRoutes.available(a,t,i)>=1F;
        if(!(a.getTarget() instanceof Mob t)||!stable(a,t,i)||i.isMastered(a)||!i.canInteractSkill(a)
            ||a.distanceToSqr(t)<16||a.distanceToSqr(t)>reach(i)*reach(i)||a.level().getGameTime()<NEXT.getOrDefault(a,0L)
            ||fusion(i)&&!readyRound(a,t,i)
            ||!pinned(i,a)||!sphereTerrain(t,i)||!i.canActivateSkill(a,mode(i))||i.onCoolDown(mode(i)))return false;
        var skill=(TensuraSkill)i.getSkill(); var e=TensuraStorages.getExistenceFrom(a);
        double aura=skill.getAuraCost(a,i,mode(i)),mp=skill.getMagiculeCost(a,i,mode(i));
        if(e==null)return false;
        if(slash(i)||cannon(i)){
            double max=EnergyHelper.getMaxAura(a), have=e.getAura();
            return aura==(slash(i)?50:200)&&mp==0&&Double.isFinite(max)&&max>0&&Double.isFinite(have)&&have>=aura+Math.max(1,.1*max);
        }
        double max=EnergyHelper.getMaxMagicule(a), have=e.getMagicule();
        return mp==(fusion(i)?200:fireball(i)?30000:sphere(i)?mode(i)==1?100:50:20000)&&aura==0&&Double.isFinite(max)&&max>0&&Double.isFinite(have)&&have>=mp+Math.max(1,.1*max);
    }
    private static int power(ManasSkillInstance i){return i.getTag()==null?0:i.getTag().getInt(POWER);}
    static boolean beginCharge(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(!(target instanceof Mob t)||!cannon(i)||CHARGES.containsKey(a)||!candidate(a,i)||power(i)!=0
            ||ObjectSelectionHelper.getTargetingEntity(a,reach(i),false,true)!=t)return false;
        if(!nativePress.getAsBoolean()||power(i)!=0)return false;
        CHARGES.put(a,new Charge(a,t,i,key));return true;
    }
    private static boolean chargeOwns(Charge c,Mob a,LivingEntity t,ManasSkillInstance i,int key){
        var slot=TensuraStorages.getAbilityFrom(a);
        return c!=null&&c.skill==i&&c.foe==t&&c.key==key&&a.level().getGameTime()-c.begin<=43
            &&candidate(a,i)&&slot!=null&&slot.isAbilityInActivePreset(key,i.getSkill(),0)
            &&ObjectSelectionHelper.getTargetingEntity(a,reach(i),false,true)==t;
    }
    static boolean holdCharge(Mob a,LivingEntity t,ManasSkillInstance i,int key,int duration,BooleanSupplier source){
        var c=CHARGES.get(a);
        if(!chargeOwns(c,a,t,i,key)||duration!=c.last+1||duration<0||duration>40||power(i)!=c.acquired)return false;
        c.last=duration;int expect=c.acquired+(duration>0&&duration%4==0?1:0);
        boolean held=source.getAsBoolean();
        if(power(i)!=expect){CHARGES.remove(a,c);return false;}
        c.acquired=expect;return held;
    }
    static void finishCharge(Mob a,ManasSkillInstance provided){
        var c=CHARGES.get(a);
        if(c==null||c.skill!=provided)return;
        CHARGES.remove(a,c);
        var book=SkillAPI.getSkillsFrom(a);
        if(c.acquired>0&&book!=null&&book.getSkill(provided.getSkillId()).orElse(null)==provided&&power(provided)==c.acquired){
            provided.getTag().putInt(POWER,0);provided.markDirty();
        }
    }
    private static boolean owns(Frame f,boolean payable){
        var book=TensuraStorages.getAbilityFrom(f.caster);
        return book!=null&&book.isAbilityInActivePreset(f.key,f.skill.getSkill(),f.mode)
            &&f.caster.getTarget()==f.target&&stable(f.caster,f.target,f.skill)
            &&pinned(f.skill,f.caster)&&(!payable||candidate(f.caster,f.skill))
            &&ObjectSelectionHelper.getTargetingEntity(f.caster,reach(f.skill),false,true)==f.target;
    }
    static boolean fire(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe))return false;
        Frame f=new Frame(a,foe,i,key);
        if(!owns(f,true))return false;
        if(cannon(i)){
            var c=CHARGES.get(a);
            if(!chargeOwns(c,a,t,i,key)||c.last!=40||c.acquired!=10||power(i)!=10)return false;
        }
        if(fusion(i))f.beforeAmmo=ammo(i);
        if(echo(i))f.echoPoints=ReflectorEchoRoutes.available(a,foe,i);
        ACTIVE.set(f);
        try{
            ProjectileSpells.release(a,t,i,f.mode,original);
            if(fusion(i)){
                if(!f.roundEntered||!f.paid||!f.inserted||f.roundBody==null||!owns(f,false)
                    ||!roundBody(f.roundBody,a,i)||ammo(i)!=f.beforeAmmo-1||!SHOTS.containsKey(f.roundBody))return false;
                ROUNDS.put(f.roundBody,true);
            }
            if(f.echoPoints>0F){
                if(!f.inserted||f.echoBody==null||!owns(f,false)||!ReflectorEchoRoutes.paid(i,f.echoPoints)
                    ||!ReflectorEchoRoutes.exactBody(f.echoBody,a,i,f.echoPoints))return false;
                ECHO_ARMED.put(f.echoBody,true);
                ReflectorEchoRoutes.spent(a);
            }
            return f.inserted;
        }catch(EchoDeclined declined){return false;}
        finally{
            if(f.roundBody!=null&&!ROUNDS.containsKey(f.roundBody)){SHOTS.remove(f.roundBody);f.roundBody.discard();}
            if(f.echoBody!=null&&!ECHO_ARMED.containsKey(f.echoBody)){SHOTS.remove(f.echoBody);f.echoBody.discard();}
            if(f.paid)NEXT.put(a,a.level().getGameTime()+40);
            ACTIVE.remove();
        }
    }
    public static boolean enterRound(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();
        if(f==null||f.caster!=a||!fusion(f.skill))return true;
        if(f.roundEntered||mode!=2||f.skill!=i||key!=f.key||!owns(f,true)||ammo(i)!=f.beforeAmmo)return false;
        return f.roundEntered=true;
    }
    public static boolean roundPay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeCost){
        var f=ACTIVE.get();if(f==null||a!=f.caster||!fusion(f.skill))return nativeCost.getAsBoolean();
        if(!f.roundEntered||mode!=2||f.skill!=i||ammo(i)!=f.beforeAmmo)return true;
        var funds=TensuraStorages.getExistenceFrom(a);if(funds==null)return true;
        double mp=funds.getMagicule(),aura=funds.getAura();
        if(payment(a,i,mode,nativeCost))return true;
        return funds!=TensuraStorages.getExistenceFrom(a)||!Double.isFinite(funds.getMagicule())
            ||Math.abs(mp-funds.getMagicule()-200D)>1e-6||funds.getAura()!=aura||ammo(i)!=f.beforeAmmo;
    }
    public static boolean insertRound(Level w,Entity p,ManasSkillInstance i,LivingEntity a,int key,int m,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.caster||!fusion(f.skill))return stock.getAsBoolean();
        if(m!=2||key!=f.key||i!=f.skill||!f.roundEntered||f.roundBody!=null||ammo(i)!=f.beforeAmmo
            ||!roundBody(p,f.caster,i)||!p.position().equals(a.getEyePosition()))throw new EchoDeclined();
        f.roundBody=p;
        if(!insert(w,p,a,stock)||((ServerLevel)w).getEntity(p.getUUID())!=p
            ||!owns(f,false)||ammo(i)!=f.beforeAmmo||!roundBody(p,f.caster,i))throw new EchoDeclined();
        return true;
    }
    static Mob roundRecipient(Entity p,Vec3 center){
        var f=SHOTS.get(p);var t=f==null?null:f.foe.get();
        return t!=null&&CONTACT.get()==p&&round(p)&&p.position().equals(center)&&live(p,t)?t:null;
    }
    static boolean spendRound(Entity p){return Boolean.TRUE.equals(ROUNDS.replace(p,false));}
    public static boolean echoPress(LivingEntity actor,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();
        if(f==null||actor!=f.caster||f.echoPoints<=0F)return true;
        if(f.skill!=i||f.key!=key||mode!=0||f.echoEntered||!owns(f,true)
            ||ReflectorEchoRoutes.available(f.caster,f.target,i)!=f.echoPoints)throw new EchoDeclined();
        return f.echoEntered=true;
    }
    public static boolean echoInsert(Level w,Entity e,LivingEntity actor,ManasSkillInstance i,int key,int mode,
            BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||actor!=f.caster||f.echoPoints<=0F)return stock.getAsBoolean();
        if(!f.echoEntered||f.skill!=i||key!=f.key||mode!=0||f.spawn||w!=actor.level()||e.level()!=w
            ||!owns(f,false)||ReflectorEchoRoutes.available(f.caster,f.target,i)!=f.echoPoints
            ||!ProjectileSpells.echoShot(e)||!ReflectorEchoRoutes.exactBody(e,f.caster,i,f.echoPoints)){
            if(e instanceof io.github.manasmods.tensura.entity.projectile.magic.ReflectorEchoProjectile&&e.level()==w)e.discard();
            throw new EchoDeclined();
        }
        f.spawn=true;f.echoBody=e;
        SHOTS.put(e,new Flight(new WeakReference<>(f.caster),new WeakReference<>(f.target),new WeakReference<>(i),w.getGameTime()+20));
        if(!stock.getAsBoolean()||e.isRemoved()||!owns(f,false))throw new EchoDeclined();
        return f.inserted=true;
    }
    public static boolean scaledPayment(LivingEntity a,ManasSkillInstance i,int mode,float mult,BooleanSupplier nativePayment){
        var f=ACTIVE.get();
        if(f==null||f.caster!=a)return nativePayment.getAsBoolean();
        if(!cannon(i)||mult!=1F||power(i)!=0)return true;
        return payment(a,i,mode,nativePayment);
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePayment){
        var f=ACTIVE.get();
        if(f==null||f.caster!=a)return nativePayment.getAsBoolean();
        if(f.tried||f.skill!=i||mode!=f.mode||!owns(f,true)||i.onCoolDown(mode)||!i.canActivateSkill(f.caster,mode))return true;
        f.tried=true;
        f.paid=!nativePayment.getAsBoolean();
        return !f.paid;
    }
    public static boolean sphereRelease(LivingEntity a,ManasSkillInstance i,int held,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.caster!=a)return true;
        if(i!=f.skill||!sphere(i)||key!=f.key||mode!=f.mode||held!=(mode==1?40:80))return false;
        // These provider release bodies only advertise their costs. Use the native helper
        // exactly once before any native mastery, spawn, or effect; never modify balances directly.
        return !payment(a,i,mode,()->EnergyHelper.isOutOfEnergy(a,i,mode));
    }
    public static boolean insert(Level l,Entity shot,LivingEntity caster,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.caster!=caster)return stock.getAsBoolean();
        String kind=fusion(f.skill)?"FusionistProjectile":slash(f.skill)||cannon(f.skill)?"AuraSlashProjectile":fireball(f.skill)?"FireBallProjectile":sphere(f.skill)?f.mode==1?"FloatSphereProjectile":"GravitySphereProjectile":"SpaceCutProjectile";
        if(!f.paid||f.spawn||l!=caster.level()||shot.level()!=l||!owns(f,false)
            ||!(shot instanceof Projectile p)||p.getOwner()!=caster||!ProjectileSpells.marked(shot)
            ||!shot.getClass().getName().equals(PROJECTILES+kind))return false;
        f.spawn=true;
        SHOTS.put(shot,new Flight(new WeakReference<>(f.caster),new WeakReference<>(f.target),
            new WeakReference<>(f.skill),l.getGameTime()+20));
        try{return f.inserted=stock.getAsBoolean();}
        finally{if(!f.inserted){SHOTS.remove(shot);shot.discard();}}
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(event.getEntity() instanceof Mob a){
            var c=CHARGES.get(a);
            if(c!=null)finishCharge(a,c.skill);
        }
    }
    private static final ThreadLocal<DamageSource> AURA_SLASH_HURT=new ThreadLocal<>();
    static boolean exactAuraSlashContact(Entity target,DamageSource source){
        return source!=null&&AURA_SLASH_HURT.get()==source&&liveAuraSlashContact(target,source);
    }
    public static boolean auraSlashNativeHurt(Entity body,Entity target,DamageSource source,BooleanSupplier actualHurt){
        if(!ScopedLionVessel.enabled()||AURA_SLASH_HURT.get()!=null||source==null
            ||source.getDirectEntity()!=body||!liveAuraSlashContact(target,source))return actualHurt.getAsBoolean();
        AURA_SLASH_HURT.set(source);
        try{return actualHurt.getAsBoolean();}finally{AURA_SLASH_HURT.remove();}
    }
    private static boolean liveAuraSlashContact(Entity target,DamageSource source){
        if(source==null||!source.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.AURA_SLASH)
            ||!(source instanceof io.github.manasmods.tensura.damage.TensuraDamageSource attributed))return false;
        var shot=source.getDirectEntity();
        if(shot==null||CONTACT.get()!=shot
            ||shot.getClass()!=io.github.manasmods.tensura.entity.projectile.magic.AuraSlashProjectile.class
            ||!ProjectileSpells.marked(shot)||!live(shot,target)||attributed.tensura$getAbilityMode()!=0)return false;
        var f=SHOTS.get(shot);
        if(f==null||f.foe.get()!=target||f.caster.get()!=source.getEntity())return false;
        var learned=f.learned.get();var payload=attributed.tensura$getAbilityInstance();
        return learned!=null&&payload!=null&&slash(learned)&&learned.getSkill()==payload.getSkill();
    }

    static boolean exactDimensionContact(Entity target,DamageSource source){
        if(source==null||!source.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.SPACE_ELEMENTAL)
            ||!(source instanceof io.github.manasmods.tensura.damage.TensuraDamageSource attributed))return false;
        var shot=source.getDirectEntity();
        if(shot==null||CONTACT.get()!=shot||
            shot.getClass()!=io.github.manasmods.tensura.entity.projectile.magic.SpaceCutProjectile.class||
            !ProjectileSpells.marked(shot)||!live(shot,target)||attributed.tensura$getAbilityMode()!=0)return false;
        var f=SHOTS.get(shot);
        if(f==null||f.foe.get()!=target||f.caster.get()!=source.getEntity())return false;
        var learned=f.learned.get();var payload=attributed.tensura$getAbilityInstance();
        return learned!=null&&payload!=null&&learned.getSkill()==payload.getSkill()
            &&"tensura:dimension_cutter".equals(learned.getSkillId().toString())
            &&io.github.manasmods.tensura.damage.TensuraDamageHelper.isSpatialDamage(source);
    }
    public static boolean live(Entity p,Entity contact){
        var f=SHOTS.get(p);
        if(f==null||!(p.level() instanceof ServerLevel l)||p.isRemoved()||l.getGameTime()>=f.end)return false;
        Mob a=f.caster.get(),t=f.foe.get();
        var i=f.learned.get();
        if(!stable(a,t,i)||a.level()!=l||!(p instanceof Projectile shot)||shot.getOwner()!=a
            ||contact!=null&&contact!=t)return false;
        if(fusion(i)&&(!ROUNDS.containsKey(p)||!roundBody(p,a,i)))return false;
        if(ProjectileSpells.echoShot(p)&&(!ECHO_ARMED.containsKey(p)||!ReflectorEchoRoutes.tune(a,i)))return false;
        // Before the first status hit the target must still be useful and contained.
        if(sphere(i)&&CONTACT.get()!=p&&!sphereTerrain(t,i))return false;
        Vec3 from=p.position();
        return clear(l,p,from,contact==null?from.add(p.getDeltaMovement()):t.getEyePosition(),a,t);
    }
    static void revokeEcho(Entity e,Entity next,boolean left){
        for(var entry:new java.util.ArrayList<>(SHOTS.entrySet())){
            var p=entry.getKey();var f=entry.getValue();
            if(p==null||!ProjectileSpells.echoShot(p)&&!round(p)||p.level()!=e.level())continue;
            var a=f.caster.get();var t=f.foe.get();
            if(e==a&&(left||next!=t)||e==t&&(left||next!=a)){
                ROUNDS.remove(p);ECHO_ARMED.remove(p);SHOTS.remove(p);p.discard();
            }
        }
    }
    public static void impact(Entity p,Entity contact,Runnable nativeImpact){
        if(!live(p,contact)||CONTACT.get()!=null){p.discard();return;}
        CONTACT.set(p);
        try{nativeImpact.run();}finally{CONTACT.remove();ROUNDS.remove(p);ECHO_ARMED.remove(p);SHOTS.remove(p);p.discard();}
    }
    public static boolean castContact(Entity shot,Entity target){
        return !ProjectileSpells.cutShot(shot)||live(shot,target);
    }
    public static boolean splitNext(Entity victim,DamageSource a,DamageSource b){
        var p=CONTACT.get();
        return p==null||(a.getDirectEntity()!=p&&b.getDirectEntity()!=p)||live(p,victim);
    }
}
