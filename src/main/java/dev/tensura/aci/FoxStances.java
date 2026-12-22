package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Only the providers' already-mastered native self toggles. No analysis, crafting or Greed input. */
public final class FoxStances {
    public static final String MAMMON="com.foxablazeultimate.ability.skill.mammon.MammonSkill";
    private static final String RAPHAEL="com.foxablazeultimate.ability.skill.raphael.RaphaelSkill";
    private static final String TAG="tensura_aci_fox_stance_v1";
    private static final String HASH="90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472";
    private static final class Trust{
        static final boolean OK=check();
        private static boolean check(){
            try{return NightmareDiscovery.hasDigest("foxablazeultimate",HASH);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private enum Route {
        SAGE("raphael",RAPHAEL), ACCEL("mammon",MAMMON);
        final ResourceLocation id;final String impl;
        Route(String id,String impl){this.id=ResourceLocation.fromNamespaceAndPath("foxablazeultimate",id);this.impl=impl;}
    }
    private record Part(Holder<Attribute> attribute,String nativeKey,double amount,AttributeModifier.Operation op){}
    private static final AttributeModifier.Operation ADD=AttributeModifier.Operation.ADD_VALUE;
    private static final AttributeModifier.Operation BASE=AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    private static List<Part> parts(Route r){
        if(r==Route.SAGE)return List.of(
            new Part(Attributes.MOVEMENT_SPEED,"RAPHAEL_MOVEMENT",.2,BASE),
            new Part(Attributes.ATTACK_SPEED,"RAPHAEL_ATTACK",1,ADD),
            new Part(TensuraAttributes.CHANT_SPEED,"RAPHAEL_CHANT",5,ADD),
            new Part(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE,"RAPHAEL_DODGE_M",80,ADD),
            new Part(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE,"RAPHAEL_DODGE_P",80,ADD),
            new Part(TensuraAttributes.ABILITY_LEARNING_GAIN,"RAPHAEL_LEARNING",18,ADD),
            new Part(TensuraAttributes.ABILITY_MASTERY_GAIN,"RAPHAEL_MASTERY",18,ADD),
            new Part(TensuraAttributes.PRESENCE_SENSE,"RAPHAEL_PRESENCE_SENSE",8,ADD),
            new Part(TensuraAttributes.AURA_GAIN,"RAPHAEL_AURA_GAIN",8,ADD),
            new Part(TensuraAttributes.MAGICULE_GAIN,"RAPHAEL_MAGICULE_GAIN",8,ADD));
        return List.of(new Part(Attributes.MOVEMENT_SPEED,"THOUGHT_ACCELERATION",.02,ADD),
            new Part(Attributes.ATTACK_SPEED,"THOUGHT_ACCELERATION",.4,ADD),
            new Part(TensuraAttributes.CHANT_SPEED,"THOUGHT_ACCELERATION",2,ADD),
            new Part(TensuraAttributes.DODGE_INVULNERABILITY,"THOUGHT_ACCELERATION",1,ADD));
    }
    private static final ClassValue<Map<String,ResourceLocation>> KEYS=new ClassValue<>(){
        protected Map<String,ResourceLocation> computeValue(Class<?> c){
            var r=Arrays.stream(Route.values()).filter(x->x.impl.equals(c.getName())).findFirst().orElse(null);
            if(r==null)return Map.of();
            var m=new HashMap<String,ResourceLocation>();
            try{
                for(var p:parts(r)){
                    var f=c.getDeclaredField(p.nativeKey());if(!f.trySetAccessible()||!(f.get(null) instanceof ResourceLocation k)
                      ||!k.getNamespace().equals("foxablazeultimate"))return Map.of();
                    m.put(p.nativeKey(),k);
                }
                return Map.copyOf(m);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return Map.of();}
        }
    };
    private record Cell(Part shape,AttributeInstance a,ResourceLocation id){
        AttributeModifier current(){return a.getModifier(id);}
        boolean expected(AttributeModifier m){
            return m!=null&&id.equals(m.id())&&m.amount()==shape.amount()&&m.operation()==shape.op();
        }
    }
    private static List<Cell> cells(Mob a,ManasSkillInstance i,Route r){
        var keys=KEYS.get(i.getSkill().getClass());if(keys.isEmpty())return List.of();
        var out=new ArrayList<Cell>();
        for(var s:parts(r)){var attr=a.getAttribute(s.attribute());var key=keys.get(s.nativeKey());
            if(key==null)return List.of();if(attr!=null)out.add(new Cell(s,attr,key));}
        return out;
    }
    private static final class Lease{
        final Route route; final WeakReference<Mob> target;final WeakReference<ManasSkillInstance> skill;final long until;
        List<Cell> cells; List<AttributeModifier> nativeWrites=List.of(); boolean owned,foreign;
        Lease(Route r,Mob t,ManasSkillInstance i,List<Cell> cells,long until){route=r;target=new WeakReference<>(t);skill=new WeakReference<>(i);this.cells=cells;this.until=until;}
    }
    private static final WeakHashMap<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<ManasSkillInstance,Lease> OBSERVED=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> SET=new ThreadLocal<>();
    private static Route route(ManasSkillInstance i){
        if(i==null||!Trust.OK)return null;
        for(var r:Route.values())if(r.id.equals(i.getSkillId())&&r.impl.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean pin(){return Trust.OK&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    private static boolean same(Mob a,Mob t,SkillStorage bag,ManasSkillInstance i,Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.foxStances&&pin()
          &&a.getClass()==GoblinEntity.class&&t!=null&&t.getClass()==Zombie.class&&a.getTarget()==t&&t.getTarget()==a
          &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
          &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()
          &&a.distanceToSqr(t)<=100&&a.hasLineOfSight(t)&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null
          &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)
          &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
          &&NativeOwnership.singleOwnerLane(a,t,null)&&SkillAPI.getSkillsFrom(a)==bag&&bag.getSkill(r.id).orElse(null)==i
          &&!DragonForceModes.carrying(a)&&route(i)==r&&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()
          &&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&i.isMastered(a)&&i.canBeToggled(a)&&i.canInteractSkill(a);
    }
    private static boolean useful(Mob a,SkillStorage bag,Route r){
        if(r==Route.SAGE)return a.hurtTime>0;
        return bag.getLearnedSkills().stream().anyMatch(i->!i.shouldRemove()&&!i.isTemporarySkill()
            &&i.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic&&i.canInteractSkill(a));
    }
    private static boolean config(ManasSkillInstance i,Route r) {
        try{
            if(r==Route.ACCEL){
                var c=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig.class).ThoughtAcceleration;
                return c!=null&&c.chantSpeed==2&&c.dodgeInvulnerability==1&&c.movementSpeedMastered==.02&&c.attackSpeedMastered==.4;
            }
            var m=i.getSkill().getClass().getDeclaredMethod("cfg");
            if(!m.trySetAccessible())return false;var c=m.invoke(null);if(c==null)return false;
            String[] fields={"movementBonus","attackSpeedBonus","chantSpeedBonus","dodgeChanceBonus","learningBonusMastered","masteryBonusMastered","presenceSenseBonusMastered","epGainBonusMastered"};
            double[] fixed={.2,1,5,80,18,18,8,8};
            for(int j=0;j<fields.length;j++)if(!(c.getClass().getField(fields[j]).get(c) instanceof Number n)||n.doubleValue()!=fixed[j])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){return false;}
    }
    private static boolean vacant(Mob a,SkillStorage bag,ManasSkillInstance i,Route r,List<Cell> cells){
        return !cells.isEmpty()&&!i.isToggled()&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&bag.getHeldSkills().isEmpty()
          &&config(i,r)&&useful(a,bag,r)&&cells.stream().allMatch(c->c.current()==null);
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage bag){
        if(!Settings.foxStances||SET.get()!=null||a.getPersistentData().contains(TAG)||ACTIVE.containsKey(a)
          ||!(target instanceof Mob t)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:Route.values()){
            var i=bag.getSkill(r.id).orElse(null);
            if(i==null||!same(a,t,bag,i,r))continue;
            var list=cells(a,i,r);if(!vacant(a,bag,i,r,list))continue;
            long now=a.level().getGameTime();NEXT.put(a,now+160);
            try{
                return ExtraToggles.change(a,bag,i,true,()->{
                    if(!same(a,t,bag,i,r)||!vacant(a,bag,i,r,list))return false;
                    var d=new CompoundTag();d.putString("id",r.id.toString());
                    a.getPersistentData().put(TAG,d);
                    i.getOrCreateTag().putUUID(TAG,a.getUUID());
                    var p=new Lease(r,t,i,list,now+80);ACTIVE.put(a,p);OBSERVED.put(i,p);SET.set(i);return true;
                });
            }catch(RuntimeException|LinkageError unavailable){return false;}
            finally{
                SET.remove();var f=ACTIVE.get(a);
                if(f!=null&&f.skill.get()==i){
                    if(!capture(a,i,f))retire(a,bag,i,f);
                }
            }
        }
        return false;
    }
    private static boolean marked(Mob a,ManasSkillInstance i,Route r){
        var k=i!=null?i.getTag():null;
        return r!=null&&k!=null&&k.hasUUID(TAG)&&a.getUUID().equals(k.getUUID(TAG))
          &&a.getPersistentData().getCompound(TAG).getString("id").equals(r.id.toString());
    }
    private static boolean capture(Mob a,ManasSkillInstance i,Lease f){
        if(!marked(a,i,f.route)||f.foreign||!i.isToggled())return false;
        var taken=new ArrayList<AttributeModifier>();
        var d=a.getPersistentData().getCompound(TAG);
        boolean useful=false;
        for(var c:f.cells){
            var m=c.current();if(m!=null&&!c.expected(m))return false;
            taken.add(m);
            String k=c.shape().nativeKey();d.putBoolean(k+"_present",m!=null);
            if(m!=null){d.putString(k,m.id().toString());if(c.shape().attribute()==Attributes.MOVEMENT_SPEED||c.shape().attribute()==TensuraAttributes.CHANT_SPEED)useful=true;}
        }
        f.nativeWrites=Collections.unmodifiableList(taken);f.owned=true;d.putBoolean("captured",true);a.getPersistentData().put(TAG,d);return useful;
    }
    private static boolean owns(Mob a,ManasSkillInstance i,Route r,Lease f){
        if(!Trust.OK||!marked(a,i,r))return false;
        var at=cells(a,i,r);if(at.isEmpty())return false;
        if(f!=null){
            if(!f.owned||f.foreign||f.skill.get()!=i||f.route!=r||f.cells.size()!=at.size())return false;
            for(int j=0;j<at.size();j++)if(at.get(j).a()!=f.cells.get(j).a()||at.get(j).current()!=f.nativeWrites.get(j))return false;
            return true;
        }
        var d=a.getPersistentData().getCompound(TAG);if(!d.getBoolean("captured"))return false;
        for(var c:at){
            var old=c.current();String k=c.shape().nativeKey();
            if(!d.contains(k+"_present")||d.getBoolean(k+"_present")!=(old!=null)
              ||old!=null&&(!c.expected(old)||!d.getString(k).equals(old.id().toString())))return false;
        }
        return true;
    }
    private static void retire(Mob a,SkillStorage b,ManasSkillInstance i,Lease f){
        var r=route(i);if(!Trust.OK)return; // preserve provenance when the actual provider is absent or changed
        boolean marked=marked(a,i,r);boolean ours=marked&&owns(a,i,r,f);
        ACTIVE.remove(a);if(f!=null)OBSERVED.entrySet().removeIf(entry->entry.getValue()==f);
        a.getPersistentData().remove(TAG);
        if(marked)i.getOrCreateTag().remove(TAG);
        if(!ours||!i.isToggled())return;
        SET.set(i);
        try{i.setToggled(false);i.onToggleOff(a);b.checkAndMarkDirty(i);}
        finally{SET.remove();}
    }
    public static void setter(ManasSkillInstance i){
        if(SET.get()==i){SET.remove();return;}
        var f=OBSERVED.get(i);if(f!=null)f.foreign=true;
        var t=i.getTag();if(t!=null&&t.hasUUID(TAG))t.remove(TAG);
    }
    public static void refresh(ManasSkillInstance i,LivingEntity e,Runnable nativeTick){
        if(!(e instanceof Mob m)){nativeTick.run();return;}
        var f=ACTIVE.get(m);
        if(f==null||f.route!=Route.ACCEL||f.skill.get()!=i){nativeTick.run();return;}
        var b=SkillAPI.getSkillsFrom(m);
        if(b==null||!same(m,f.target.get(),b,i,f.route)||!config(i,f.route)||!owns(m,i,f.route,f)){
            if(b!=null)retire(m,b,i,f);return;
        }
        nativeTick.run();
        if(!capture(m,i,f))retire(m,b,i,f);
    }
    private static void review(Mob a,boolean force){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return;
        var id=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("id"));
        var i=id==null?null:b.getSkill(id).orElse(null);var r=route(i);var f=ACTIVE.get(a);
        if(force||f==null||r==null||w.getGameTime()>=f.until||!i.isToggled()||!owns(a,i,r,f)||!same(a,f.target.get(),b,i,r))retire(a,b,i,f);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a)review(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)review(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Mob a)review(a,true);
        for(var l:new ArrayList<>(ACTIVE.entrySet()))if(l.getKey()!=null&&l.getValue().target.get()==e.getEntity())review(l.getKey(),true);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var l:new ArrayList<>(ACTIVE.entrySet())){
            var a=l.getKey();var t=l.getValue().target.get();
            if(a!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))review(a,true);
        }
    }
    static void register(){
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            if(e instanceof Mob a&&marked(a,i,route(i)))review(a,true);
            return EventResult.pass();
        });
    }
    private FoxStances(){}
}
