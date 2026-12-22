package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareIntrinsicSkillConfig;
import com.github.hvnbael.trnightmare.entity.lineage.LineageEntity;
import com.github.hvnbael.trnightmare.entity.lineage.LineageTier;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import com.github.hvnbael.trnightmare.registry.NeoNightmareRaces;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Stock Giant-lineage battle forms. Admission only; awarded statuses and their true consequences stay native. */
public final class ScopedHeavyMetal {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.intrinsic.HeavyMetalSkill";
    public static final String DANCE_IMPL="com.github.hvnbael.trnightmare.ability.skill.intrinsic.GiantDanceSkill";
    private enum Lane {
        METAL("heavy_metal",IMPL,"trnightmare.heavymetal.last_press_tick","trnightmare.heavy_metal_ep"),
        DANCE("giant_dance",DANCE_IMPL,"trnightmare.giantdance.last_press_tick","trnightmare.giant_dance_ep");
        final ResourceLocation id;final String impl,debounce,ep;
        Lane(String id,String impl,String debounce,String ep){
            this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);
            this.impl=impl;this.debounce=debounce;this.ep=ep;
        }
    }
    private static final ResourceLocation GIANT=ResourceLocation.parse("trnightmare:giant");
    private static final int MODE=0, NORMAL=3600, MASTERED=7200, NORMAL_CD=780, MASTERED_CD=960;
    private static final double COST=5000D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Refused extends RuntimeException{Refused(){super(null,null,false,false);}}
    private static final class Contact {
        final DwarfEntity foe;final LineageEntity giant;final ServerLevel w;final DamageSource original;final long when;final float hp;
        final ManasSkillInstance i;final ManasRaceInstance race;final Lane lane;
        boolean post;
        Contact(DwarfEntity foe,LineageEntity giant,DamageSource s,ManasSkillInstance i,ManasRaceInstance race,Lane lane){
            this.foe=foe;this.giant=giant;original=s;this.i=i;this.race=race;this.lane=lane;w=(ServerLevel)giant.level();
            when=w.getGameTime();hp=giant.getHealth();
        }
    }
    private static final class Cast {
        final Contact hit;final NativeSlot slot;final AbilitySlot placed;final IExistence energy;final double mp,aura;
        boolean accepted,entered,asked,paying,wroteAura,paid,masterRead,mastered,cooldown;
        boolean firstTried,secondTried,first,second;
        MobEffectInstance metal,resistance;
        Cast(Contact hit,NativeSlot slot,AbilitySlot placed,IExistence e){
            this.hit=hit;this.slot=slot;this.placed=placed;energy=e;mp=e.getMagicule();aura=e.getAura();
        }
    }
    private static final class Admission {
        final Cast cast; final MobEffectInstance exact;
        final int phase;
        boolean nativeEntered,active,put;
        Runnable sync;
        Admission(Cast c,MobEffectInstance e,int phase){cast=c;exact=e;this.phase=phase;}
    }
    private static final ThreadLocal<Contact> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Admission> ADD=new ThreadLocal<>();
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&(Settings.scopedHeavyMetal||Settings.scopedGiantDance)
            &&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(Lane lane){
        if(!(lane==Lane.METAL?Settings.scopedHeavyMetal:Settings.scopedGiantDance))return false;
        var r=(NightmareIntrinsicSkillConfig)ConfigRegistry.getConfig(NightmareIntrinsicSkillConfig.class);
        if(lane==Lane.DANCE){
            var d=r==null||r.GiantDance==null?new NightmareIntrinsicSkillConfig.GiantDance():r.GiantDance;
            return d.magiculeCost==COST&&d.effectDurationTicks==NORMAL&&d.effectDurationMasteredTicks==MASTERED
                &&d.removeEarlyCooldownTicks==600&&d.applyCooldownTicks==NORMAL_CD&&d.applyCooldownMasteredTicks==MASTERED_CD
                &&d.effectLevel==0;
        }
        var c=r==null||r.HeavyMetal==null?new NightmareIntrinsicSkillConfig.HeavyMetal():r.HeavyMetal;
        return c.magiculeCost==COST&&c.effectDurationTicks==NORMAL&&c.effectDurationMasteredTicks==MASTERED
            &&c.removeEarlyCooldownTicks==600&&c.applyCooldownTicks==NORMAL_CD&&c.applyCooldownMasteredTicks==MASTERED_CD
            &&c.effectLevel==0&&c.resistanceLevelNormal==0&&c.resistanceLevelMastered==2;
    }
    private static ManasRaceInstance race(LineageEntity a){
        var r=RaceAPI.getRaceFrom(a);return r==null?null:r.getRace().orElse(null);
    }
    private static boolean source(DwarfEntity a,DamageSource d){
        return d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.isDirect()&&d.getEntity()==a&&d.getDirectEntity()==a
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==null&&TensuraDamageHelper.isPhysicalAttack(d)
            &&!TensuraDamageHelper.isTensuraMagic(d);
    }
    private static boolean skill(LineageEntity a,ManasSkillInstance i,Lane lane){
        if(i==null||!lane.id.equals(i.getSkillId())||i.getModes()!=1||!lane.impl.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!sk.canLearnSkill(i,a)||sk.getMagiculeCost(a,i,MODE)!=COST||sk.getAuraCost(a,i,MODE)!=0D)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getOwner()==a&&b.getSkill(lane.id).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean scene(DwarfEntity t,LineageEntity a,ManasSkillInstance i,ManasRaceInstance r,ServerLevel w,Lane lane){
        return enabled()&&config(lane)&&a.getClass()==LineageEntity.class&&a.tier()==LineageTier.GIANT
            &&GIANT.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))&&t.getClass()==DwarfEntity.class
            &&r!=null&&race(a)==r&&r.getRace()==(lane==Lane.METAL?NeoNightmareRaces.LESSER_GIANT.get():NeoNightmareRaces.GIANT_DANCER.get())
            &&w.getServer().isSameThread()&&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isInvulnerable()&&!t.isInvulnerable()&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&a.distanceToSqr(t)<=36D&&t.hasLineOfSight(a)&&t.getMainHandItem().isEmpty()
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.isTame()&&!t.isTame()&&!a.hasInfiniteMaterials()
            &&!Combat.operatorDisabled(a)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!AstralLightHelper.hasDirectiveImprint(a)&&!AstralLightHelper.hasDeepStorage(a)&&AstralLightHelper.getDirectiveSlot(a)==null
            &&skill(a,i,lane);
    }
    private static boolean current(Contact f){
        return HIT.get()==f&&f.w.getGameTime()==f.when&&source(f.foe,f.original)&&scene(f.foe,f.giant,f.i,f.race,f.w,f.lane);
    }
    private static boolean freeModifier(LivingEntity a,Holder<Attribute> key,Lane lane){
        var field=a.getAttribute(key);return field!=null&&field.getModifier(lane.id)==null;
    }
    private static boolean attr(LivingEntity a,Holder<Attribute> key,double amount,Lane lane){
        var field=a.getAttribute(key);var m=field==null?null:field.getModifier(lane.id);
        return m!=null&&m.amount()==amount&&m.operation()==AttributeModifier.Operation.ADD_VALUE;
    }
    private static Holder<MobEffect> primary(Lane lane){
        return lane==Lane.METAL?NightmareMobEffects.HEAVYMETAL:NightmareMobEffects.GIANTDANCE;
    }
    private static boolean plated(LivingEntity a,Lane lane){
        return attr(a,Attributes.ATTACK_DAMAGE,10D,lane)&&attr(a,Attributes.KNOCKBACK_RESISTANCE,5000.1D,lane)
            &&(lane==Lane.METAL?attr(a,Attributes.ARMOR,(double)30.1F,lane):attr(a,Attributes.ATTACK_SPEED,12D,lane));
    }
    private static boolean vacant(LineageEntity a,Lane lane){
        if(a.hasEffect(primary(lane))||a.getPersistentData().contains(lane.ep)
            ||!freeModifier(a,Attributes.ATTACK_DAMAGE,lane)||!freeModifier(a,Attributes.KNOCKBACK_RESISTANCE,lane))return false;
        if(lane==Lane.DANCE)return a.getActiveEffects().isEmpty()&&freeModifier(a,Attributes.ATTACK_SPEED,lane);
        return !a.hasEffect(MobEffects.DAMAGE_RESISTANCE)&&freeModifier(a,Attributes.ARMOR,lane);
    }
    private static boolean fresh(Contact f){
        if(!vacant(f.giant,f.lane)||f.i.onCoolDown(MODE))return false;
        long last=f.giant.getPersistentData().getLong(f.lane.debounce);
        return last>=0L&&last<=f.when&&f.when-last>2L;
    }
    private static boolean slot(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.hit.giant);
        if(s==null||s.getActivePreset()!=f.slot.preset())return false;
        var p=s.getAbilitySlots(f.slot.preset());int k=f.slot.index();
        return k>=0&&k<p.size()&&p.get(k)==f.placed&&s.isAbilityInActivePreset(k,f.hit.i.getSkill(),MODE);
    }
    private static boolean ready(Cast f){
        return ACTIVE.get()==f&&current(f.hit)&&slot(f)&&TensuraStorages.getExistenceFrom(f.hit.giant)==f.energy;
    }
    private static boolean live(Cast f){return f.accepted&&f.entered&&ready(f);}
    public static boolean contact(Entity actor,Entity target,DamageSource d,float raw,BooleanSupplier stock){
        if(HIT.get()!=null||ACTIVE.get()!=null||!enabled()||!(actor instanceof DwarfEntity t)||!(target instanceof LineageEntity a)
            ||!(a.level() instanceof ServerLevel w)||!Float.isFinite(raw)||raw<=0F||!source(t,d))return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var r=race(a);
        if(b==null||r==null)return stock.getAsBoolean();
        var species=r.getRace();
        Lane lane=species==NeoNightmareRaces.LESSER_GIANT.get()?Lane.METAL:
            species==NeoNightmareRaces.GIANT_DANCER.get()?Lane.DANCE:null;
        if(lane==null)return stock.getAsBoolean();
        var i=b.getSkill(lane.id).orElse(null);
        if(!scene(t,a,i,r,w,lane))return stock.getAsBoolean();
        var f=new Contact(t,a,d,i,r,lane);
        if(!fresh(f))return stock.getAsBoolean();
        HIT.set(f);
        try{
            boolean ok=stock.getAsBoolean();
            if(ok&&f.post&&a.getHealth()<f.hp&&current(f)&&fresh(f))cast(f);
            return ok;
        }finally{HIT.remove();}
    }
    static void damage(LivingDamageEvent.Post e){
        var f=HIT.get();
        if(f!=null&&ACTIVE.get()==null&&f.giant==e.getEntity()&&f.original==e.getSource()
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&f.giant.getHealth()<f.hp&&current(f))f.post=true;
    }
    private static boolean cast(Contact f){
        var a=f.giant;var i=f.i;
        var ability=TensuraStorages.getAbilityFrom(a);
        if(ability==null||ability.isAbilityInActivePreset(i.getSkill()))return false;
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return false;
        return plan.perform(a,i,MODE,()->{
            var slots=TensuraStorages.getAbilityFrom(a);var e=TensuraStorages.getExistenceFrom(a);int k=plan.index();
            if(slots==null||slots.getActivePreset()!=plan.preset()||e==null||!Double.isFinite(e.getMagicule())||e.getMagicule()<COST
                ||!Double.isFinite(e.getAura())||e.getAura()<0D||!current(f)||!fresh(f))return false;
            var p=slots.getAbilitySlots(plan.preset());if(k<0||k>=p.size())return false;
            var x=new Cast(f,plan,p.get(k),e);ACTIVE.set(x);
            try{
                if(!ready(x))return false;
                var q=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(q,a,k,MODE).isFalse()||q.get()!=i||!ready(x)
                    ||!fresh(f)||e.getMagicule()!=x.mp||e.getAura()!=x.aura)return false;
                x.accepted=true;
                i.onPressed(a,k,MODE);
                // No rollback or suppression of an actually committed first stock status if the second is independently rejected.
                return x.paid&&x.cooldown&&x.first&&a.getEffect(primary(f.lane))==x.metal&&plated(a,f.lane)
                    &&(f.lane==Lane.DANCE||x.second&&a.getEffect(MobEffects.DAMAGE_RESISTANCE)==x.resistance);
            }finally{ACTIVE.remove();}
        });
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int k,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.hit.giant!=a||x.hit.i!=i){stock.run();return;}
        if(!x.accepted||x.entered||!ready(x)||k!=x.slot.index()||mode!=MODE||!fresh(x.hit))return;
        x.entered=true;stock.run();
    }
    public static boolean charge(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();
        if(x==null||x.hit.giant!=a||x.hit.i!=i)return stock.getAsBoolean();
        if(mode!=MODE||!live(x)||x.asked||!vacant(x.hit.giant,x.hit.lane)||x.hit.i.onCoolDown(MODE)
            ||a.getPersistentData().getLong(x.hit.lane.debounce)!=x.hit.when||x.energy.getMagicule()!=x.mp||x.energy.getAura()!=x.aura)return true;
        x.asked=true;x.paying=true;
        try{
            boolean refused=stock.getAsBoolean();
            return refused||!x.paid||x.energy.getMagicule()!=x.mp-COST||x.energy.getAura()!=x.aura;
        }catch(Refused denied){return true;}finally{x.paying=false;}
    }
    public static void debit(LivingEntity a,IExistence e,double next,boolean mp,double aura,double cost,Runnable stock){
        var x=ACTIVE.get();if(x==null||!x.paying||x.hit.giant!=a){stock.run();return;}
        if(!live(x)||!vacant(x.hit.giant,x.hit.lane)||e!=x.energy||e.getMagicule()!=x.mp||e.getAura()!=x.aura||aura!=0D||cost!=COST)
            throw new Refused();
        if(mp){
            if(x.paid||!x.wroteAura||next!=x.mp-COST)throw new Refused();
            stock.run();x.paid=e.getMagicule()==next;
        }else{
            if(x.wroteAura||next!=x.aura)throw new Refused();
            stock.run();x.wroteAura=e.getAura()==next;
        }
    }
    public static boolean masteryRead(ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        boolean answer=stock.getAsBoolean();
        var x=ACTIVE.get();
        if(x!=null&&x.hit.giant==a&&x.hit.i==i&&x.paid&&live(x)&&!x.masterRead){
            x.masterRead=true;x.mastered=answer;
        }
        return answer;
    }
    public static void cooldown(ManasSkillInstance i,int stockUnits,LivingEntity a,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.hit.giant!=a||x.hit.i!=i){stock.run();return;}
        if(!live(x)||!x.paid||!x.masterRead||x.cooldown||stockUnits!=(x.mastered?MASTERED_CD:NORMAL_CD)
            ||i.onCoolDown(MODE))return;
        stock.run();x.cooldown=i.onCoolDown(MODE);
    }
    private static boolean shape(Admission p){
        var x=p.cast;var a=x.hit.giant;var e=p.exact;
        if(!live(x)||!x.paid||!x.masterRead||!x.cooldown||e==null||e.isInfiniteDuration()
            ||e.getDuration()!=(x.mastered?MASTERED:NORMAL)||e.isAmbient()||e.isVisible())return false;
        if(p.phase==0)return e.is(primary(x.hit.lane))&&e.getAmplifier()==0&&!e.showIcon()&&vacant(a,x.hit.lane);
        return x.hit.lane==Lane.METAL&&e.is(MobEffects.DAMAGE_RESISTANCE)&&e.getAmplifier()==(x.mastered?2:0)&&e.showIcon()&&x.first
            &&a.getEffect(primary(x.hit.lane))==x.metal&&plated(a,x.hit.lane)&&!a.hasEffect(MobEffects.DAMAGE_RESISTANCE);
    }
    public static boolean carrier(int phase,LivingEntity a,MobEffectInstance e,ManasSkillInstance i,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.hit.giant!=a||x.hit.i!=i)return stock.getAsBoolean();
        if(ADD.get()!=null||phase==0&&x.firstTried||phase==1&&x.secondTried)return false;
        if(phase==0)x.firstTried=true;else x.secondTried=true;
        var p=new Admission(x,e,phase);
        if(!shape(p))return false;
        ADD.set(p);
        try{
            boolean accepted=stock.getAsBoolean()&&p.put&&a.getEffect(e.getEffect())==e;
            if(phase==0){
                x.metal=accepted?e:null;x.first=accepted&&plated(a,x.hit.lane);
                if(accepted&&p.sync!=null)p.sync.run();
                return x.first;
            }
            x.resistance=accepted?e:null;x.second=accepted;
            return accepted;
        }catch(Refused denied){return false;}finally{ADD.remove();}
    }
    public static boolean add(LivingEntity a,MobEffectInstance e,Entity src,BooleanSupplier stock){
        var p=ADD.get();if(p==null||p.exact!=e)return stock.getAsBoolean();
        if(p.cast.hit.giant!=a||src!=null||p.nativeEntered||!shape(p))return false;
        p.nativeEntered=true;p.active=true;
        try{return stock.getAsBoolean();}finally{p.active=false;}
    }
    public static Object put(LivingEntity a,Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var p=ADD.get();if(p==null||p.exact!=value)return stock.get();
        if(!p.active||p.put||p.cast.hit.giant!=a||!p.exact.getEffect().equals(key)||map.get(key)!=null||!shape(p))throw new Refused();
        Object before=stock.get();p.put=before==null&&map.get(key)==value;return before;
    }
    public static boolean update(MobEffectInstance incoming,BooleanSupplier stock){
        var p=ADD.get();
        // Old foreign effects are never updated by this provider even if added during the actual Added event.
        if(p!=null&&p.exact==incoming)throw new Refused();
        return stock.getAsBoolean();
    }
    public static void addedSync(MobEffectEvent.Added e,Runnable stock){
        var p=ADD.get();
        if(p==null||p.cast.hit.lane!=Lane.METAL||p.phase!=0||p.exact!=e.getEffectInstance()){stock.run();return;}
        if(p.active&&p.cast.hit.giant==e.getEntity()&&p.sync==null)p.sync=stock;
    }
    private ScopedHeavyMetal(){}
}
