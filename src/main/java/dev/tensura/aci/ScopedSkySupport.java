package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedSkyBuffAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Native Troia support and Enchant Armor only; never a global buff or default. */
public enum ScopedSkySupport implements AciApi.Adapter {
    TROIA("troia","TroiaMagic",0,1,10000,12), ARMOR("sky_dragon_enchant","SkyDragonEnchantMagic",2,3,9000,10);
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.";
    public static final String SKY=PKG+"SkyDragonMagic", BUFF=SKY+"$Buffs";
    final String id,type;final int mode,modes,cost,cooldown;
    ScopedSkySupport(String id,String type,int mode,int modes,int cost,int cooldown){
        this.id=id;this.type="com.github.hvnbael.trnightmare.ability.magic.wind.skydragon."+type;
        this.mode=mode;this.modes=modes;this.cost=cost;this.cooldown=cooldown;
    }
    private static final class Pinned {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface BuffSnapshot {
        long aci$armorUntil();
        float aci$armorPower();
    }
    private record Lease(Frame frame,Object buff,long until,float power){}
    private static final Map<UUID,Lease> ARMORS=new HashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>(), TROIA_WRITE=new ThreadLocal<>();
    private static final class Rejected extends RuntimeException {Rejected(){super(null,null,false,false);}}
    private static final class Frame{
        final Mob a,foe;final ManasSkillInstance i;final ScopedSkySupport f;final ServerLevel world;final int key;
        boolean paying,paid,entered,issued,healed,done,revoked;Lease owned;
        Frame(Mob a,Mob foe,ManasSkillInstance i,ScopedSkySupport f,int key){
            this.a=a;this.foe=foe;this.i=i;this.f=f;this.key=key;world=(ServerLevel)a.level();
        }
        boolean live(){return !revoked&&valid(a,foe,i,f);}
        boolean armed(){var slots=TensuraStorages.getAbilityFrom(a);
            return live()&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),f.mode);}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSkySupport
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Pinned.MATCH&&StockCastOwnership.pinnedPair();}
    private static ScopedSkySupport shape(Mob a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!enabled()||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Magic m))return null;
        try{
            ScopedSkySupport f=null;for(var q:values())if(q.id.equals(i.getSkillId().getPath())&&q.type.equals(m.getClass().getName()))f=q;
            if(f==null||f.modes!=i.getModes()||a!=null&&(m.getCastingTime(i,a)!=10||m.getMagiculeCost(a,i,f.mode)!=f.cost||m.getAuraCost(a,i,f.mode)!=0))return null;
            var cfg=NightmareSkyDragonMagicConfig.get();
            if(cfg.General.supportRange!=16)return null;
            if(f==TROIA){
                var c=cfg.Troia;return c.cooldown==12&&c.healFraction==.3f&&c.toleranceSeconds==60&&c.tolerancePerCast==.25f
                    &&c.minimumEffectiveness==.25f&&c.cleanse?f:null;
            }
            var c=cfg.Enchant;return c.cooldown==10&&c.durationSeconds==30&&c.armorReduction==.3f&&c.armorCap==.75f?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static ScopedSkySupport adapter(ManasSkillInstance i){return shape(null,i);}
    private static boolean valid(Mob a,LivingEntity t,ManasSkillInstance i,ScopedSkySupport f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||!t.isPickable()||a.isBaby()||t.isBaby()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||SkyDragonMagic.forced(a)||a.isSleeping()||a.isUsingItem()||a.distanceToSqr(t)>100
            ||!a.hasLineOfSight(t)||w.getNearestPlayer(a,32)!=null||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var s=SkillAPI.getSkillsFrom(a);var box=new AABB(a.getEyePosition(),a.getEyePosition()).inflate(18,4,18);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean cleanable(Holder<MobEffect> h){
        return h==MobEffects.MOVEMENT_SLOWDOWN||h==MobEffects.POISON||h==MobEffects.WEAKNESS
            ||h.equals(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS));
    }
    private boolean need(Mob a){
        if(this==TROIA)return a.getHealth()<a.getMaxHealth()*.72f
            ||a.getActiveEffects().stream().anyMatch(e->cleanable(e.getEffect()));
        return !ScopedSkyBuffAccess.aci$buffs().containsKey(a.getUUID())
            &&a.getHealth()<=a.getMaxHealth()*.9f&&a.getHealth()>a.getMaxHealth()*.2f;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,ScopedSkySupport f){
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=f.cost+.1*max
            &&!i.onCoolDown(f.mode)&&i.canActivateSkill(a,f.mode);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=shape(a,i);return valid(a,a.getTarget(),i,f)&&f.need(a)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return SkyDragonMagic.supportTarget(a)==a;
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return mode;}
    public double priority(){return this==TROIA?91:83;}
    public double range(Mob a,ManasSkillInstance i){return 10;}
    public int castTicks(Mob a,ManasSkillInstance i){return 10;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!(t instanceof Mob mob)||!aim(a,t,i))return false;
        var f=shape(a,i);if(f==null)return false;
        var x=new Frame(a,mob,i,f,key);ACTIVE.set(x);
        try{stock.run();x.done=x.paid&&x.entered&&x.issued&&i.onCoolDown(f.mode);return x.done;}
        catch(Rejected stopped){return false;}finally{if(!x.done)x.revoked=true;ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity caster,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=caster)return stock.getAsBoolean();
        if(x.i!=i||x.f.mode!=mode||x.paid||x.paying||x.entered||!x.armed()||!x.f.need(x.a)||!budget(x.a,i,x.f)
            ||SkyDragonMagic.supportTarget(x.a)!=x.a)return true;
        x.paying=true;try{boolean denied=stock.getAsBoolean();x.paid=!denied;return denied;}finally{x.paying=false;}
    }
    public static void enter(LivingEntity caster,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=caster){stock.run();return;}
        if(x.i!=i||x.f.mode!=mode||!x.paid||x.entered||!x.armed()||!x.f.need(x.a)||SkyDragonMagic.supportTarget(x.a)!=x.a)throw new Rejected();
        x.entered=true;stock.run();if(!x.issued)throw new Rejected();
    }
    public static void support(ServerLevel w,LivingEntity a,LivingEntity r,int buffMode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=a){
            stock.run(); // A real external Defense re-application owns the slot, even if the timestamp matches.
            if(buffMode==2&&r!=null)ARMORS.remove(r.getUUID());
            return;
        }
        if(w!=x.world||r!=a||!x.entered||!x.paid||x.issued||buffMode!=(x.f==TROIA?-1:2)||!x.armed()||!x.f.need(x.a))
            throw new Rejected();
        if(x.f==TROIA){
            if(TROIA_WRITE.get()!=null)throw new Rejected();
            TROIA_WRITE.set(x);try{stock.run();x.issued=true;}finally{TROIA_WRITE.remove();}
            return;
        }
        stock.run();
        var buff=ScopedSkyBuffAccess.aci$buffs().get(a.getUUID());
        if(buff instanceof BuffSnapshot b&&buff.getClass().getName().equals(BUFF)
            &&b.aci$armorUntil()==w.getGameTime()+600&&b.aci$armorPower()==.3f){
            var lease=new Lease(x,buff,b.aci$armorUntil(),b.aci$armorPower());
            ARMORS.put(a.getUUID(),lease);x.owned=lease;x.issued=true;
        }
    }
    public static void heal(LivingEntity t,float amount,Runnable original){
        var x=TROIA_WRITE.get();if(x==null){original.run();return;}
        if(x.a==t&&!x.healed&&x.armed()&&Float.isFinite(amount)&&amount>=0&&amount<=t.getMaxHealth()*.301f){
            x.healed=true;original.run();
        }
    }
    public static boolean cleanse(LivingEntity t,Holder<MobEffect> h,BooleanSupplier original){
        var x=TROIA_WRITE.get();
        return (x==null||x.a==t&&x.armed()&&cleanable(h))&&original.getAsBoolean();
    }
    public static Object state(LivingEntity a,Map<Object,Object> nativeMap, Object key, Supplier<Object> original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.get();
        if(x.f!=ARMOR||!x.entered||!x.paid||!x.armed()||!a.getUUID().equals(key)
            ||nativeMap!=(Object)ScopedSkyBuffAccess.aci$buffs()||nativeMap.containsKey(key))throw new Rejected();
        return original.get();
    }
    private static boolean matches(LivingEntity a,Lease l){
        var buff=ScopedSkyBuffAccess.aci$buffs().get(a.getUUID());
        return buff==l.buff&&buff instanceof BuffSnapshot b&&b.aci$armorUntil()==l.until&&b.aci$armorPower()==l.power;
    }
    public static float damageFactor(LivingEntity a,DamageSource d,Supplier<Float> stock){
        var l=ARMORS.get(a.getUUID());
        if(l==null||!matches(a,l))return stock.get();
        var x=l.frame;
        return x.a==a&&x.done&&x.live()&&d.getEntity()==x.foe&&d.getDirectEntity()==x.foe?stock.get():1;
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        ARMORS.values().removeIf(l->l.frame.world.getServer()==e.getServer()
            &&(l.frame.world.getGameTime()>=l.until||!matches(l.frame.a,l)));
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        ARMORS.values().removeIf(l->l.frame.world.getServer()==e.getServer());
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var t=event.getEntity();var next=event.getNewAboutToBeSetTarget();
        var a=ACTIVE.get();
        if(a!=null&&(a.a==t&&a.foe!=next||a.foe==t&&a.a!=next))a.revoked=true;
        for(var l:ARMORS.values()){
            var x=l.frame;if(x.world==w&&(x.a==t&&x.foe!=next||x.foe==t&&x.a!=next))x.revoked=true;
        }
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var t=e.getEntity();var a=ACTIVE.get();if(a!=null&&(a.a==t||a.foe==t))a.revoked=true;
        for(var l:ARMORS.values())if(l.frame.world==w&&(l.frame.a==t||l.frame.foe==t))l.frame.revoked=true;
    }
}
