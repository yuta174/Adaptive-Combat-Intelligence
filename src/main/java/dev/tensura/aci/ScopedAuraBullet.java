package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedAuraBulletConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.AuraBulletProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** Source-only native prepared Aura Bullet: exact tier two, no explosive charge or extra owner. */
public final class ScopedAuraBullet {
    public static final String P="io.github.manasmods.tensura.ability.battlewill.projectile.";
    public static final String BASE=P+"MagicBulletArt", MAX=P+"MaximumMagicBulletArt";
    private static final ResourceLocation MAGIC=ResourceLocation.parse("tensura:magic_bullet"),
        MAXIMUM=ResourceLocation.parse("tensura:maximum_magic_bullet");
    private static final class Profile {
        static final boolean VALID=OfflinePackProjectileProfile.matches()
            ||OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Shot> COMMIT=new ThreadLocal<>();
    static final String TIER="PowerScale", BODY="BulletID";
    private static final class Shot {
        final Mob actor,foe;final ManasSkillInstance skill;final AuraBulletProjectile projectile;
        boolean attempted,paid;
        Shot(Mob a,Mob f,ManasSkillInstance s,AuraBulletProjectile p){actor=a;foe=f;skill=s;projectile=p;}
    }
    private ScopedAuraBullet(){}
    static boolean shape(ManasSkillInstance s){
        if(s==null||s.getModes()!=1||!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedAuraBullets
            ||Settings.legacyNativeAdapters||!Profile.VALID||!StockCastOwnership.pinnedPair())return false;
        var cls=s.getSkill().getClass().getName();
        return MAGIC.equals(s.getSkillId())&&cls.equals(BASE)||MAXIMUM.equals(s.getSkillId())&&cls.equals(MAX);
    }
    static boolean id(ManasSkillInstance i){return i!=null&&(MAGIC.equals(i.getSkillId())||MAXIMUM.equals(i.getSkillId()));}
    private static double aura(ManasSkillInstance i){return MAGIC.equals(i.getSkillId())?25:100;}
    private static float damage(ManasSkillInstance i){return MAGIC.equals(i.getSkillId())?12:27;}
    private static boolean pinned(ManasSkillInstance i){
        if(MAGIC.equals(i.getSkillId())){
            var x=ScopedAuraBulletConfig.Magic.aci$get();
            return x!=null&&x.auraCost==25&&x.holdTime==30&&x.holdTimeMastered==20
                &&x.maxMultiplier==10&&x.maxMultiplierMastered==20&&x.baseDamage==10;
        }
        var x=ScopedAuraBulletConfig.Maximum.aci$get();
        return x!=null&&x.auraCost==100&&x.holdTime==30&&x.holdTimeMastered==20
            &&x.maxMultiplier==15&&x.maxMultiplierMastered==30&&x.baseDamage==25;
    }
    static boolean stable(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!shape(i)||!pinned(i)||a.getClass()!=GoblinEntity.class||!(t instanceof Zombie z)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||z.getTarget()!=a||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||z.isNoAi()||!t.isPickable()||t.isInvulnerable()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()||a.isPassenger()||a.isVehicle()||NativeOrigins.changing(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)||a.distanceToSqr(t)<16
            ||a.distanceToSqr(t)>324||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getMastery()<0
            ||i.isMastered(a)||i.isToggled()||!i.canInteractSkill(a)||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!stable(a,a.getTarget(),i)||!(i.getSkill() instanceof TensuraSkill spell)||spell.getMagiculeCost(a,i,0)!=0
            ||spell.getAuraCost(a,i,0)!=aura(i)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        return funds(a,i);
    }
    private static boolean funds(Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(x.getAura())&&Double.isFinite(max)&&max>0
            &&x.getAura()>=2*aura(i)+Math.max(1,max*.1);
    }
    static boolean empty(ManasSkillInstance i){var tag=i.getTag();return tag==null||tag.getInt(BODY)==0&&tag.getInt(TIER)==0;}
    static boolean tier(AuraBulletProjectile p,ManasSkillInstance i){
        return p.getClass()==AuraBulletProjectile.class&&!p.isRemoved()&&p.isNoGravity()&&p.getSpeed()==2
            &&p.getDamage()==damage(i)&&p.getHitRadius()==0&&p.getExplosionRadius()==0&&p.getEffectRange()==0
            &&p.getMobEffect()==null&&p.getBurnTicks()==0&&p.getSecondaryDamage()==0&&!p.isPiercingEntity()&&!p.isPiercingBlock();
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,ProjectileSpells.Prepared prep,Runnable nativeRelease){
        if(COMMIT.get()!=null||!(target instanceof Mob foe)||!candidate(a,i)||a.getTarget()!=foe||prep==null||!prep.present(a)
            ||!(prep.ownedEntity() instanceof AuraBulletProjectile p)||!p.noPhysics||!tier(p,i)||p.getOwner()!=a
            ||i.getTag()==null||i.getTag().getInt(TIER)!=20)return false;
        var slot=TensuraStorages.getAbilityFrom(a);if(slot==null||!slot.isAbilityInActivePreset(key,i.getSkill(),0))return false;
        var ctx=new Shot(a,foe,i,p);COMMIT.set(ctx);
        try{
            ProjectileSpells.release(a,foe,i,0,nativeRelease);
            return ctx.paid&&!p.noPhysics&&!p.isRemoved()&&tier(p,i)&&i.getTag().getInt(TIER)==0;
        }finally{COMMIT.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,float multiplier,BooleanSupplier nativePay){
        var c=COMMIT.get();if(c==null||a!=c.actor)return nativePay.getAsBoolean();
        if(c.attempted||i!=c.skill||mode!=0||multiplier!=2||!stable(c.actor,c.foe,i)||!funds(c.actor,i)
            ||!tier(c.projectile,i)||!c.projectile.noPhysics||c.projectile.getOwner()!=a)return true;
        c.attempted=true;
        boolean unavailable=nativePay.getAsBoolean();c.paid=!unavailable;return unavailable;
    }
    static boolean safeFlight(Entity p,Mob a,LivingEntity foe,ManasSkillInstance i){
        if(!(p instanceof AuraBulletProjectile shot)||!tier(shot,i)||p.noPhysics||p.level()!=a.level()
            ||!stable(a,foe,i)||p.distanceToSqr(a)>1024)return false;
        var tag=p.getPersistentData();var w=(ServerLevel)a.level();long age=w.getGameTime()-tag.getLong("tensura_aci_aura_bullet_birth");
        var start=p.position();var speed=p.getDeltaMovement();var next=start.add(speed);
        return age>=0&&age<=94&&Double.isFinite(speed.lengthSqr())&&speed.lengthSqr()>0&&speed.lengthSqr()<=16
            &&w.hasChunksAt(BlockPos.containing(start),BlockPos.containing(next))
            &&w.clip(new ClipContext(start,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
}
