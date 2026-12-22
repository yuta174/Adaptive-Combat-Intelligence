package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** First native Phantasmal melee proc; never borrows or increments a foreign Drowsiness stack. */
public final class ScopedAstarothPhantasmal {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.ultimate.AstarothSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:astaroth");
    private static final int MODE=1, DURATION=200;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final ThreadLocal<Hit> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Spirit> DEEP=new ThreadLocal<>();
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Hit {
        final DwarfEntity a;final BladeTigerEntity t;final ManasSkillInstance i;final NativeSlot s;
        final DamageSource original;final ServerLevel w;final long tick;final float hp;
        BooleanSupplier callback;AbilitySlot placed;IExistence existence;DamageSource spiritSource;MobEffectInstance status;
        boolean post,pre,running,first,second,applied,retired;int writes;
        Hit(DwarfEntity a,BladeTigerEntity t,ManasSkillInstance i,NativeSlot s,DamageSource original){
            this.a=a;this.t=t;this.i=i;this.s=s;this.original=original;w=(ServerLevel)a.level();
            tick=w.getGameTime();hp=t.getHealth();
        }
    }
    private static final class Spirit {
        final Hit f;final DamageSource source;final double before;final float asked;final int phase;
        boolean entered,written,protectedBranch;
        Spirit(Hit f,DamageSource source,double before,float asked,int phase){
            this.f=f;this.source=source;this.before=before;this.asked=asked;this.phase=phase;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedAstarothPhantasmal&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(){
        var r=(NightmareUltSkillConfig)ConfigRegistry.getConfig(NightmareUltSkillConfig.class);
        var c=r==null||r.Astaroth==null?new NightmareUltSkillConfig.Astaroth():r.Astaroth;
        return c.phantasmalPercent==.025D&&c.phantasmalPercentMastered==.05D&&c.phantasmalDrowsinessChance==.15D
            &&c.phantasmalDrowsinessChanceMastered==.3D&&c.phantasmalDrowsinessDuration==DURATION;
    }
    private static boolean owns(DwarfEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=4||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!sk.canLearnSkill(i,a)||sk.getMagiculeCost(a,i,MODE)!=0D||sk.getAuraCost(a,i,MODE)!=0D
            ||i.getTag()!=null&&i.getTag().getInt("fallen_edge_sub")==1)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean scene(DwarfEntity a,BladeTigerEntity t,ManasSkillInstance i){
        return enabled()&&a.getClass()==DwarfEntity.class&&t.getClass()==BladeTigerEntity.class
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!t.isInvulnerable()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!t.isAlliedTo(a)&&!a.isAlliedTo(t)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=36D&&a.getMainHandItem().isEmpty()
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.isTame()&&!t.isTame()&&!a.hasInfiniteMaterials()
            &&!Combat.operatorDisabled(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!AstralLightHelper.hasDirectiveImprint(a)
            &&!AstralLightHelper.hasDeepStorage(a)&&AstralLightHelper.getDirectiveSlot(a)==null&&owns(a,i)&&config();
    }
    private static boolean custody(Hit f){return !f.retired&&f.a.level()==f.w&&scene(f.a,f.t,f.i);}
    private static boolean current(Hit f){return f.tick==f.w.getGameTime()&&custody(f);}
    private static boolean installed(Hit f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.s.preset()||f.placed==null)return false;
        var p=s.getAbilitySlots(f.s.preset());
        return f.s.index()<p.size()&&p.get(f.s.index())==f.placed&&s.isAbilityInActivePreset(f.s.index(),f.i.getSkill(),MODE);
    }
    private static boolean running(Hit f){return f.running&&current(f)&&installed(f);}
    private static boolean eligible(BladeTigerEntity t){
        if(t.getType().is(TensuraEntityTags.NO_SPIRITUAL_DAMAGE)||!ScopedNuclearProtection.clear(t))return false;
        var o=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.OGRE_BERSERKER));
        if(o!=null&&o.getAmplifier()>=1)return false;
        if(SkillUtils.isSkillToggled(t,ResistanceSkills.SPIRITUAL_ATTACK_NULLIFICATION.get())
            ||SkillUtils.isSkillToggled(t,ResistanceSkills.SPIRITUAL_ATTACK_RESISTANCE.get()))return false;
        var b=SkillAPI.getSkillsFrom(t);
        if(b==null||b.getLearnedSkills().size()>256)return false;
        for(var i:b.getLearnedSkills())
            if(i.getMastery()<0D&&i.getSkill() instanceof ResistSkill r&&r.getResistType()==ResistSkill.ResistType.RESISTANCE)return false;
        return true;
    }
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> drowsiness(){
        return TensuraMobEffects.getReference(TensuraMobEffects.DROWSINESS);
    }
    private static boolean durable(BladeTigerEntity t){
        var e=TensuraStorages.getExistenceFrom(t);double n=e==null?0D:e.getSpiritualHealth();
        return Double.isFinite(n)&&n>=100D&&eligible(t);
    }
    public static boolean actualMelee(Entity actor,Entity target,DamageSource d,float raw,BooleanSupplier stock){
        if(INPUT.get()!=null||!enabled()||!(actor instanceof DwarfEntity a)||!(target instanceof BladeTigerEntity t)
            ||d==null||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK)||!TensuraDamageHelper.isPhysicalAttack(d)
            ||!Float.isFinite(raw)||raw<=0F||t.getHealth()<=0F||t.hasEffect(drowsiness()))return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!scene(a,t,i)||!durable(t))return stock.getAsBoolean();
        var s=TensuraStorages.getAbilityFrom(a);
        if(s==null||s.isAbilityInActivePreset(i.getSkill()))return stock.getAsBoolean();
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary())return stock.getAsBoolean();
        var f=new Hit(a,t,i,plan,d);
        INPUT.set(f);
        try{
            boolean accepted=stock.getAsBoolean();
            if(!accepted||!f.post||f.callback==null||!current(f)||!durable(t)||t.getHealth()>=f.hp
                ||t.hasEffect(drowsiness()))return accepted;
            f.s.perform(a,i,MODE,()->{
                var store=TensuraStorages.getAbilityFrom(a);
                if(store==null||store.getActivePreset()!=f.s.preset()||!current(f)||!durable(t)||t.hasEffect(drowsiness()))return false;
                var list=store.getAbilitySlots(f.s.preset());
                if(f.s.index()>=list.size())return false;
                f.placed=list.get(f.s.index());
                if(!installed(f))return false;
                f.existence=TensuraStorages.getExistenceFrom(t);
                if(f.existence==null)return false;
                var nativeProvider=f.callback;f.callback=null;f.running=true;
                try{nativeProvider.getAsBoolean();return f.writes>0||f.applied;}
                catch(Decline ignored){return false;}
                finally{f.running=false;f.placed=null;}
            });
            return accepted;
        }finally{INPUT.remove();if(f.status!=null&&!f.applied){f.retired=true;ScopedNightmareHybridStatus.revoke(f);}}
    }
    static void damage(LivingDamageEvent.Post e){
        var f=INPUT.get();
        if(f!=null&&!f.running&&f.t==e.getEntity()&&f.original==e.getSource()&&f.tick==f.w.getGameTime()
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&f.t.getHealth()<f.hp&&current(f))f.post=true;
    }
    public static boolean request(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
            Changeable<Float> amount,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(f.running)return true;
        if(f.t!=t||f.original!=d)return stock.getAsBoolean();
        if(f.pre)return true;
        if(!current(f)||!durable(f.t)||t.hasEffect(drowsiness())||amount==null||amount.get()==null
            ||!Float.isFinite(amount.get())||amount.get()<=0F)return stock.getAsBoolean();
        f.pre=true;f.callback=stock;return true;
    }
    static boolean drowsinessOwner(Object o){return o instanceof Hit;}
    private static boolean ownEffect(Hit f){
        return f.applied&&f.status!=null&&ScopedNightmareHybridStatus.astarothDrowsinessOwns(f,f.t,f.status);
    }
    public static MobEffectInstance readDrowsiness(LivingEntity t,MobEffectInstance e){
        if(e==null||!ScopedNightmareHybridStatus.astarothDrowsinessMarked(t,e))return e;
        var f=INPUT.get();
        // Other native Astaroth callbacks may still apply their own fresh status, never mine its stacked bonus.
        return f!=null&&f.t==t&&e==f.status&&running(f)&&ownEffect(f)?e:null;
    }
    public static boolean producer(LivingEntity t,MobEffectInstance effect,Entity a,ManasSkill skill,int mode,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||!f.running||f.a!=a||skill!=f.i.getSkill())return stock.getAsBoolean();
        if(f.t!=t||mode!=MODE||!running(f)||!eligible(f.t)||!f.first||f.second||f.status!=null||t.hasEffect(drowsiness())
            ||!effect.is(drowsiness())||effect.getDuration()!=DURATION||effect.getAmplifier()!=0
            ||effect.isAmbient()||effect.isVisible()||!effect.showIcon())return false;
        f.status=effect;
        f.applied=ScopedNightmareHybridStatus.astarothDrowsiness(f,f.a,f.t,skill,effect,
            ()->custody(f)&&(!f.running||installed(f)),stock);
        return f.applied;
    }
    public static boolean drowsyReader(LivingEntity t){
        var e=t.getEffect(drowsiness());
        return e==null||!ScopedNightmareHybridStatus.astarothDrowsinessMarked(t,e)
            ||ScopedNightmareHybridStatus.astarothDrowsinessLive(t,e);
    }
    private static boolean source(Hit f,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.DROWSY_DEATH)&&d.getEntity()==f.a&&d.getDirectEntity()==f.a
            &&d instanceof TensuraDamageSource td&&td.tensura$getAbilityInstance()==f.i&&td.tensura$getAbilityMode()==MODE;
    }
    public static boolean spiritual(int phase,LivingEntity t,Entity actor,DamageSource d,float n,ManasSkillInstance i,BooleanSupplier stock){
        var f=INPUT.get();
        if(f==null||!f.running||f.a!=actor||f.i!=i)return stock.getAsBoolean();
        if(f.t!=t||!running(f)||!eligible(f.t)||!source(f,d)||f.existence!=TensuraStorages.getExistenceFrom(t)
            ||!Float.isFinite(n)||n<=0F||DEEP.get()!=null)throw new Decline();
        double before=f.existence.getSpiritualHealth();
        if(!Double.isFinite(before)||before<=n)throw new Decline();
        if(phase==0){
            if(f.first||f.second||f.spiritSource!=null||t.hasEffect(drowsiness())
                ||n!=(float)(before*(f.i.isMastered(f.a)?.05D:.025D)))throw new Decline();
            f.first=true;f.spiritSource=d;
        }else{
            if(!f.first||f.second||d!=f.spiritSource||!ownEffect(f)||n!=50F)return false;
            f.second=true;
        }
        var s=new Spirit(f,d,before,n,phase);
        DEEP.set(s);
        try{return stock.getAsBoolean()&&s.written;}
        catch(Decline ignored){return false;}
        finally{DEEP.remove();}
    }
    public static boolean spiritBody(LivingEntity t,Entity a,DamageSource d,float n,float roll,BooleanSupplier stock){
        var s=DEEP.get();if(s==null)return stock.getAsBoolean();var f=s.f;
        if(s.entered){
            if(t==f.t&&a==f.a&&(d==null||d==s.source))return false;
            DEEP.remove();try{return stock.getAsBoolean();}finally{DEEP.set(s);}
        }
        if(t!=f.t||a!=f.a||d!=s.source||!source(f,d)||n!=s.asked
            ||!Float.isFinite(roll)||roll<0F||roll>1F||!running(f))throw new Decline();
        s.entered=true;return stock.getAsBoolean();
    }
    public static void spiritWrite(IExistence e,double after,DamageSource d,Changeable<?> finalSource,Changeable<?> finalAmount,Runnable stock){
        var s=DEEP.get();if(s==null){stock.run();return;}var f=s.f;
        if(!s.entered||s.protectedBranch||s.written||!running(f)||!eligible(f.t)||e!=f.existence
            ||TensuraStorages.getExistenceFrom(f.t)!=e||d!=s.source||!source(f,d)
            ||s.phase==1&&!ownEffect(f)||s.phase==0&&f.t.hasEffect(drowsiness())
            ||finalSource==null||finalSource.get()!=d||finalAmount==null||!(finalAmount.get() instanceof Float n)
            ||!Float.isFinite(n)||n<=0F||n>s.asked||!Double.isFinite(after)||after<=0D
            ||e.getSpiritualHealth()!=s.before||after!=s.before-n)throw new Decline();
        stock.run();s.written=true;f.writes++;
    }
    public static boolean protectedSpirit(LivingEntity t,Entity a){
        var s=DEEP.get();if(s==null||!s.entered||s.f.t!=t||s.f.a!=a)return false;
        s.protectedBranch=true;return true;
    }
    public static void noLearning(LivingEntity t,Entity a){if(protectedSpirit(t,a))throw new Decline();}
    public static void noLethal(){if(DEEP.get()!=null)throw new Decline();}
    private ScopedAstarothPhantasmal(){}
}
