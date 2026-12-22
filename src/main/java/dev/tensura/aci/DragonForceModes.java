package dev.tensura.aci;
import io.github.manasmods.tensura.util.EnergyHelper;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLightningDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWhiteDragonMagicConfig;
import com.github.hvnbael.trnightmare.ability.skill.EveryTickSkill;
import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Leases an exact native self-toggle. All effect, drain and mastery writes remain in the provider. */
public final class DragonForceModes {
    static final String LEASE_TAG="tensura_aci_dragon_force_234";
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.";
    private static final int WINDOW=105, SPACING=240;
    private static final double START=30000, UPKEEP=250;
    private static final double DRIVE_START=5000, DRIVE_UPKEEP=100;
    public interface DriveWoven {}
    enum Form {
        FIRE("fire","fire.firedragon.Fire"), IRON("iron","earth.steel.Iron"),
        LIGHTNING("lightning","lightning.lightningdragon.Lightning"), SKY("sky","wind.skydragon.Sky"),
        POISON("poison","water.poison.Poison"),
        SHADOW_DRIVE("shadow_drive","shadow.dragon.ShadowDriveMagic",.25D),
        WHITE_DRIVE("white_drive","light.dragon.WhiteDriveMagic",.2D);
        final ResourceLocation id;final String type;final ResourceLocation modifier;final double speed;
        Form(String n,String c){id=ResourceLocation.parse("trnightmare:"+n+"_dragon_force");type=PREFIX+c+"DragonForceMagic";modifier=null;speed=0;}
        Form(String n,String c,double speed){id=ResourceLocation.parse("trnightmare:"+n);type=PREFIX+c;
            modifier=ResourceLocation.parse("trnightmare:"+n+"_speed");this.speed=speed;}
        boolean drive(){return modifier!=null;}
        boolean enabled(){return drive()?Settings.dragonDrives:Settings.dragonForceModes;}
    }
    private static final Form[] FORMS=Form.values();
    private static final class Lease {
        final Form form;final WeakReference<ManasSkillInstance> skill;final WeakReference<Mob> foe;final long until;
        long lastNativeTick=Long.MIN_VALUE,lastDriveBill=Long.MIN_VALUE;
        boolean drivePaid,driveAttempted,booting=true;
        AttributeModifier speed;
        Lease(Form form,ManasSkillInstance skill,Mob foe,long until){
            this.form=form;this.skill=new WeakReference<>(skill);this.foe=new WeakReference<>(foe);this.until=until;
        }
    }
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private record DriveExit(Form form,AttributeModifier owned,long until){}
    private static final Map<Mob,DriveExit> EXIT=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> STARTING=new ThreadLocal<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
        static final boolean PROVIDER=exactProvider();
        private static boolean exactProvider(){
            try{return NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException ex){return false;}
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&(Settings.dragonForceModes||Settings.dragonDrives)&&Settings.verifiedDefaults&&Settings.nightmaresMagic
          &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();
    }
    private static Form form(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!i.getSkillId().getNamespace().equals("trnightmare"))return null;
        for(Form f:FORMS)if(f.id.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass().getName().equals(f.type)&&(!f.drive()||i.getSkill() instanceof DriveWoven))return f;
        return null;
    }
    static boolean offered(ManasSkillInstance i){var f=form(i);return f!=null&&f.enabled()&&enabled()&&(!f.drive()||VerifiedLanes.pinnedCore());}
    private static boolean profile(Form f){
        try{
            return switch(f){
                case FIRE -> {var c=ConfigRegistry.getConfig(NightmareFireDragonMagicConfig.class).DragonForce;
                    yield c.activationCost==START&&c.magiculePerSecond==UPKEEP&&c.knockbackResistance==1&&c.masteryIntervalSeconds==30;}
                case IRON -> {var s=ConfigRegistry.getConfig(NightmareSteelMagicConfig.class);var c=s.IronDragonForce;
                    yield c.activationCost==START&&c.magiculePerSecond==UPKEEP&&c.knockbackResistance==.3&&c.extraReach==1.5&&c.masteryIntervalSeconds==30
                        &&s.IronDragonScales.armor>0&&s.IronDragonScales.armor<=20&&s.IronDragonScales.toughness>0&&s.IronDragonScales.toughness<=16;}
                case LIGHTNING -> {var c=ConfigRegistry.getConfig(NightmareLightningDragonMagicConfig.class).DragonForce;
                    yield c.activationCost==START&&c.magiculePerSecond==UPKEEP&&c.speedBonus==.2&&c.masteryIntervalSeconds==30;}
                case SKY -> {var c=ConfigRegistry.getConfig(NightmareSkyDragonMagicConfig.class).DragonForce;
                    yield c.activationCost==START&&c.magiculePerSecond==UPKEEP&&c.slowFalling&&c.masteryIntervalSeconds==30;}
                case POISON -> {var c=ConfigRegistry.getConfig(NightmarePoisonMagicConfig.class).PoisonDragonForce;
                    yield c.activationCost==START&&c.magiculePerSecond==UPKEEP&&c.poisonImmunity&&c.masteryIntervalSeconds==30;}
                case SHADOW_DRIVE -> {var c=ConfigRegistry.getConfig(NightmareShadowDragonMagicConfig.class).ShadowDrive;
                    yield c.activationCost==DRIVE_START&&c.magiculePerSecond==DRIVE_UPKEEP&&c.speedBonus==f.speed
                        &&c.physicalDodgeChance==.4F&&c.magicDodgeChance==.2F&&c.dragonForceCostMultiplier==.5D&&c.masteryIntervalSeconds==30;}
                case WHITE_DRIVE -> {var c=ConfigRegistry.getConfig(NightmareWhiteDragonMagicConfig.class).WhiteDrive;
                    yield c.activationCost==DRIVE_START&&c.magiculePerSecond==DRIVE_UPKEEP&&c.speedBonus==f.speed
                        &&c.damageMultiplier==1.2F&&c.masteryIntervalSeconds==30;}
            };
        }catch(RuntimeException|LinkageError unknown){return false;}
    }
    private static boolean live(Mob a,LivingEntity foe,SkillStorage book,ManasSkillInstance i,Form f){
        if(a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
          ||foe==null||foe.getClass()!=Zombie.class||foe.isBaby()||a.getTarget()!=foe||foe.level()!=l
          ||l.getEntity(foe.getUUID())!=foe||l.getEntity(a.getUUID())!=a
          ||!enabled()||!f.enabled()||!Combat.eligibleBaseDelayedAttack(a,foe)||a.isBaby()
          ||a.isSleeping()||a.isVehicle()||a.isPassenger()||a.isUsingItem()||a.isShiftKeyDown()
          ||a.distanceToSqr(foe)>144||NativeOrigins.changing(a)
          ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256)
          ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)
          ||!book.getHeldSkills().isEmpty()||form(i)!=f||book.getSkill(f.id).orElse(null)!=i
          ||!NativeOwnership.singleOwnerLane(a,foe,null)||i.isTemporarySkill()||i.shouldRemove()
          ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canBeToggled(a)||i.canTick(a)
          ||!(i.getSkill() instanceof EveryTickSkill)||!profile(f))return false;
        if(f.drive()&&(!VerifiedLanes.pinnedCore()||!Profile.PROVIDER||!(foe instanceof Mob t)||t.getTarget()!=a
          ||a.isNoAi()||t.isNoAi()||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||!a.hasLineOfSight(t)
          ||a.isInLiquid()||t.isInLiquid()||t.isPassenger()||t.isVehicle()||a.isAlliedTo(t)||t.isAlliedTo(a)
          ||l.getNearestPlayer(a,64)!=null||l.getNearestPlayer(t,64)!=null||!a.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED)
          ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE)||StockCastOwnership.blocksAci(a)
          ||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)))return false;
        // The five forms also amplify corresponding dragon-school casts. This lane qualifies
        // self protection/mobility only, never other Nightmare magic, copy adapters or other active forms.
        var known=book.getLearnedSkills();if(known.size()>128)return false;
        for(var learned:known){
            if(learned==i||learned.getSkillId()==null)continue;
            if(learned.getSkillId().getNamespace().equals("trnightmare")&&learned.getSkill() instanceof Magic)return false;
        }
        return true;
    }
    private static boolean need(Mob a,LivingEntity t,Form f){
        return switch(f){
            case FIRE,IRON -> a.getHealth()<=a.getMaxHealth()*.8f&&a.distanceToSqr(t)<=81;
            case LIGHTNING -> a.distanceToSqr(t)>=36;
            case SKY -> !a.onGround()&&a.fallDistance>=1.5f&&a.getDeltaMovement().y<-.08&&!a.hasEffect(MobEffects.SLOW_FALLING);
            case POISON -> a.hasEffect(MobEffects.POISON);
            case SHADOW_DRIVE -> a.getHealth()<=a.getMaxHealth()*.85F&&a.distanceToSqr(t)<=64;
            case WHITE_DRIVE -> a.onGround()&&t.onGround()&&a.distanceToSqr(t)>=36;
        };
    }
    private static boolean canStart(Mob a,LivingEntity t,SkillStorage book,ManasSkillInstance i,Form f){
        if(i==null||i.isToggled()||a.getPersistentData().contains(LEASE_TAG)||!live(a,t,book,i,f)
            ||!i.canActivateSkill(a,0)||!need(a,t,f)||a.tickCount<10)return false;
        if(f.drive()&&(i.isSubInstance()||i.getMastery()<0||!Double.isFinite(i.getMastery())
            ||a.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(f.modifier)!=null||EXIT.containsKey(a)))return false;
        var hp=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        // Reserve covers ordinary 100t provider upkeep and another native reserve interval;
        // activation and upkeep still collect whatever the native callback actually requires.
        return hp!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(hp.getMagicule())
            &&Double.isFinite(hp.getAura())&&hp.getMagicule()>=(f.drive()?DRIVE_START+10*DRIVE_UPKEEP:START+10*UPKEEP)+.1*max;
    }
    static boolean start(Mob a,LivingEntity foe,SkillStorage book){
        if(a.getClass()!=GoblinEntity.class||!(foe instanceof Mob t)||t.getClass()!=Zombie.class
          ||!enabled()||STARTING.get()!=null||a.getPersistentData().contains(LEASE_TAG))return false;
        long now=a.level().getGameTime();
        if(now-LAST.getOrDefault(a,-1000L)<SPACING)return false;
        for(Form f:FORMS){
            var i=book.getSkill(f.id).orElse(null);
            if(!canStart(a,t,book,i,f))continue;
            LAST.put(a,now); // throttle even rejected native request events
            try{
                boolean acted=ExtraToggles.change(a,book,i,true,()->{
                    if(!canStart(a,t,book,i,f))return false; // native event may replace target, skill or ownership
                    a.getPersistentData().putString(LEASE_TAG,f.id.toString());
                    i.getOrCreateTag().putUUID(LEASE_TAG,a.getUUID());
                    ACTIVE.put(a,new Lease(f,i,t,now+WINDOW));
                    STARTING.set(i);return true;
                });
                var lease=ACTIVE.get(a);if(lease!=null)lease.booting=false;
                if(marked(a,i)&&(!i.isToggled()||!validLease(a,book,i)))retire(a,book,i);
                return !f.drive()?acted:acted&&marked(a,i)&&validLease(a,book,i);
            }catch(RuntimeException|LinkageError failed){
                if(marked(a,i))retire(a,book,i);
                return false;
            }finally{STARTING.remove();}
        }
        return false;
    }
    private static boolean marked(Mob a,ManasSkillInstance i){
        var f=form(i);var b=i==null?null:i.getTag();
        return f!=null&&b!=null&&b.hasUUID(LEASE_TAG)&&a.getUUID().equals(b.getUUID(LEASE_TAG))
           &&a.getPersistentData().getString(LEASE_TAG).equals(f.id.toString());
    }
    private static boolean validLease(Mob a,SkillStorage book,ManasSkillInstance i){
        var lease=ACTIVE.get(a);var foe=lease==null?null:lease.foe.get();
        return i.isToggled()&&lease!=null&&lease.skill.get()==i&&a.level().getGameTime()<lease.until
            &&live(a,foe,book,i,lease.form)
            &&(!lease.form.drive()||lease.drivePaid&&lease.speed!=null&&modifier(a,lease.form)==lease.speed);
    }
    private static AttributeModifier modifier(Mob a,Form r){
        var speed=a.getAttribute(Attributes.MOVEMENT_SPEED);return speed==null?null:speed.getModifier(r.modifier);
    }
    private static void retire(Mob a,SkillStorage book,ManasSkillInstance i){
        boolean may=marked(a,i)&&book.getSkill(i.getSkillId()).orElse(null)==i;
        if(may&&!Profile.PROVIDER)return; // retain the mark for safe cleanup if the trusted provider returns
        var current=ACTIVE.get(a);
        var drive=i==null?null:form(i);
        if(drive!=null&&drive.drive()&&(may||current!=null&&current.skill.get()==i&&!i.isToggled()))
            EXIT.put(a,new DriveExit(drive,current==null?null:current.speed,a.level().getGameTime()+3));
        a.getPersistentData().remove(LEASE_TAG);ACTIVE.remove(a);
        if(!may)return; // no effect on a foreign instance/toggle
        i.getOrCreateTag().remove(LEASE_TAG);
        // Match the exact provider's own exhaustion/forget path. Cleanup only; no new toggle-on,
        // no payment and no application of effects. Silence or low resources cannot freeze a leased mode.
        if(i.isToggled()){i.setToggled(false);i.onToggleOff(a);}
        book.checkAndMarkDirty(i);
    }
    public static void setter(ManasSkillInstance i,boolean on){
        var tag=i.getTag();
        if(tag==null||!tag.hasUUID(LEASE_TAG))return;
        if(on&&STARTING.get()==i){STARTING.remove();return;}
        // A foreign setter or actual native exhaustion takes the lease away from ACI
        // immediately, including off+on in the same game tick.
        tag.remove(LEASE_TAG);
    }
    public static boolean beforeNative(LivingEntity e,ManasSkillInstance i,boolean fast){
        if(!(e instanceof Mob a)||!a.getPersistentData().contains(LEASE_TAG)||!marked(a,i)
           ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null)return true;
        if(!fast||!validLease(a,book,i)){retire(a,book,i);return true;}
        var lease=ACTIVE.get(a);long now=l.getGameTime();
        if(lease.lastNativeTick==now)return true;
        lease.lastNativeTick=now;return false;
    }
    static void upkeep(Mob a){
        var lease=ACTIVE.get(a);if(lease==null||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var i=lease.skill.get();var book=SkillAPI.getSkillsFrom(a);if(book==null)return;
        if(!marked(a,i)||!validLease(a,book,i)){retire(a,book,i);return;}
        if(lease.lastNativeTick==l.getGameTime())return;
        // Pinned provider dispatches EveryTickSkill only on ServerPlayers. These five ordinary
        // learned Mob abilities return false from canTick and get no native periodic dispatch.
        // Bridge this exact callback: its existing 10t/20t timings, native fatigue, costs and
        // failure/turn-off remain authoritative. No direct balance edits.
        ((EveryTickSkill)i.getSkill()).tickEveryTick(i,a);
        if(!marked(a,i)||!i.isToggled())retire(a,book,i);
    }
    static boolean carrying(Mob a){return a.getPersistentData().contains(LEASE_TAG);}
    private static boolean foreignDrive(Mob a,Form r){
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(r.id).orElse(null);
        return form(i)==r&&i.isToggled()&&!marked(a,i);
    }
    private static DriveExit exiting(Mob a,Form r){
        var e=EXIT.get(a);if(e==null)return null;
        if(a.level().getGameTime()>=e.until()||foreignDrive(a,e.form())){EXIT.remove(a);return null;}
        return e.form()==r?e:null;
    }
    public static void driveSpeed(LivingEntity holder,boolean on,boolean shadow,Runnable original){
        if(!(holder instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()){original.run();return;}
        var r=shadow?Form.SHADOW_DRIVE:Form.WHITE_DRIVE;
        var f=ACTIVE.get(a);
        if(f!=null&&f.form==r){
            var i=f.skill.get();var current=modifier(a,r);
            if(i!=null&&i.isToggled()&&!marked(a,i)){if(!f.booting)original.run();return;} // genuine external takeover only
            if(!on){if(current!=null&&current==f.speed)original.run();return;}
            if(i==null||!marked(a,i)||!i.isToggled()||!f.drivePaid||current!=null||f.speed!=null)return;
            var book=SkillAPI.getSkillsFrom(a);var t=f.foe.get();
            if(book==null||t==null||!live(a,t,book,i,r))return;
            original.run();
            var added=modifier(a,r);
            if(added!=null&&added.amount()==r.speed&&added.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)f.speed=added;
            return;
        }
        var exit=exiting(a,r);
        if(exit==null){original.run();return;}
        if(!on&&exit.owned()!=null&&modifier(a,r)==exit.owned())original.run();
    }
    public static boolean driveBill(LivingEntity holder,ManasSkillInstance request,double aura,double mp,boolean upkeep,BooleanSupplier original){
        if(!(holder instanceof Mob a))return original.getAsBoolean();
        var f=ACTIVE.get(a);if(f==null||!f.form.drive())return original.getAsBoolean();
        var i=f.skill.get();if(i==null||i!=request)return original.getAsBoolean();
        if(!marked(a,i))return f.booting||f.lastNativeTick==a.level().getGameTime()||original.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);long time=a.level().getGameTime();
        if(aura!=0||mp!=(upkeep?DRIVE_UPKEEP:DRIVE_START)||book==null||f.foe.get()==null
            ||!live(a,f.foe.get(),book,i,f.form)||!i.isToggled())return true;
        if(upkeep){
            if(!f.drivePaid||f.lastNativeTick!=time||f.lastDriveBill==time||a.tickCount%20!=0||!validLease(a,book,i))return true;
            f.lastDriveBill=time;
        }else{
            if(!f.booting||f.driveAttempted||f.drivePaid)return true;
            f.driveAttempted=true;
        }
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        if(ep==null||!Double.isFinite(max)||max<=0||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura())
            ||ep.getMagicule()<mp+Math.max(1,max*.1D))return true;
        double before=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        boolean paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-mp)<1e-6&&ep.getAura()==ap;
        if(!upkeep)f.drivePaid=paid;
        return !paid;
    }
    public static boolean driveDodge(LivingEntity holder,DamageSource source){
        if(!(holder instanceof Mob a))return true;
        var f=ACTIVE.get(a);
        if(f==null||f.form!=Form.SHADOW_DRIVE)return exiting(a,Form.SHADOW_DRIVE)==null;
        var i=f.skill.get();
        if(i!=null&&i.isToggled()&&!marked(a,i))return true;
        var b=SkillAPI.getSkillsFrom(a);var t=f.foe.get();
        return b!=null&&t!=null&&i!=null&&source!=null&&source.getEntity()==t&&source.getDirectEntity()==t
            &&source.is(DamageTypes.MOB_ATTACK)&&validLease(a,b,i);
    }
    private static void review(Mob a,boolean force){
        if(!carrying(a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var book=SkillAPI.getSkillsFrom(a);if(book==null)return;
        var id=ResourceLocation.tryParse(a.getPersistentData().getString(LEASE_TAG));
        var i=id==null?null:book.getSkill(id).orElse(null);
        if(!marked(a,i)||force||!validLease(a,book,i))retire(a,book,i);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a){
        var exit=EXIT.get(a);if(exit!=null)exiting(a,exit.form());
        review(a,false);
    }}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)review(a,true);}
    static void leave(EntityLeaveLevelEvent e){if(e.getEntity() instanceof Mob a)review(a,true);}
    static void targetChanged(LivingChangeTargetEvent e){
        if(!(e.getEntity() instanceof Mob a)||e.isCanceled())return;
        if(carrying(a)){var lease=ACTIVE.get(a);
            if(lease==null||lease.foe.get()!=e.getNewAboutToBeSetTarget())review(a,true);}
        // Drive leases expire even if the original foe changes away and back within one tick.
        var ours=new java.util.ArrayList<Mob>();
        for(var x:ACTIVE.entrySet())if(x.getValue().form.drive()&&x.getValue().foe.get()==a&&e.getNewAboutToBeSetTarget()!=x.getKey())ours.add(x.getKey());
        for(var owner:ours)review(owner,true);
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&marked(a,i))review(a,true);
            return EventResult.pass();
        });
    }
    private DragonForceModes(){}
}
