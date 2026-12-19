package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.intrinsic.DarknessTransformSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact native mode-0 Darkness Transform for independently opted-in holders. Never controls stock AI. */
final class ShadowImpPulse {
    static final ResourceLocation SKILL=ResourceLocation.parse("tensura:darkness_transform");
    private static final ResourceLocation OWL=ResourceLocation.parse("trnightmare:spirit_owl");
    private static final String OWL_ENTITY="com.github.hvnbael.trnightmare.entity.spirit.SpiritOwlEntity";
    private static final String OWL_BASE="com.github.hvnbael.trnightmare.entity.spirit.MediumElementSpiritEntity";
    private static final ResourceLocation IMP=ResourceLocation.parse("mysticism:shadow_imp");
    private static final String ROOT="io.github.Memoires.mysticism.";
    private static final String ENTITY=ROOT+"entity.monster.ShadowImpEntity";
    private static final String BALL=ROOT+"entity.projectile.ShadowBallProjectile";
    private static final String SPIKE=ROOT+"entity.magic.spike.DarknessSpikeEntity";
    private static final int SPACING=170, RETRY=18;
    private record Stock(Method animation,Field cooldown) {}
    private static final class Exact {
        static final Stock STOCK=load();
        private static Stock load(){
            try{
                if(!NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3"))return null;
                var type=Class.forName(ENTITY,false,ShadowImpPulse.class.getClassLoader());
                return new Stock(type.getMethod("getMiscAnimation"),type.getField("attackCooldown"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError failure){
                return null;
            }
        }
    }
    private record OwlStock(Method action,Method age,Field cooldown,Field calledLife,Field becomeGreater) {}
    private static final class OwlExact {
        static final OwlStock STOCK=load();
        private static OwlStock load(){
            try{
                if(!NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0"))return null;
                var type=Class.forName(OWL_BASE,false,ShadowImpPulse.class.getClassLoader());
                var cd=type.getDeclaredField("specialCooldown");
                var called=type.getDeclaredField("calledLife");
                var evol=type.getDeclaredField("becomeGreater");
                if(!cd.trySetAccessible()||!called.trySetAccessible()||!evol.trySetAccessible())return null;
                return new OwlStock(type.getMethod("spiritAction"),type.getMethod("spiritActionAge",float.class),cd,called,evol);
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError failure){
                return null;
            }
        }
    }
    private static final ThreadLocal<Mob> INPUT=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> AFTER_PULSE=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> AFTER_ATTEMPT=new WeakHashMap<>();
    private ShadowImpPulse(){}
    private static boolean globallyEnabled(){return Settings.enabled&&Settings.verifiedDefaults
        &&(Settings.shadowImpPulse||Settings.spiritOwlPulse)&&!Settings.legacyNativeAdapters;}
    private static boolean owl(Mob a){return a!=null&&OWL.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));}
    private static boolean supported(Mob a){
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(a.getType());
        return !Settings.blocked.contains(id.toString())&&(OWL.equals(id)
            ? Settings.spiritOwlPulse&&OWL_ENTITY.equals(a.getClass().getName())&&OwlExact.STOCK!=null
            : IMP.equals(id)&&Settings.shadowImpPulse&&ENTITY.equals(a.getClass().getName())&&Exact.STOCK!=null);
    }
    static boolean mediumResting(Mob a){
        var x=OwlExact.STOCK;
        if(x==null)return false;
        try{
            int cd=x.cooldown.getInt(a);
            float age=((Number)x.age.invoke(a,0F)).floatValue();
            // Stock's direct special has already completed. Leave ample room before it can run again.
            return cd>=15&&cd<=35&&age>=20&&age<=55&&Integer.valueOf(2).equals(x.action.invoke(a))
                &&x.calledLife.getInt(a)<0&&!x.becomeGreater.getBoolean(a);
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
    static boolean resting(Mob a,Mob t){
        var x=Exact.STOCK;
        if(x==null||!(a.level() instanceof ServerLevel l))return false;
        try{
            int cooldown=x.cooldown.getInt(a);
            if(!Integer.valueOf(0).equals(x.animation.invoke(a))||cooldown<4||cooldown>18)return false;
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
        // Stock can leave a flying ball or a spike behind even when the animation
        // has ended. Do not spend a competing pulse while that payload can hit.
        return l.getEntities(a,new AABB(a.position(),t.position()).inflate(8),e->{
            if(!(e instanceof TensuraProjectile p)||p.getOwner()!=a||!e.isAlive())return false;
            var name=e.getClass().getName();
            if(name.equals(BALL))return true;
            return name.equals(SPIKE)&&(!(p instanceof SpikeEntity s)||s.getAge()<s.getExtendingTick()
                ||s.getContactDamage()>0||s.getAoeDamage()>0);
        }).isEmpty();
    }
    private static boolean unowned(Mob a){
        if(!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&x.getPermanentOwner()==null&&x.getTemporaryOwner()==null
            &&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0;
    }
    static boolean authority(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!globallyEnabled()||a==null||!(target instanceof Mob t)||i==null||!supported(a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||!OfflinePackProjectileProfile.matches()
            ||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)
            ||!a.isAlive()||a.isRemoved()||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||!unowned(a)||!unowned(t)
            ||!(a instanceof net.minecraft.world.entity.TamableAnimal pet)||pet.isTame()||pet.isOrderedToSit()
            ||a.getTarget()!=t||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
            ||!VerifiedLanes.fieldOpponent(a,t)||!a.hasLineOfSight(t)||t.isInvulnerable()||t.hurtTime!=0||t.invulnerableTime>10
            ||a.distanceToSqr(t)>16||!a.getBoundingBox().inflate(5).intersects(t.getBoundingBox())
            ||t.hasEffect(MobEffects.DARKNESS)||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
            ||!SKILL.equals(i.getSkillId())||i.getModes()!=1||i.getSkill().getClass()!=DarknessTransformSkill.class
            ||!(i.getSkill() instanceof SpiritPulse.Scoped)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        var start=a.getEyePosition();var finish=t.getEyePosition();
        if(!DirectVoiceCannon.loaded(l,start,finish)||!DirectVoiceCannon.clear(l,a,start,finish)
            ||l.players().stream().anyMatch(p->a.getBoundingBox().inflate(8).intersects(p.getBoundingBox())))return false;
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;
        var s=(DarknessTransformSkill)i.getSkill();var store=SkillAPI.getSkillsFrom(a);
        return cfg!=null&&cfg.radius==5&&cfg.damage==2&&cfg.effectDuration==160&&cfg.magiculeCost==30
            &&s.getMagiculeCost(a,i,0)==30&&s.getAuraCost(a,i,0)==0&&!s.isAlreadyTransformed(a,null)
            &&store!=null&&store.getSkill(SKILL).orElse(null)==i&&TensuraStorages.getAbilityFrom(a)!=null
            &&(owl(a)?mediumResting(a):resting(a,t));
    }
    static void tick(EntityTickEvent.Post e){
        if(!globallyEnabled()||!(e.getEntity() instanceof Mob a)||!supported(a)
            ||!(a.level() instanceof ServerLevel l)||a.tickCount<8||a.tickCount%3!=0||INPUT.get()!=null
            ||!(a.getTarget() instanceof Mob t)||Combat.progressionBusy(a))return;
        long now=l.getGameTime();
        if(now-AFTER_PULSE.getOrDefault(a,-300L)<SPACING||now-AFTER_ATTEMPT.getOrDefault(a,-300L)<RETRY)return;
        var store=SkillAPI.getSkillsFrom(a);
        if(store==null||!store.getHeldSkills().isEmpty())return;
        var i=store.getSkill(SKILL).orElse(null);if(!authority(a,t,i))return;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),max=io.github.manasmods.tensura.util.EnergyHelper.getMaxMagicule(a);
        if(!Double.isFinite(mp)||!Double.isFinite(max)||mp<30+Math.max(1,max*.1))return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null)return;
        INPUT.set(a);AFTER_ATTEMPT.put(a,now);
        try{
            boolean used=slot.perform(a,i,0,()->authority(a,t,i)&&store.startHoldSkill(i,slot.index(),0)
                &&store.getHeldSkills().stream().anyMatch(h->h.matches(i.getSkill(),0,slot.index()))
                &&SpiritPulse.shadowImp(new Combat.FieldInput(a,t,i,null),slot.index()));
            if(used||mp-x.getMagicule()>0)AFTER_PULSE.put(a,now);
        }finally{
            INPUT.remove();
            var it=store.getHeldSkills().iterator();
            while(it.hasNext()){
                var h=it.next();if(!h.matches(i.getSkill(),0,slot.index()))continue;
                it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
}
