package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Only real mode-1 Salvation from the accepted original melee can cash out to native Retribution. */
public final class ScopedAzraelRetribution {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.ultimate.AzraelSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:azrael");
    private static final int MODE=1,DURATION=600;
    private static final float SPIRIT=250F;
    private static final double RADIUS=128D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final ThreadLocal<Battle> MELEE=new ThreadLocal<>(),CASHOUT=new ThreadLocal<>(),DEEP=new ThreadLocal<>(),LEVEL_READ=new ThreadLocal<>();
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Battle {
        final GoblinEntity a;final BladeTigerEntity t;final ManasSkillInstance i;final ServerLevel w;
        final DamageSource original;final float hpBefore;final NativeSlot slot;final long tick;
        AbilitySlot installed;MobEffectInstance e;Runnable earned;DamageSource rawSpirit;IExistence spirit;boolean
            produce,attempted,accepted,post,acceptedMelee,revoked,pressing,offered,entered,failed,written;
        Battle(GoblinEntity a,BladeTigerEntity t,ManasSkillInstance i,DamageSource original,NativeSlot slot){
            this.a=a;this.t=t;this.i=i;this.original=original;this.slot=slot;w=(ServerLevel)a.level();
            tick=w.getGameTime();hpBefore=t.getHealth();
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedAzraelRetribution&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(){
        var r=(NightmareUltSkillConfig)ConfigRegistry.getConfig(NightmareUltSkillConfig.class);
        var c=r==null||r.Azrael==null?new NightmareUltSkillConfig.Azrael():r.Azrael;
        return c.salvationDurationTicks==DURATION&&c.retributionRadius==RADIUS&&c.retributionDamagePerLevel==SPIRIT
            &&c.retributionChance==.3D&&c.retributionChanceMastered==.6D&&c.salvationCap==8&&c.salvationCapMastered==12;
    }
    private static boolean actorOwns(GoblinEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=4||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!sk.canLearnSkill(i,a)||sk.getMagiculeCost(a,i,MODE)!=0D||sk.getAuraCost(a,i,MODE)!=0D
            ||i.getTag()!=null&&i.getTag().getBoolean("AzraelPeaceful"))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean relationship(GoblinEntity a,BladeTigerEntity t,ManasSkillInstance i){
        return enabled()&&a.getClass()==GoblinEntity.class&&t.getClass()==BladeTigerEntity.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!t.isInvulnerable()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!t.isAlliedTo(a)&&!a.isAlliedTo(t)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=36D
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isSleeping()&&!a.isUsingItem()&&!t.isTame()&&!a.hasInfiniteMaterials()
            &&!Combat.operatorDisabled(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!AstralLightHelper.hasDirectiveImprint(a)&&!AstralLightHelper.hasDeepStorage(a)
            &&AstralLightHelper.getDirectiveSlot(a)==null&&actorOwns(a,i)&&config();
    }
    private static boolean noSecondary(BladeTigerEntity t){
        var effect=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        if(effect!=null&&effect.getAmplifier()>=1||!ScopedNuclearProtection.clear(t))return false;
        var b=SkillAPI.getSkillsFrom(t);
        if(b==null||b.getLearnedSkills().size()>256)return false;
        for(var i:b.getLearnedSkills())
            if(i.getMastery()<0D&&i.getSkill() instanceof ResistSkill r&&r.getResistType()==ResistSkill.ResistType.RESISTANCE)return false;
        return true;
    }
    private static boolean durable(BladeTigerEntity t){
        var v=TensuraStorages.getExistenceFrom(t);
        return v!=null&&Double.isFinite(v.getSpiritualHealth())&&v.getSpiritualHealth()>SPIRIT&&noSecondary(t);
    }
    private static boolean scene(Battle f){
        return !f.revoked&&f.a.level()==f.w&&relationship(f.a,f.t,f.i);
    }
    private static boolean currentSlot(Battle f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.slot.preset()||f.installed==null)return false;
        var p=s.getAbilitySlots(f.slot.preset());
        return f.slot.index()<p.size()&&p.get(f.slot.index())==f.installed
            &&s.isAbilityInActivePreset(f.slot.index(),f.i.getSkill(),MODE);
    }
    private static void placedSlot(Battle f){
        f.installed=TensuraStorages.getAbilityFrom(f.a).getAbilitySlots(f.slot.preset()).get(f.slot.index());
    }
    public static boolean actualMelee(Entity actor,Entity target,DamageSource d,float raw,BooleanSupplier nativeHit){
        if(MELEE.get()!=null||CASHOUT.get()!=null||!enabled()||!(actor instanceof GoblinEntity a)||!(target instanceof BladeTigerEntity t)
            ||d==null||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK)||!TensuraDamageHelper.isPhysicalAttack(d)
            ||!Float.isFinite(raw)||raw<=0F||t.getHealth()<=raw||t.hasEffect(NightmareMobEffects.SALVATION))return nativeHit.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!relationship(a,t,i)||!durable(t)||i.onCoolDown(MODE))return nativeHit.getAsBoolean();
        var s=TensuraStorages.getAbilityFrom(a);
        if(s==null||s.isAbilityInActivePreset(i.getSkill()))return nativeHit.getAsBoolean();
        var slot=NativeSlot.choose(a,i,MODE,true);
        if(slot==null||!slot.temporary())return nativeHit.getAsBoolean();
        var f=new Battle(a,t,i,d,slot);
        MELEE.set(f);
        try{
            boolean accepted=nativeHit.getAsBoolean();
            if(!accepted||!f.post||!privateEffect(f)||!scene(f)||!durable(t)||t.getHealth()>=f.hpBefore){
                f.revoked=true;return accepted;
            }
            f.acceptedMelee=true;
            var progress=f.earned;f.earned=null;
            if(progress!=null)progress.run();
            cashout(f);
            return accepted;
        }finally{
            MELEE.remove();
            if(!f.acceptedMelee||!f.written){f.revoked=true;ScopedNightmareHybridStatus.revoke(f);}
        }
    }
    static void damage(LivingDamageEvent.Post e){
        var f=MELEE.get();
        if(f!=null&&f.t==e.getEntity()&&f.original==e.getSource()&&f.tick==f.w.getGameTime()
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&f.t.getHealth()<f.hpBefore&&scene(f))f.post=true;
    }
    public static boolean nativePrehit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
            Changeable<Float> amount,BooleanSupplier nativeBody){
        var f=MELEE.get();
        if(f!=null&&f.a==a&&f.i==i&&(f.produce||CASHOUT.get()==f))return true;
        if(f==null||f.a!=a||f.i!=i||f.t!=t||f.original!=d)return nativeBody.getAsBoolean();
        if(f.attempted||!scene(f)||!durable(f.t)||f.t.hasEffect(NightmareMobEffects.SALVATION)
            ||amount==null||amount.get()==null||!Float.isFinite(amount.get())||amount.get()<=0F)return nativeBody.getAsBoolean();
        f.attempted=true;
        boolean[] answer={true},called={false};
        f.slot.perform(f.a,i,MODE,()->{
            placedSlot(f);
            if(!scene(f)||!durable(f.t)||!currentSlot(f))return false;
            f.produce=true;called[0]=true;
            try{answer[0]=nativeBody.getAsBoolean();return true;}finally{f.produce=false;f.installed=null;}
        });
        return called[0]?answer[0]:nativeBody.getAsBoolean();
    }
    public static boolean producer(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int mode,BooleanSupplier stock){
        var f=MELEE.get();
        if(f==null||!f.produce||source!=f.a||skill!=f.i.getSkill())return stock.getAsBoolean();
        if(t!=f.t||mode!=MODE||f.e!=null||!scene(f)||!durable(f.t)||!currentSlot(f)
            ||!e.is(NightmareMobEffects.SALVATION)||e.getDuration()!=DURATION||e.getAmplifier()!=0
            ||e.isAmbient()||e.isVisible()||!e.showIcon()||t.hasEffect(NightmareMobEffects.SALVATION))return false;
        f.e=e;
        f.accepted=ScopedNightmareHybridStatus.azraelSalvation(f,f.a,f.t,skill,e,
            ()->scene(f)&&(!f.produce||currentSlot(f)),stock);
        return f.accepted;
    }
    public static void producerMastery(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=MELEE.get();
        if(f==null||!f.produce||i!=f.i||a!=f.a){stock.run();return;}
        if(f.accepted&&f.earned==null&&scene(f))f.earned=stock;
    }
    static boolean salvationOwner(Object o){return o instanceof Battle;}
    private static boolean privateEffect(Battle f){
        return f.accepted&&f.e!=null&&f.t.getEffect(NightmareMobEffects.SALVATION)==f.e
            &&ScopedNightmareHybridStatus.azraelOwns(f,f.t,f.e);
    }
    public static boolean ownedSalvation(LivingEntity t,MobEffectInstance e){
        return ScopedNightmareHybridStatus.azraelMarked(t,e);
    }
    public static int readSalvation(LivingEntity t,IntSupplier stock){
        var e=t.getEffect(NightmareMobEffects.SALVATION);
        if(e==null||!ownedSalvation(t,e))return stock.getAsInt();
        var f=LEVEL_READ.get();
        return f!=null&&CASHOUT.get()==f&&f.t==t&&f.e==e&&casting(f)?stock.getAsInt():0;
    }
    public static int exactLevelRead(LivingEntity t,ManasSkillInstance i,LivingEntity a,IntSupplier stock){
        var f=CASHOUT.get();
        if(f==null||f.a!=a||f.i!=i)return stock.getAsInt();
        if(f.t!=t||!casting(f)||LEVEL_READ.get()!=null)return 0;
        LEVEL_READ.set(f);try{return stock.getAsInt();}finally{LEVEL_READ.remove();}
    }
    private static boolean casting(Battle f){
        return f.pressing&&f.acceptedMelee&&scene(f)&&currentSlot(f)&&privateEffect(f);
    }
    private static void cashout(Battle f){
        if(CASHOUT.get()!=null||!privateEffect(f)||!scene(f)||!durable(f.t)||f.i.onCoolDown(MODE))return;
        CASHOUT.set(f);
        try{
            f.slot.perform(f.a,f.i,MODE,()->{
                placedSlot(f);
                if(!scene(f)||!durable(f.t)||!privateEffect(f)||!currentSlot(f))return false;
                var request=Changeable.of(f.i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(request,f.a,f.slot.index(),MODE).isFalse()
                    ||request.get()!=f.i||!scene(f)||!currentSlot(f)||!privateEffect(f)||!durable(f.t)||f.i.onCoolDown(MODE))return false;
                f.pressing=true;try{f.i.onPressed(f.a,f.slot.index(),MODE);}finally{f.pressing=false;f.installed=null;}
                return f.written;
            });
        }finally{CASHOUT.remove();}
    }
    public static <E extends Entity> List<E> original(Level w,Class<E> cls,AABB area,Predicate<? super E> predicate,
            ManasSkillInstance i,LivingEntity a,Supplier<List<E>> stock){
        var f=CASHOUT.get();if(f==null||f.a!=a||f.i!=i)return stock.get();
        if(w!=f.w||!LivingEntity.class.equals(cls)||!casting(f)||!area.equals(f.a.getBoundingBox().inflate(RADIUS))
            ||!area.intersects(f.t.getBoundingBox())||!predicate.test(cls.cast(f.t)))return List.of();
        return List.of(cls.cast(f.t));
    }
    public static boolean spiritual(LivingEntity t,Entity a,float n,BooleanSupplier stock){
        var f=CASHOUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.offered||!casting(f)||f.t!=t||f.a!=a||n!=SPIRIT||!durable(f.t)||DEEP.get()!=null)return false;
        f.offered=true;f.spirit=TensuraStorages.getExistenceFrom(t);DEEP.set(f);
        try{return stock.getAsBoolean()&&f.written;}
        catch(Decline refused){return false;}finally{DEEP.remove();}
    }
    private static boolean raw(Battle f,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.SOUL_SCATTER)&&d.getEntity()==f.a&&d.getDirectEntity()==f.a;
    }
    public static boolean spiritBody(LivingEntity t,Entity a,DamageSource d,float n,float roll,BooleanSupplier stock){
        var f=DEEP.get();if(f==null)return stock.getAsBoolean();
        if(f.entered){
            if(t==f.t&&a==f.a&&(d==null||d==f.rawSpirit))return false;
            DEEP.remove();try{return stock.getAsBoolean();}finally{DEEP.set(f);}
        }
        // Azrael's genuine three-argument provider overload passes null. The pinned helper creates SOUL_SCATTER inside.
        if(t!=f.t||a!=f.a||d!=null||n!=SPIRIT||!Float.isFinite(roll)||roll<0F||roll>1F||!casting(f)||!durable(f.t))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static DamageSource captureSpiritSource(Level w,ResourceKey<DamageType> kind,Entity a,Supplier<DamageSource> stock){
        var f=DEEP.get();if(f==null)return stock.get();
        if(!f.entered||f.rawSpirit!=null||w!=f.w||a!=f.a||!TensuraDamageTypes.SOUL_SCATTER.equals(kind)
            ||!casting(f)||!durable(f.t))throw new Decline();
        var source=stock.get();if(!raw(f,source))throw new Decline();
        f.rawSpirit=source;return source;
    }
    public static void spiritWrite(IExistence e,double after,DamageSource d,Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var f=DEEP.get();if(f==null){stock.run();return;}
        if(!f.entered||f.failed||f.written||!casting(f)||!noSecondary(f.t)||e!=f.spirit||TensuraStorages.getExistenceFrom(f.t)!=e
            ||d!=f.rawSpirit||!raw(f,d)||finalSource==null||finalSource.get()!=d||finalAmount==null
            ||!(finalAmount.get() instanceof Float n)||!Float.isFinite(n)||n<=0F||n>SPIRIT
            ||!Double.isFinite(e.getSpiritualHealth())||!Double.isFinite(after)||after<=0D||after!=e.getSpiritualHealth()-n)
            throw new Decline();
        stock.run();f.written=true;
    }
    public static boolean protectedSpirit(LivingEntity t,Entity a){
        var f=DEEP.get();if(f==null||!f.entered||f.t!=t||f.a!=a)return false;
        f.failed=true;return true;
    }
    public static void noLearning(LivingEntity t,Entity a){if(protectedSpirit(t,a))throw new Decline();}
    public static void noLethal(){if(DEEP.get()!=null)throw new Decline();}
    public static boolean genuineCashout(LivingEntity a){
        var f=CASHOUT.get();return f==null||f.a!=a||f.written&&casting(f);
    }
    private ScopedAzraelRetribution(){}
}
