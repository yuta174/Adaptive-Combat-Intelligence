package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.extra.SteelStrengthSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.human.FolgenEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import java.util.function.BooleanSupplier;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Private exact natural-holder lane. No generic humanoid enable or persistent toggle. */
public final class FolgenSteel {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:steel_strength");
    private static final ResourceLocation CAST=ResourceLocation.parse("tensura:folgen");
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final class Frame {
        final Mob actor,foe;
        final SkillStorage book;
        final ManasSkillInstance skill;
        final int key;
        boolean storing,dispatched;
        Frame(Mob a,Mob f,SkillStorage b,ManasSkillInstance i,int k){actor=a;foe=f;book=b;skill=i;key=k;}
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private FolgenSteel(){}
    static void tick(EntityTickEvent.Post e){
        if(e.getEntity() instanceof Mob a&&(a.tickCount&7)==0&&actorAllowed(a))cast(a);
    }
    private static boolean actorAllowed(Mob a){
        return Settings.folgenSteel&&a.getClass()==FolgenEntity.class
            &&BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).equals(CAST)||MemoiresSteel.identified(a);
    }
    private static boolean live(Mob m,ServerLevel l){
        return m.isAlive()&&!m.isRemoved()&&!m.isNoAi()&&!m.isBaby()&&!m.isSleeping()
            &&!m.isPassenger()&&!m.isVehicle()&&!m.isUsingItem()&&l.getEntity(m.getUUID())==m
            &&!Combat.operatorDisabled(m)&&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString())
            &&NativeOwnership.confirmedUnowned(m)&&!StockCastOwnership.blocksAci(m)&&!SerpentLance.summoned(m);
    }
    private static boolean intent(Mob a,Mob foe){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!actorAllowed(a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()).getNamespace().equals("minecraft")
            ||!a.isWithinMeleeAttackRange(foe)||!a.hasLineOfSight(foe)||a.isShiftKeyDown()
            ||a.getMainHandItem().getItem() instanceof ProjectileWeaponItem
            ||a.getTarget()!=foe||Combat.currentHostile(a)!=foe
            ||!live(a,l)||!live(foe,l)||!VerifiedLanes.fieldOpponent(a,foe)
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN)))return false;
        if(!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches())return false;
        if(MemoiresSteel.identified(a))return MemoiresSteel.qualified(a,foe,l);
        return (Settings.namespaces.contains("tensura")||Settings.entities.contains(CAST.toString()))
            &&a.getHealth()<=a.getMaxHealth()*.8F&&a.getLastHurtByMob()==foe
            &&a.tickCount-a.getLastHurtByMobTimestamp()>=0&&a.tickCount-a.getLastHurtByMobTimestamp()<=60;
    }
    private static boolean ready(Mob a,Mob foe,SkillStorage book,ManasSkillInstance i){
        if(!intent(a,foe)||book==null||i==null||book.getSkill(ID).orElse(null)!=i
            ||i.getSkill().getClass()!=SteelStrengthSkill.class||i.getModes()!=1||i.isTemporarySkill()
            ||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!book.getHeldSkills().isEmpty())return false;
        var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).SteelStrength;
        var en=TensuraStorages.getExistenceFrom(a);var skill=(SteelStrengthSkill)i.getSkill();
        return cfg!=null&&cfg.magiculeCost==30&&cfg.strengthenDuration==600&&cfg.strengthenLevel==2&&cfg.cooldown==3
            &&en!=null&&Double.isFinite(en.getMagicule())&&en.getMagicule()>=30
            &&skill.getMagiculeCost(a,i,0)==30&&skill.getAuraCost(a,i,0)==0
            &&en.getHarvestTick()<=0&&en.getHarvestGiftTick()<=0;
    }
    private static void cast(Mob a){
        if(INPUT.get()!=null||!(a.getTarget() instanceof Mob foe)||!intent(a,foe))return;
        var book=SkillAPI.getSkillsFrom(a);
        var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!ready(a,foe,book,i))return;
        var slot=NativeSlot.choose(a,i,0,true);
        // An existing player's/native preset entry belongs to its existing controller.
        if(slot==null||!slot.temporary())return;
        INPUT.set(new Frame(a,foe,book,i,slot.index()));
        try{slot.perform(a,i,0,()->ready(a,foe,book,i)&&book.startHoldSkill(i,slot.index(),0));}
        finally{
            INPUT.remove();
            var held=book.getHeldSkills().iterator();
            while(held.hasNext()) if(held.next().matches(i.getSkill(),0,slot.index())){
                held.remove();
                i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
    public static boolean scoped(LivingEntity a){var f=INPUT.get();return f!=null&&f.actor==a;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier nativeCall){
        var f=INPUT.get();
        if(f==null||f.actor!=a||f.storing||f.skill!=i||f.key!=key||mode!=0)return false;
        f.storing=true;
        try{return nativeCall.getAsBoolean()&&f.dispatched;}catch(Declined expected){return false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable nativePress){
        var f=INPUT.get();
        // ACTIVATE_SKILL listeners may retarget/veto or replace the instance before this call.
        // Abort before Manas registers any hold or modifiers for the changed input.
        if(f==null||f.actor!=a||!f.storing||f.dispatched||f.skill!=i||f.key!=key||mode!=0
            ||!ready(f.actor,f.foe,f.book,f.skill))throw new Declined();
        f.dispatched=true;
        nativePress.run();
        if(MemoiresSteel.identified(f.actor)&&f.actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN)))
            MemoiresSteel.readied(f.actor);
    }
}
