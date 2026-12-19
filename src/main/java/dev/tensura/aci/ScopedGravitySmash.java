package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.attribute.TensuraGlobalAttributeIds;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;

/** Isolate the two provider passive toggle callbacks to one genuine native NPC Mace smash. */
public final class ScopedGravitySmash {
    public static final String MANIP="io.github.manasmods.tensura.ability.skill.extra.GravityManipulationSkill",
        DOM="io.github.manasmods.tensura.ability.skill.extra.GravityDominationSkill";
    public interface Woven {}
    private static final ResourceLocation BOOST=TensuraGlobalAttributeIds.ELEMENTAL_BOOST;
    private static final ResourceLocation DEGRADE=TensuraGlobalAttributeIds.DOMINATION_DEGRADATION;
    private enum Lane{
        DOMINATION("gravity_domination",DOM,3D),MANIPULATION("gravity_manipulation",MANIP,1.5D);
        final ResourceLocation id;final String type;final double factor;
        Lane(String id,String type,double factor){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",id);this.type=type;this.factor=factor;
        }
    }
    private static final ThreadLocal<Scope> IN=new ThreadLocal<>();
    private static final Set<DamageSource> USED=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Scope {
        final Mob a,t;final DamageSource d;final SkillStorage storage;final Lane lane;final ManasSkillInstance i;
        final AttributeInstance boost,degrade;final float raw;
        AttributeModifier modifier;boolean toggling=true,expectedSetter,foreign,restoring,admitted;
        Scope(Mob a,Mob t,DamageSource d,SkillStorage b,Lane lane,ManasSkillInstance i,float input){
            this.a=a;this.t=t;this.d=d;storage=b;this.lane=lane;this.i=i;raw=input;
            boost=a.getAttribute(TensuraAttributes.GRAVITY_BOOST);degrade=a.getAttribute(TensuraAttributes.GRAVITY_RESIST_DEGRADATION);
        }
        boolean slot(){return SkillAPI.getSkillsFrom(a)==storage&&storage.getSkill(lane.id).orElse(null)==i;}
        boolean noCompetingToggle(){
            return storage.getLearnedSkills().size()<=128&&storage.getLearnedSkills().stream()
                .noneMatch(k->k!=i&&k.isToggled()&&(Lane.DOMINATION.id.equals(k.getSkillId())||Lane.MANIPULATION.id.equals(k.getSkillId())));
        }
        boolean vacant(){
            return !foreign&&pair(a,t,d)&&slot()&&ready(a,i,lane)&&!i.isToggled()&&noCompetingToggle()
                &&boost!=null&&degrade!=null&&boost.getModifier(BOOST)==null&&degrade.getModifier(DEGRADE)==null
                &&storage.getHeldSkills().isEmpty();
        }
        boolean held(){
            return !foreign&&slot()&&i.isToggled()&&pair(a,t,d)&&ready(a,i,lane)&&noCompetingToggle()
                &&modifier!=null&&boost.getModifier(BOOST)==modifier
                &&modifier.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL&&modifier.amount()==lane.factor-1
                &&degrade.getModifier(DEGRADE)==null;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedGravitySmash
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static boolean pair(Mob a,Mob t,DamageSource d){
        return enabled()&&a.getClass()==GoblinEntity.class&&t!=null&&t.getClass()==Zombie.class&&d!=null
            &&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==a&&d.getDirectEntity()==a
            &&a.getMainHandItem().is(Items.MACE)&&MaceItem.canSmashAttack(a)
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&a.getTarget()==t&&t.getTarget()==a&&a.distanceToSqr(t)<=16D&&a.hasLineOfSight(t)
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&!t.isInvulnerable()&&t.isPickable()
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&Combat.ordinaryMovementMob(a);
    }
    private static boolean ready(Mob a,ManasSkillInstance i,Lane l){
        if(i==null||!(i.getSkill() instanceof Woven)||!l.id.equals(i.getSkillId())||!l.type.equals(i.getSkill().getClass().getName())
            ||i.getModes()!=1||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||l==Lane.DOMINATION&&i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canBeToggled(a))return false;
        var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).GravityManipulation;
        return cfg!=null&&cfg.dominationBoost==3D&&cfg.manipulationBoost==1.5D;
    }
    public static boolean smash(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource s,Changeable<Float> damage,
                               Function<Changeable<Float>,Boolean> stock){
        var old=IN.get();
        if(old!=null){
            if(old.a==a&&old.i==i)return true; // Never borrow our temporary toggle on nested damage.
            return stock.apply(damage);
        }
        if(i.isToggled()||!(a instanceof Mob m)||!(t instanceof Mob foe)||!pair(m,foe,s)||USED.contains(s))
            return stock.apply(damage);
        var b=SkillAPI.getSkillsFrom(m);if(b==null||b.getLearnedSkills().size()>128)return stock.apply(damage);
        var source=damage.get();if(source==null||!Float.isFinite(source)||source<=0F||source>10000F)return stock.apply(damage);
        Scope q=null;
        for(Lane l:Lane.values()){
            var j=b.getSkill(l.id).orElse(null);if(!ready(m,j,l)||j.isToggled())continue;
            var attempt=new Scope(m,foe,s,b,l,j,source);
            if(!attempt.vacant()||!j.canActivateSkill(m,0))continue;
            q=attempt;break;
        }
        if(q==null||q.i!=i)return stock.apply(damage);
        final var f=q;
        Float result=null;boolean ok=false,cleared=false;
        IN.set(f);
        try{
            if(!ExtraToggles.change(m,b,i,true,()->{
                if(!f.vacant()||damage.get()==null||damage.get().floatValue()!=f.raw)return false;
                f.expectedSetter=true;f.admitted=true;return true;
            })||!f.held())return true;
            f.toggling=false;
            // Run the real callback against its own Changeable with the unmodified input.
            // Publish the value computed by native code only after custody-safe rollback.
            var privateDamage=Changeable.of(f.raw);
            ok=stock.apply(privateDamage);
            result=privateDamage.get();
            ok=ok&&f.held()&&result!=null&&Float.isFinite(result)&&result>f.raw&&result==(float)(f.raw*f.lane.factor);
        }catch(RuntimeException|LinkageError rejected){ok=false;}
        finally{if(f.admitted)cleared=close(f);else IN.remove();}
        if(ok&&cleared&&pair(m,foe,s)&&f.slot()&&damage.get()!=null&&damage.get().floatValue()==f.raw&&USED.add(s))
            damage.set(result);
        return true;
    }
    public static void setter(ManasSkillInstance i,boolean value){
        var f=IN.get();if(f==null||f.i!=i)return;
        if(!f.expectedSetter||value==f.restoring){f.foreign=true;return;}
        f.expectedSetter=false;
    }
    public static void nativeBoost(LivingEntity a,Holder<Attribute> key,double boost,ManasSkillInstance i,Runnable stock){
        var f=IN.get();
        if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(!f.admitted||!f.toggling||f.expectedSetter||f.restoring||f.foreign||f.modifier!=null||key!=TensuraAttributes.GRAVITY_BOOST
            ||boost!=f.lane.factor||!f.slot()||!f.i.isToggled()||f.boost.getModifier(BOOST)!=null)return;
        stock.run();
        f.modifier=f.boost.getModifier(BOOST);
    }
    public static boolean nativeDegradation(LivingEntity a,ManasSkillInstance i){
        var f=IN.get();return f==null||f.a!=a||f.i!=i;
    }
    private static boolean close(Scope f){
        boolean clean=false;
        try{
            f.restoring=true;f.toggling=false;
            if(f.slot()&&!f.foreign&&f.i.isToggled()){
                f.expectedSetter=true;f.i.setToggled(false);
                if(f.modifier!=null&&f.boost.getModifier(BOOST)==f.modifier&&f.degrade.getModifier(DEGRADE)==null){
                    f.i.onToggleOff(f.a);clean=!f.i.isToggled()&&!f.foreign;
                }
                f.storage.checkAndMarkDirty(f.i);
            }
        }catch(RuntimeException|LinkageError refused){clean=false;}
        finally{
            try{if(f.modifier!=null&&f.boost.getModifier(BOOST)==f.modifier)f.boost.removeModifier(BOOST);}
            finally{IN.remove();}
        }
        return clean&&f.boost.getModifier(BOOST)==null&&f.degrade.getModifier(DEGRADE)==null;
    }
    private ScopedGravitySmash(){}
}
