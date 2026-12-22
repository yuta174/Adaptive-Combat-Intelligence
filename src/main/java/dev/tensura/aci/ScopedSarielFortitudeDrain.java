package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import io.github.hvnbael.legacytensura.capability.ep.TensuraEPCapability;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Real Fortitude mode 2, armed only by an accepted exact ordinary melee; neither a cast nor Fortitude Blessing. */
public final class ScopedSarielFortitudeDrain {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.ultimate.SarielSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:sariel");
    private static final int MODE=2, SECONDS=7;
    private static final float DRAIN=.99F;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final ThreadLocal<Hit> INPUT=new ThreadLocal<>(), DEEP=new ThreadLocal<>();
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Hit {
        final BladeTigerEntity a;final DwarfEntity t;final ManasSkillInstance i;final NativeSlot s;
        final DamageSource original;final ServerLevel w;final long tick;final float originalHp;
        BooleanSupplier callback;AbilitySlot placed;IExistence existence;DamageSource soul;
        float hp,asked;double shp;
        boolean pre,post,running,drain,health,offered,entered,protectedBranch,refused,spirit,cooldown;
        Hit(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i,NativeSlot s,DamageSource original){
            this.a=a;this.t=t;this.i=i;this.s=s;this.original=original;w=(ServerLevel)a.level();
            tick=w.getGameTime();originalHp=t.getHealth();
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSarielFortitudeDrain&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(){
        var r=(NightmareUltSkillConfig)ConfigRegistry.getConfig(NightmareUltSkillConfig.class);
        var c=r==null||r.Sariel==null?new NightmareUltSkillConfig.Sariel():r.Sariel;
        return c.enableUltimateEvolution&&c.fortitudeNoUltimateEpRatio==.5D&&c.fortitudeNoUltimateDrain==.99D
            &&c.fortitudeCooldownSeconds==SECONDS;
    }
    private static boolean owns(BladeTigerEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=4||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!sk.canLearnSkill(i,a))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean scene(BladeTigerEntity a,DwarfEntity t,ManasSkillInstance i){
        return enabled()&&a.getClass()==BladeTigerEntity.class&&t.getClass()==DwarfEntity.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!t.isInvulnerable()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!t.isAlliedTo(a)&&!a.isAlliedTo(t)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=36D&&a.getMainHandItem().isEmpty()
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isSleeping()&&!t.isSleeping()&&!a.isUsingItem()&&!a.isTame()&&!t.isTame()&&!a.hasInfiniteMaterials()
            &&!Combat.operatorDisabled(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!AstralLightHelper.hasDirectiveImprint(a)
            &&!AstralLightHelper.hasDeepStorage(a)&&AstralLightHelper.getDirectiveSlot(a)==null&&owns(a,i)&&config();
    }
    private static boolean current(Hit f){
        return f.a.level()==f.w&&f.tick==f.w.getGameTime()&&scene(f.a,f.t,f.i);
    }
    private static boolean installed(Hit f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.s.preset()||f.placed==null)return false;
        var p=s.getAbilitySlots(f.s.preset());
        return f.s.index()<p.size()&&p.get(f.s.index())==f.placed
            &&s.isAbilityInActivePreset(f.s.index(),f.i.getSkill(),MODE);
    }
    private static boolean running(Hit f){return f.running&&current(f)&&installed(f);}
    private static float ratio(BladeTigerEntity a,DwarfEntity t){
        double ca=TensuraEPCapability.getEP(a),ta=TensuraEPCapability.getEP(t);
        return Double.isFinite(ca)&&Double.isFinite(ta)&&ca>0D&&ta>0D?(float)(ta/ca):Float.NaN;
    }
    private static boolean eligible(BladeTigerEntity a,DwarfEntity t){
        float r=ratio(a,t);
        if(!Float.isFinite(r)||r<=0F||r>=.5F||t.getType().is(TensuraEntityTags.NO_SPIRITUAL_DAMAGE)
            ||!ScopedNuclearProtection.clear(t))return false;
        var o=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        if(o!=null&&o.getAmplifier()>=1)return false;
        if(SkillUtils.isSkillToggled(t,ResistanceSkills.SPIRITUAL_ATTACK_NULLIFICATION.get())
            ||SkillUtils.isSkillToggled(t,ResistanceSkills.SPIRITUAL_ATTACK_RESISTANCE.get()))return false;
        var b=SkillAPI.getSkillsFrom(t);
        if(b==null||b.getLearnedSkills().size()>256)return false;
        for(var i:b.getLearnedSkills()){
            if(i.getSkill() instanceof Skill sk&&sk.getType()==Skill.SkillType.ULTIMATE)return false;
            if(i.getMastery()<0D&&i.getSkill() instanceof ResistSkill rr&&rr.getResistType()==ResistSkill.ResistType.RESISTANCE)return false;
        }
        return true;
    }
    public static boolean actualMelee(Entity actor,Entity target,DamageSource d,float raw,BooleanSupplier stock){
        if(INPUT.get()!=null||!enabled()||!(actor instanceof BladeTigerEntity a)||!(target instanceof DwarfEntity t)
            ||d==null||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK)||!TensuraDamageHelper.isPhysicalAttack(d)
            ||!Float.isFinite(raw)||raw<=0F||t.getHealth()<=0F)return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!scene(a,t,i)||!eligible(a,t)||i.onCoolDown(MODE))return stock.getAsBoolean();
        var s=TensuraStorages.getAbilityFrom(a);
        if(s==null||s.isAbilityInActivePreset(i.getSkill()))return stock.getAsBoolean();
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary())return stock.getAsBoolean();
        var f=new Hit(a,t,i,plan,d);
        INPUT.set(f);
        try{
            boolean accepted=stock.getAsBoolean();
            if(!accepted||!f.post||f.callback==null||!current(f)||!eligible(a,t)||i.onCoolDown(MODE)
                ||t.getHealth()>=f.originalHp)return accepted;
            f.s.perform(a,i,MODE,()->{
                var store=TensuraStorages.getAbilityFrom(a);
                if(store==null||store.getActivePreset()!=f.s.preset()||!current(f)||!eligible(a,t)||i.onCoolDown(MODE))return false;
                var list=store.getAbilitySlots(f.s.preset());
                if(f.s.index()>=list.size())return false;
                f.placed=list.get(f.s.index());
                if(!installed(f))return false;
                f.existence=TensuraStorages.getExistenceFrom(t);
                if(f.existence==null)return false;
                f.hp=t.getHealth();f.shp=f.existence.getSpiritualHealth();
                if(!Float.isFinite(f.hp)||f.hp<=0F||!Double.isFinite(f.shp)||f.shp<=0D
                    ||(float)(f.shp*(double)DRAIN)<=0F||(float)(f.shp*(double)DRAIN)>=f.shp)return false;
                BooleanSupplier nativeProvider=f.callback;f.callback=null;f.running=true;
                try{nativeProvider.getAsBoolean();return f.health&&f.spirit&&f.cooldown;}
                catch(Decline ignored){return false;}
                finally{f.running=false;f.placed=null;}
            });
            return accepted;
        }finally{INPUT.remove();}
    }
    static void damage(LivingDamageEvent.Post e){
        var f=INPUT.get();
        if(f!=null&&!f.running&&f.t==e.getEntity()&&f.original==e.getSource()&&f.tick==f.w.getGameTime()
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&f.t.getHealth()<f.originalHp&&current(f))f.post=true;
    }
    public static boolean request(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
            Changeable<Float> amount,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        // This exact provider is only slotted inside our synchronous native callback continuation.
        if(f.running)return true;
        if(f.t!=t||f.original!=d)return stock.getAsBoolean();
        if(f.pre)return true;
        if(!current(f)||!eligible(f.a,f.t)||i.onCoolDown(MODE)||amount==null||amount.get()==null
            ||!Float.isFinite(amount.get())||amount.get()<=0F)return stock.getAsBoolean();
        f.pre=true;f.callback=stock;
        // Native unslotted mode 2 returns true without touching this physical event's Changeable.
        return true;
    }
    public static float nativeDrain(float r,LivingEntity t,ManasSkillInstance i,LivingEntity a,Supplier<Float> stock){
        var f=INPUT.get();
        if(f==null||!f.running||f.a!=a||f.i!=i)return stock.get();
        if(f.t!=t||f.drain||!running(f)||!eligible(f.a,f.t)||f.i.onCoolDown(MODE)||r!=ratio(f.a,f.t))throw new Decline();
        float drain=stock.get();
        if(drain!=DRAIN)throw new Decline();
        f.drain=true;return drain;
    }
    public static void physical(LivingEntity t,float after,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=INPUT.get();
        if(f==null||!f.running||f.a!=a||f.i!=i){stock.run();return;}
        if(!running(f)||f.t!=t||!f.drain||f.health||!eligible(f.a,f.t)||f.i.onCoolDown(MODE)
            ||f.existence!=TensuraStorages.getExistenceFrom(t)||f.t.getHealth()!=f.hp||f.existence.getSpiritualHealth()!=f.shp
            ||!Float.isFinite(after)||after<=0F||after!=f.hp-f.hp*DRAIN||after>=f.hp)throw new Decline();
        stock.run();
        if(t.getHealth()!=after)throw new Decline();
        f.health=true;
    }
    public static boolean spiritual(LivingEntity t,Entity a,float n,ManasSkillInstance i,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||!f.running||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(f.offered||!f.health||!running(f)||!eligible(f.a,f.t)||f.t!=t||f.i.onCoolDown(MODE)||DEEP.get()!=null
            ||f.existence!=TensuraStorages.getExistenceFrom(t)||f.existence.getSpiritualHealth()!=f.shp
            ||!Float.isFinite(n)||n!=(float)(f.shp*(double)DRAIN)||n<=0F||n>=f.shp)throw new Decline();
        f.asked=n;f.offered=true;DEEP.set(f);
        try{return stock.getAsBoolean()&&f.spirit;}
        catch(Decline d){f.refused=true;return false;}
        finally{DEEP.remove();}
    }
    public static boolean spiritBody(LivingEntity t,Entity a,DamageSource d,float n,float roll,BooleanSupplier stock){
        var f=DEEP.get();if(f==null)return stock.getAsBoolean();
        if(f.entered){
            if(t==f.t&&a==f.a&&(d==null||d==f.soul))return false;
            DEEP.remove();try{return stock.getAsBoolean();}finally{DEEP.set(f);}
        }
        if(t!=f.t||a!=f.a||d!=null||n!=f.asked||!Float.isFinite(roll)||roll<0F||roll>1F||!running(f))throw new Decline();
        f.entered=true;return stock.getAsBoolean();
    }
    private static boolean source(Hit f,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.SOUL_SCATTER)&&d.getEntity()==f.a&&d.getDirectEntity()==f.a;
    }
    public static DamageSource captureSpiritSource(Level w,ResourceKey<DamageType> kind,Entity a,Supplier<DamageSource> stock){
        var f=DEEP.get();if(f==null)return stock.get();
        if(!f.entered||f.soul!=null||w!=f.w||a!=f.a||!TensuraDamageTypes.SOUL_SCATTER.equals(kind)||!running(f))throw new Decline();
        var d=stock.get();if(!source(f,d))throw new Decline();
        f.soul=d;return d;
    }
    public static void spiritWrite(IExistence e,double after,DamageSource d,Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var f=DEEP.get();if(f==null){stock.run();return;}
        if(!f.entered||f.protectedBranch||f.spirit||!running(f)||!eligible(f.a,f.t)||f.i.onCoolDown(MODE)
            ||e!=f.existence||TensuraStorages.getExistenceFrom(f.t)!=e||d!=f.soul||!source(f,d)
            ||finalSource==null||finalSource.get()!=d||finalAmount==null||!(finalAmount.get() instanceof Float n)
            ||!Float.isFinite(n)||n<=0F||n>f.asked||!Double.isFinite(after)||after<=0D
            ||e.getSpiritualHealth()!=f.shp||after!=f.shp-n)throw new Decline();
        stock.run();f.spirit=true;
    }
    public static boolean protectedSpirit(LivingEntity t,Entity a){
        var f=DEEP.get();if(f==null||!f.entered||f.t!=t||f.a!=a)return false;
        f.protectedBranch=true;return true;
    }
    public static void noLearning(LivingEntity t,Entity a){if(protectedSpirit(t,a))throw new Decline();}
    public static void noLethal(){if(DEEP.get()!=null)throw new Decline();}
    public static void nativeSync(LivingEntity t,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=INPUT.get();if(f==null||!f.running||f.a!=a||f.i!=i){stock.run();return;}
        if(t!=f.t||!f.health||f.refused||!running(f)||!eligible(f.a,f.t))throw new Decline();
        stock.run();
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,LivingEntity a,Runnable stock){
        var f=INPUT.get();if(f==null||!f.running||f.a!=a||f.i!=i){stock.run();return;}
        if(!f.health||f.refused||f.cooldown||!running(f)||!eligible(f.a,f.t)||seconds!=SECONDS||mode!=MODE||i.onCoolDown(MODE))
            throw new Decline();
        // A legal native spiritual veto returns false; stock still consumes its one real cooldown for the HP drain.
        stock.run();f.cooldown=i.onCoolDown(MODE);
    }
    public static boolean mastery(ManasSkillInstance i,LivingEntity a){
        var f=INPUT.get();return f==null||!f.running||f.a!=a||f.i!=i||f.health&&f.cooldown&&!f.refused&&running(f);
    }
    private ScopedSarielFortitudeDrain(){}
}
