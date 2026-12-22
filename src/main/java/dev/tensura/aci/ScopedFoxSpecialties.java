package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.TensuraSkillInstance;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.UniqueSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zombie;

/** Exact Fox delegates, not substitute effects: paid self Isolation or analysis of already-spent native melee poison. */
public enum ScopedFoxSpecialties implements AciApi.Adapter {
    ISOLATION("foxablazeultimate:beelzebuth","com.foxablazeultimate.ability.skill.beelzebub.BeelzebubSkill",2,7),
    ANALYSIS("foxablazeultimate:samael","com.foxablazeultimate.ability.skill.samael.SamaelSkill",0,2);
    public static final String BEEL="com.foxablazeultimate.ability.skill.beelzebub.BeelzebubSkill";
    public static final String DELEGATE="com.foxablazeultimate.ability.skill.beelzebub.BeelzebubDelegateHelper";
    public static final String CHILD="io.github.manasmods.tensura.ability.skill.unique.GluttonySkill";
    public static final String SAMAEL="com.foxablazeultimate.ability.skill.samael.SamaelSkill";
    public static final String POISON="com.foxablazeultimate.effect.SamaelPoisonEffect";
    private static final ResourceLocation POISON_ID=ResourceLocation.parse("foxablazeultimate:samael_poison");
    private static final String CHILD_KEY="beelzebub_gluttony", RECORDS="FoxSamaelAnalysis", SEAL="aci_samael_analysis_v1";
    private static final int CHILD_MODE=3, CHILD_CD=5, PARENT_CD=4, HOLD=60, DURATION=600;
    private static final double ISOLATION_BASE=200D, ANALYSIS_COST=2000D;
    public interface IsolationWoven {}
    public interface AnalysisWoven {}
    public interface ChildWoven {}
    public interface PoisonWoven {}
    private static final class Pin {
        static final boolean MATCH=match();
        private static boolean match(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
              &&NightmareDiscovery.hasDigest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private final ResourceLocation id;
    private final String impl;
    private final int mode,modes;
    ScopedFoxSpecialties(String id,String impl,int mode,int modes){this.id=ResourceLocation.parse(id);this.impl=impl;this.mode=mode;this.modes=modes;}
    static ScopedFoxSpecialties adapter(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedFoxSpecialties)return null;
        for(var a:values())if(a.id.equals(i.getSkillId())&&a.impl.equals(i.getSkill().getClass().getName())
            &&i.getModes()==a.modes&&(a==ISOLATION?i.getSkill() instanceof IsolationWoven:i.getSkill() instanceof AnalysisWoven)&&Pin.MATCH)return a;
        return null;
    }
    private static boolean legal(ScopedFoxSpecialties r,Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=r||t==null
            ||(a.getClass()!=GoblinEntity.class&&(r!=ISOLATION||!VerifiedLanes.fieldAddonInput(a,t,i)))
            ||!(t.getClass()==Zombie.class||r==ANALYSIS&&(t.getClass()==Ravager.class||t.getClass()==IronGolem.class))
            ||t instanceof IronGolem g&&g.isPlayerCreated()
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.hasInfiniteMaterials()||t.hasInfiniteMaterials()||t.isInvulnerable()||!t.isPickable()
            ||a.distanceToSqr(t)>(r==ISOLATION?100:144)||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var bag=SkillAPI.getSkillsFrom(a);
        return bag!=null&&bag.getSkill(r.id).orElse(null)==i;
    }
    private static boolean slot(Mob a,ManasSkillInstance i,int mode,int key){
        var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),mode);
    }
    private static boolean budget(Mob a,double cost){
        var ep=TensuraStorages.getExistenceFrom(a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&ep.getMagicule()>=cost&&ep.getAura()>=0D;
    }
    private static boolean loaded(Mob a,double range){
        var p=a.getEyePosition();return a.level().hasChunksAt(BlockPos.containing(p.subtract(range,1,range)),BlockPos.containing(p.add(range,1,range)));
    }
    @Override public AciApi.Role role(){return this==ISOLATION?AciApi.Role.BUFF:AciApi.Role.CONTROL;}
    @Override public int mode(){return mode;}
    @Override public boolean pressed(){return this==ISOLATION;}
    @Override public boolean selfOnly(){return this==ISOLATION;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return this==ISOLATION?0:HOLD;}
    @Override public double range(Mob a,ManasSkillInstance i){return this==ISOLATION?1D:12D;}
    @Override public double priority(){return this==ISOLATION?96D:91D;}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeQuote){
        return this==ISOLATION?isolationFee(a,i):nativeQuote;
    }
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return this==ISOLATION?a:a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return this==ISOLATION?t==a&&isolation(a,i)!=null:canAnalyze(a,t,i);}
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    static boolean candidate(ScopedFoxSpecialties r,Mob a,ManasSkillInstance i){
        return r==ISOLATION?isolation(a,i)!=null:canAnalyze(a,a.getTarget(),i);
    }
    static double isolationFee(Mob a,ManasSkillInstance i){
        var f=isolation(a,i);return f==null?Double.POSITIVE_INFINITY:f.cost;
    }

    private record Ailment(Holder<MobEffect> kind,MobEffectInstance effect) {}
    private static boolean ownAilment(Mob a,Mob t,MobEffectInstance e){
        if(!(e instanceof TensuraMobEffectInstance data)||data.tensura$getSourceAbility()==null)return false;
        UUID source=data.tensura$getSource();
        return a.getUUID().equals(source)||t.getUUID().equals(source);
    }
    private static Ailment ailment(Mob a,Mob t){
        for(var h:List.of(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE),
            TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON),MobEffects.POISON,MobEffects.WEAKNESS)){
            var e=a.getEffect(h);
            if(e!=null&&e.getDuration()>=20&&!e.isInfiniteDuration()&&e.getAmplifier()>=0&&e.getAmplifier()<=4
                &&h.value().getCategory()==MobEffectCategory.HARMFUL&&ownAilment(a,t,e))return new Ailment(h,e);
        }
        return null;
    }
    private static boolean childClean(ManasSkillInstance i){
        var root=i.getTag();
        if(root==null||!root.contains(CHILD_KEY))return true;
        if(!root.contains(CHILD_KEY,Tag.TAG_COMPOUND))return false;
        var d=root.getCompound(CHILD_KEY);
        return d.isEmpty()||("tensura:gluttony".equals(d.getString("skill"))&&d.getInt("RemoveTime")==-1
            &&!d.getBoolean("Toggled")&&!d.contains("parentSkill")&&!d.contains("subInstances")
            &&d.getCompound("tag").getInt("Mist")==0);
    }
    private static boolean isolationConfig(ManasSkillInstance i){
        try{
            var method=i.getSkill().getClass().getDeclaredMethod("cfg");
            if(!method.trySetAccessible())return false;
            var c=method.invoke(null);
            var g=ConfigRegistry.getConfig(UniqueSkillConfig.class).Gluttony;
            return c!=null&&c.getClass().getField("cooldownMultiplier").getDouble(c)==.7D
              &&g!=null&&g.magiculeCostIsolation==ISOLATION_BASE&&g.isolationCooldown==CHILD_CD;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static final class Isolation {
        final Mob actor,foe;final ManasSkillInstance parent;final Ailment ailment;final double cost;
        int key=-1;
        ManasSkillInstance child;
        boolean entered,bound,picked,attempted,cleaned,setChild;
        Isolation(Mob a,Mob t,ManasSkillInstance i,Ailment al){actor=a;foe=t;parent=i;ailment=al;cost=ISOLATION_BASE*(al.effect.getAmplifier()+1);}
    }
    private static final ThreadLocal<Isolation> ISOLATION_SCOPE=new ThreadLocal<>();
    private static Isolation isolation(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!legal(ISOLATION,a,t,i)||!a.getMainHandItem().isEmpty()||i.isMastered(a)
            ||i.onCoolDown(2)||!i.canActivateSkill(a,2)||!childClean(i)||!(UniqueSkills.GLUTTONY.get() instanceof ChildWoven)
            ||!isolationConfig(i)||!loaded(a,6)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return null;
        var fx=TensuraStorages.getEffectFrom(a);
        var al=ailment(a,t);if(fx==null||fx.getSeveranceAmount()!=0F||al==null)return null;
        var f=new Isolation(a,t,i,al);return budget(a,f.cost)?f:null;
    }
    private static boolean isolationCurrent(Isolation f){
        var fx=TensuraStorages.getEffectFrom(f.actor);
        return legal(ISOLATION,f.actor,f.foe,f.parent)&&slot(f.actor,f.parent,2,f.key)&&f.actor.getMainHandItem().isEmpty()
            &&!f.parent.isMastered(f.actor)&&fx!=null&&fx.getSeveranceAmount()==0F&&f.actor.getEffect(f.ailment.kind)==f.ailment.effect&&ownAilment(f.actor,f.foe,f.ailment.effect);
    }
    private static Isolation isolationScope(LivingEntity a){var f=ISOLATION_SCOPE.get();return f!=null&&f.actor==a?f:null;}
    static boolean isolate(Mob a,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ISOLATION_SCOPE.get()!=null||ANALYSIS_SCOPE.get()!=null)return false;
        var f=isolation(a,i);if(f==null)return false;f.key=key;
        if(!isolationCurrent(f)||ObjectSelectionHelper.getTargetingEntity(a,5D,false)!=null)return false;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        NEXT.put(a,a.level().getGameTime()+40);ISOLATION_SCOPE.set(f);
        try{
            boolean started=stock.getAsBoolean();
            var root=i.getTag();
            return started&&f.cleaned&&f.setChild&&f.child!=null&&f.child.getCoolDown(CHILD_MODE)==CHILD_CD
                &&i.getCoolDown(2)==PARENT_CD&&root!=null&&root.getCompound(CHILD_KEY).equals(f.child.toNBT())
                &&paid(a,ep,mp,ap,f.cost);
        }finally{ISOLATION_SCOPE.remove();}
    }
    public static boolean enterIsolation(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=isolationScope(a);if(f==null)return true;
        if(f.entered||f.parent!=i||key!=f.key||mode!=2||!isolationCurrent(f)||!childClean(i))return false;
        f.entered=true;return true;
    }
    public static void delegateChild(ManasSkillInstance parent,String tag,ManasSkill skill,ManasSkillInstance child,
                                     LivingEntity actor,int key,int mode,Runnable stock){
        var f=isolationScope(actor);if(f==null){stock.run();return;}
        if(!f.entered||f.bound||!isolationCurrent(f)||f.parent!=parent||!CHILD_KEY.equals(tag)||key!=f.key||mode!=CHILD_MODE
            ||skill!=UniqueSkills.GLUTTONY.get()||child.getSkill()!=skill||!(skill instanceof ChildWoven)||!(child instanceof TensuraSkillInstance)
            ||child.isTemporarySkill()||child.isToggled()||child.isSubInstance()||child.isMastered(actor)||child.getParentSkill()!=null
            ||(child.getTag()!=null&&child.getTag().getInt("Mist")!=0))return;
        f.bound=true;f.child=child;stock.run();
    }
    public static boolean enterChild(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=isolationScope(a);
        return f==null||f.bound&&f.child==i&&key==f.key&&mode==CHILD_MODE&&!f.picked&&!f.attempted&&isolationCurrent(f);
    }
    public static boolean capturePick(ManasSkillInstance i,LivingEntity a,LivingEntity result){
        var f=isolationScope(a);if(f==null)return true;
        if(f.child!=i||!f.bound||f.picked||!isolationCurrent(f)||result!=null)return false;
        f.picked=true;return true;
    }
    public static boolean cleanse(ManasSkillInstance i,LivingEntity a,LivingEntity recipient,Predicate<Holder<MobEffect>> p,double cost,
                                    Function<Predicate<Holder<MobEffect>>,Boolean> stock){
        var f=isolationScope(a);if(f==null)return stock.apply(p);
        if(f.child!=i||!f.picked||f.attempted||recipient!=a||cost!=ISOLATION_BASE||!isolationCurrent(f)||!budget(f.actor,f.cost))return false;
        f.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        boolean removed=stock.apply(h->h.equals(f.ailment.kind)&&isolationCurrent(f)&&p.test(h));
        f.cleaned=removed&&f.actor.getEffect(f.ailment.kind)==null&&paid(a,ep,mp,ap,f.cost);
        return f.cleaned;
    }
    public static boolean childCooldown(ManasSkillInstance i,LivingEntity a,int value,int mode){
        var f=isolationScope(a);if(f==null)return true;
        if(f.child!=i||!f.cleaned||f.setChild||mode!=CHILD_MODE||value!=CHILD_CD)return false;
        f.setChild=true;return true;
    }
    public static boolean parentCooldown(ManasSkillInstance i,LivingEntity a,int mode,int childValue){
        var f=isolationScope(a);
        return f==null||f.parent==i&&mode==2&&f.cleaned&&f.setChild&&childValue==CHILD_CD;
    }
    private static boolean paid(LivingEntity a,io.github.manasmods.tensura.storage.ep.IExistence ep,double mp,double ap,double fee){
        return TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-fee)<1e-6&&ap==ep.getAura();
    }

    private static MobEffectInstance nativePoison(Mob a,Mob t,ManasSkillInstance i,int duration){
        for(var e:t.getActiveEffects()){
            var h=e.getEffect();
            if(e.getDuration()<duration||e.isInfiniteDuration()||!h.unwrapKey().map(k->POISON_ID.equals(k.location())).orElse(false)
                ||!(h.value() instanceof PoisonWoven)||!h.value().getClass().getName().equals(POISON)
                ||!(e instanceof TensuraMobEffectInstance data)||!a.getUUID().equals(data.tensura$getSource()))continue;
            var ability=data.tensura$getSourceAbility();
            if(ability!=null&&ability.getSkill()==i.getSkill()&&ability.getMode()==0)return e;
        }
        return null;
    }
    private static Map<?,?> holds(){
        try{
            var k=Class.forName(SAMAEL,false,ScopedFoxSpecialties.class.getClassLoader());
            var f=k.getDeclaredField("HOLDS");if(!f.trySetAccessible())return null;
            return f.get(null) instanceof Map<?,?> m?m:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    private static final class SamaelConfigFields {
        static final java.lang.reflect.Field[] F=fields();
        private static java.lang.reflect.Field[] fields(){
            try{
                var c=Class.forName("com.foxablazeultimate.config.SamaelConfig",false,ScopedFoxSpecialties.class.getClassLoader());
                return new java.lang.reflect.Field[]{c.getField("analysisHoldTicks"),c.getField("analysisDurationTicks"),c.getField("analyzedPoisonMultiplier"),c.getField("analysisRange")};
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
    }
    private static boolean analysisConfig(){
        try{
            var f=SamaelConfigFields.F;
            return f!=null&&get(f[0]).intValue()==HOLD&&get(f[1]).intValue()==DURATION&&get(f[2]).doubleValue()==2D&&get(f[3]).doubleValue()==32D;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static Number get(java.lang.reflect.Field f)throws ReflectiveOperationException{
        var v=f.get(null);return (Number)v.getClass().getMethod("get").invoke(v);
    }
    private static boolean recordVacant(Mob a,Mob t){
        var pd=t.getPersistentData();if(pd.contains(RECORDS)&&!pd.contains(RECORDS,Tag.TAG_COMPOUND))return false;
        var records=pd.getCompound(RECORDS);if(records.getAllKeys().size()>16)return false;
        long now=t.level().getGameTime();String key=a.getUUID().toString();
        for(String x:records.getAllKeys()){
            if(!records.contains(x,Tag.TAG_COMPOUND))return false;
            var e=records.getCompound(x);
            if(x.equals(key)?e.getLong("until")>now:e.getLong("until")<=now)return false;
        }
        return true;
    }
    private static boolean canAnalyze(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||!legal(ANALYSIS,a,t,i)||!analysisConfig()||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=ANALYSIS_COST||s.getAuraCost(a,i,0)!=0D
            ||!budget(a,ANALYSIS_COST)||!loaded(a,34)||!recordVacant(a,t)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var map=holds();
        var carrier=nativePoison(a,t,i,HOLD+40);
        // At defaults ordinary one-stack poison deals at least 20 every 20 ticks. No fake stamina or early completion.
        return map!=null&&!map.containsKey(a.getUUID())&&carrier!=null&&carrier.getAmplifier()==0
            &&Float.isFinite(t.getHealth())&&t.getHealth()>64F;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!canAnalyze(a,t,i))return false;
        look(a,t);return true;
    }
    private static void look(Mob a,LivingEntity t){a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());}
    private static final class Analysis {
        final WeakReference<Mob> actor,foe;final WeakReference<ManasSkillInstance> skill;final WeakReference<MobEffectInstance> poison;
        final WeakReference<ServerLevel> world;
        final int key;final long opened;
        long first=-1,last=-1,closed=-1;
        int index;Object hold;
        boolean press,holdEntered,picked,tried,paid,recorded;
        Analysis(Mob a,Mob t,ManasSkillInstance i,MobEffectInstance e,int key){
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);poison=new WeakReference<>(e);
            world=new WeakReference<>((ServerLevel)a.level());this.key=key;opened=a.level().getGameTime();
        }
    }
    private record AnalysisRecord(Analysis f,WeakReference<CompoundTag> exact) {}
    private static final Map<Mob,Analysis> INPUTS=new WeakHashMap<>();
    private static final Map<Mob,Map<UUID,AnalysisRecord>> ANALYSES=new WeakHashMap<>();
    private static final ThreadLocal<Analysis> ANALYSIS_SCOPE=new ThreadLocal<>();
    private static Analysis scoped(LivingEntity a){var f=ANALYSIS_SCOPE.get();return f!=null&&f.actor.get()==a?f:null;}
    private static Analysis own(Mob a,ManasSkillInstance i){
        if(i==null)return null;
        var f=INPUTS.get(a);
        if(f==null||f.skill.get()!=i)return null;
        long now=a.level().getGameTime();
        if(f.closed>=0&&now-f.closed>2){INPUTS.remove(a,f);return null;}
        return f;
    }
    static boolean startAnalysis(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ANALYSIS_SCOPE.get()!=null||ISOLATION_SCOPE.get()!=null||own(a,i)!=null||!canAnalyze(a,target,i)||!slot(a,i,0,key))return false;
        var t=(Mob)target;var e=nativePoison(a,t,i,HOLD+40);if(e==null)return false;
        var f=new Analysis(a,t,i,e,key);INPUTS.put(a,f);ANALYSIS_SCOPE.set(f);
        boolean ok=false;
        try{ok=stock.getAsBoolean()&&f.press;return ok;}
        finally{ANALYSIS_SCOPE.remove();if(!ok)finish(a,i);}
    }
    public static void pressAnalysis(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=scoped(a);
        if(f==null){
            if(a instanceof Mob m&&own(m,i)!=null){finish(m,i);INPUTS.remove(m);}
            stock.run();return;
        }
        var h=holds();
        if(f.press||f.skill.get()!=i||key!=f.key||mode!=0||h==null||h.containsKey(a.getUUID())||!analysisInput(f))return;
        f.press=true;stock.run();
    }
    private static boolean analysisInput(Analysis f){
        var a=f.actor.get();var t=f.foe.get();var i=f.skill.get();var spot=f.poison.get();
        return a!=null&&t!=null&&i!=null&&spot!=null&&f.closed<0&&a.level()==f.world.get()&&legal(ANALYSIS,a,t,i)&&slot(a,i,0,f.key)
            &&spot.getAmplifier()==0&&nativePoison(a,t,i,21)==spot&&recordVacant(a,t)&&analysisConfig();
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        if(ANALYSIS_SCOPE.get()!=null||ISOLATION_SCOPE.get()!=null)return false;
        var f=own(a,i);var map=holds();long now=a.level().getGameTime();
        if(f==null||map==null||!f.press||t!=f.foe.get()||key!=f.key||tick!=f.index||f.closed>=0
            ||now-f.opened>HOLD+4||!analysisInput(f)||!budget(a,ANALYSIS_COST)
            ||map.get(a.getUUID())!=f.hold||(f.first<0?now-f.opened>3:now!=f.last+1))return false;
        if(f.first<0)f.first=now;
        f.last=now;f.holdEntered=false;f.picked=false;
        look(a,t);
        if(!loaded(a,34))return false;
        ANALYSIS_SCOPE.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            Object actual=map.get(a.getUUID());
            if(f.index==0&&f.holdEntered&&f.picked&&!f.tried&&actual!=null)f.hold=actual;
            f.index++;
            if(f.recorded){f.hold=null;NEXT.put(a,now+40);return false;}
            return keep&&f.holdEntered&&f.picked&&!f.tried&&f.hold!=null&&actual==f.hold&&f.index<HOLD;
        }finally{
            if(f.index==0&&f.holdEntered&&f.picked&&!f.tried)f.hold=map.get(a.getUUID());
            ANALYSIS_SCOPE.remove();
        }
    }
    public static boolean nativeHeld(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var f=scoped(a);
        if(f==null)return !(a instanceof Mob m&&mode==0&&own(m,i)!=null&&own(m,i).closed<0)&&stock.getAsBoolean();
        if(!f.press||f.holdEntered||i!=f.skill.get()||mode!=0||tick!=f.index||!analysisInput(f))return false;
        f.holdEntered=true;return stock.getAsBoolean();
    }
    public static LivingEntity analysisPick(LivingEntity a,Supplier<LivingEntity> stock){
        var f=scoped(a);if(f==null)return stock.get();
        if(f.picked||!f.holdEntered||!analysisInput(f))return null;
        var t=stock.get();if(t!=f.foe.get())return null;
        f.picked=true;return t;
    }
    public static boolean analysisPay(LivingEntity a,double aura,double mp,BooleanSupplier stock){
        var f=scoped(a);if(f==null)return stock.getAsBoolean();
        if(!f.holdEntered||!f.picked||f.tried||aura!=0D||mp!=ANALYSIS_COST||a.level().getGameTime()-f.first+1!=HOLD
            ||!analysisInput(f)||!budget(f.actor.get(),mp))return true;
        f.tried=true;var ep=TensuraStorages.getExistenceFrom(a);double m=ep.getMagicule(),p=ep.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=paid(a,ep,m,p,mp)&&analysisInput(f);return !f.paid;
    }
    public static void applyAnalysis(LivingEntity a,LivingEntity target,int ticks,Runnable stock){
        var f=scoped(a);if(f==null){stock.run();return;}
        if(!f.paid||f.recorded||target!=f.foe.get()||ticks!=DURATION||!analysisInput(f))return;
        var t=f.foe.get();String key=a.getUUID().toString();
        stock.run();
        var entry=t.getPersistentData().getCompound(RECORDS).getCompound(key);
        if(entry.getLong("until")!=t.level().getGameTime()+DURATION
            ||!entry.getString("dimension").equals(t.level().dimension().location().toString()))return;
        entry.putBoolean(SEAL,true);
        ANALYSES.computeIfAbsent(t,k->new HashMap<>()).put(a.getUUID(),new AnalysisRecord(f,new WeakReference<>(entry)));
        f.recorded=true;
    }
    public static boolean readAnalysis(LivingEntity target,UUID source,BooleanSupplier stock){
        if(source==null)return stock.getAsBoolean();
        var records=target.getPersistentData().getCompound(RECORDS);String key=source.toString();var n=records.getCompound(key);
        if(!n.getBoolean(SEAL))return stock.getAsBoolean();
        if(!(target instanceof Mob t)||!(target.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        var leases=ANALYSES.get(t);var record=leases==null?null:leases.get(source);
        var f=record==null?null:record.f;
        var a=f==null?null:f.actor.get();var i=f==null?null:f.skill.get();var e=f==null?null:f.poison.get();
        if(f!=null&&record.exact.get()==n&&a!=null&&i!=null&&e!=null&&f.foe.get()==t&&f.world.get()==t.level()
            &&w.getGameTime()<n.getLong("until")&&legal(ANALYSIS,a,t,i)&&nativePoison(a,t,i,1)==e)return stock.getAsBoolean();
        if(records.get(key)==n)records.remove(key);
        if(leases!=null)leases.remove(source,record);
        return false;
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=own(a,i);if(f==null||f.closed>=0)return;
        var map=holds();
        if(map!=null&&f.hold!=null&&map.get(a.getUUID())==f.hold)map.remove(a.getUUID(),f.hold);
        f.hold=null;f.closed=a.level().getGameTime();
    }
    public static boolean mayRelease(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=a instanceof Mob m?own(m,i):null;return f==null||key!=f.key||mode!=0;
    }
}
