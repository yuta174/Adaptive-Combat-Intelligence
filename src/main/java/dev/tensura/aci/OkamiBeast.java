package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.intrinsic.BeastTransformationSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** A native self-press for the exact naturally learned Okami form. No imitation heal or owned toggle. */
public final class OkamiBeast {
    static final ResourceLocation SKILL=ResourceLocation.parse("tensura:beast_transformation");
    private static final ResourceLocation OKAMI=ResourceLocation.parse("mysticism:okami");
    private static final String CLASS="io.github.Memoires.mysticism.entity.monster.OkamiEntity";
    private static final ResourceLocation FORM_ATTACK=ResourceLocation.parse("tensura:beast");
    private static final ResourceLocation FORM_ENERGY=ResourceLocation.parse("tensura:beast_energy");
    private static final int RETRY=80;
    private static final WeakHashMap<Mob,Long> LAST=new WeakHashMap<>();
    private static final ThreadLocal<Attempt> PRESS=new ThreadLocal<>();
    private static final class Addon {
        static final boolean MATCH=match();
        private static boolean match(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private static final class Attempt {
        final Mob actor,foe;
        final ManasSkillInstance skill;
        final int key;
        boolean entered,checked;
        Attempt(Mob actor,Mob foe,ManasSkillInstance skill,int key){this.actor=actor;this.foe=foe;this.skill=skill;this.key=key;}
    }
    private OkamiBeast(){}
    private static boolean on(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.okamiBeast&&!Settings.legacyNativeAdapters;}
    private static boolean configured(BeastTransformationSkill skill,Mob actor,ManasSkillInstance i){
        var cfg=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).BeastTransformation;
        return cfg!=null&&cfg.transformationDuration==3600&&cfg.transformationDurationMastered==7200&&cfg.cooldown==1200
            &&skill.getMagiculeCost(actor,i,0)==0&&skill.getAuraCost(actor,i,0)==0;
    }
    private static boolean noForeignForm(Mob actor){
        if(actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BEAST_TRANSFORMATION))
            ||actor.getActiveEffects().stream().anyMatch(e->e.getEffect().is(TensuraTags.MobEffects.TRANSFORMATION)))return false;
        var interference=actor.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE));
        if(interference!=null&&interference.getAmplifier()>=1)return false;
        // Fail closed rather than overwrite a leftover or foreign named modifier.
        for(var type:java.util.List.of(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
            net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)){
            var attr=actor.getAttribute(type);if(attr!=null&&attr.getModifier(FORM_ATTACK)!=null)return false;
        }
        for(var type:java.util.List.of(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE,
            io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_AURA,
            io.github.manasmods.tensura.registry.attribute.TensuraAttributes.LIMITED_SPIRITUAL_MAX_MAGICULE,
            io.github.manasmods.tensura.registry.attribute.TensuraAttributes.LIMITED_SPIRITUAL_MAX_AURA)){
            var attr=actor.getAttribute(type);if(attr!=null&&attr.getModifier(FORM_ENERGY)!=null)return false;
        }
        return true;
    }
    private static boolean unowned(Mob a){
        if(!NativeOwnership.confirmedUnowned(a)||SerpentLance.summoned(a))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        return x!=null&&x.getPermanentOwner()==null&&x.getTemporaryOwner()==null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0;
    }
    static boolean ready(Mob a,Mob t,ManasSkillInstance i){
        if(!on()||a==null||t==null||i==null||!CLASS.equals(a.getClass().getName())
            ||!OKAMI.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||l.getEntity(a.getUUID())!=a
            ||t.level()!=l||l.getEntity(t.getUUID())!=t||!Addon.MATCH||!OfflinePackProjectileProfile.matches()
            ||Settings.blocked.contains(OKAMI.toString())||Combat.operatorDisabled(a)||StockCastOwnership.blocksAci(a)
            ||!a.isAlive()||a.isRemoved()||a.isNoAi()||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.hasCustomName()||a.getMainHandItem().getItem() instanceof ProjectileWeaponItem
            ||!unowned(a)||!unowned(t)||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
            ||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||t.isInvulnerable()
            ||a.distanceToSqr(t)>64||!a.hasLineOfSight(t)||a.getHealth()>a.getMaxHealth()*.55
            ||!SKILL.equals(i.getSkillId())||i.getModes()!=1||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.getSkill().getClass()!=BeastTransformationSkill.class||!noForeignForm(a))return false;
        var s=SkillAPI.getSkillsFrom(a);
        return configured((BeastTransformationSkill)i.getSkill(),a,i)
            &&s!=null&&s.getSkill(SKILL).orElse(null)==i&&TensuraStorages.getAbilityFrom(a)!=null
            &&l.players().stream().noneMatch(p->new AABB(a.position(),t.position()).inflate(14).intersects(p.getBoundingBox()));
    }
    static void tick(EntityTickEvent.Post e){
        if(!on()||!(e.getEntity() instanceof Mob a)||!OKAMI.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel level)||a.tickCount<8||a.tickCount%10!=0||PRESS.get()!=null
            ||level.getGameTime()-LAST.getOrDefault(a,-RETRY*2L)<RETRY||!(a.getTarget() instanceof Mob t)||Combat.progressionBusy(a))return;
        var store=SkillAPI.getSkillsFrom(a);
        if(store==null||!store.getHeldSkills().isEmpty())return;
        var i=store.getSkill(SKILL).orElse(null);if(!ready(a,t,i))return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null)return;
        var f=new Attempt(a,t,i,slot.index());
        LAST.put(a,level.getGameTime());PRESS.set(f);
        try{
            slot.perform(a,i,0,()->ready(a,t,i)&&store.startHoldSkill(i,slot.index(),0));
        }finally{
            PRESS.remove();
            var iter=store.getHeldSkills().iterator();
            while(iter.hasNext()){
                var held=iter.next();if(!held.matches(i.getSkill(),0,slot.index()))continue;
                iter.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity actor,int key,int mode){
        var f=PRESS.get();
        if(f==null||f.actor!=actor)return true;
        if(f.entered||f.skill!=i||f.key!=key||mode!=0||!ready(f.actor,f.foe,i))return false;
        f.entered=true;
        return true;
    }
    public static boolean insufficient(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=PRESS.get();
        if(f==null||f.actor!=actor)return original.getAsBoolean();
        if(!f.entered||f.checked||f.skill!=i||mode!=0||!ready(f.actor,f.foe,i))return true;
        f.checked=true;
        // Let Tensura own the energy check; no effect reconstruction or resource overwrite.
        return original.getAsBoolean()||!ready(f.actor,f.foe,i);
    }
}
