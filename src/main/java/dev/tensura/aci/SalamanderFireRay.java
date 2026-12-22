package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.FireMagic;
import io.github.manasmods.tensura.entity.monster.SalamanderEntity;
import io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** One synchronous living-entity Fire ray. The native TNT and block branches are never ACI actions. */
public final class SalamanderFireRay implements AciApi.Adapter {
    static final SalamanderFireRay INPUT=new SalamanderFireRay();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:fire");
    private static final Map<Mob,Long> LAST_BOLT=new WeakHashMap<>(), LAST_FIRE=new WeakHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final Mob actor, target;
        final ManasSkillInstance ability;
        boolean entered, chosen, debited, applied;
        Frame(Mob actor,Mob target,ManasSkillInstance ability){this.actor=actor;this.target=target;this.ability=ability;}
    }
    private SalamanderFireRay(){}
    static boolean shape(ManasSkillInstance i){return Settings.salamanderFireRay&&i!=null&&ID.equals(i.getSkillId())
        &&i.getSkill().getClass()==FireMagic.class&&i.getModes()==1;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a!=null&&a.getTarget() instanceof Mob foe&&eligibleScope(a,foe,i,true);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 57;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((FireMagic)i.getSkill()).getCastingTime(i,a);}
    public double range(Mob a,ManasSkillInstance i){return 6;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&eligibleScope(a,m,i,true);}
    public LivingEntity select(Mob a,ManasSkillInstance i){
        return ObjectSelectionHelper.getTargetingEntity(a,6D,.2D,false,true,true) instanceof Mob t
            &&t==a.getTarget()&&direct(a,t)?t:null;
    }
    private static boolean direct(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel l)||!a.hasLineOfSight(t))return false;
        var eye=a.getEyePosition();var end=eye.add(a.getLookAngle().scale(6));
        var impact=t.getBoundingBox().inflate(.2).clip(eye,end);
        return impact.isPresent()&&DirectVoiceCannon.loaded(l,eye,end)&&DirectVoiceCannon.clear(l,a,eye,impact.get());
    }
    private static boolean eligibleScope(Mob a,Mob t,ManasSkillInstance i,boolean payment){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!OfflinePackProjectileProfile.matches()
            ||a.getClass()!=SalamanderEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||a.getTarget()!=t
            ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||t instanceof Creeper||t.fireImmune()||t.isInWaterOrRain()||t.getRemainingFireTicks()>0
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||!VerifiedLanes.fieldOpponent(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<9||a.distanceToSqr(t)>36)return false;
        if(l.getGameTime()-LAST_BOLT.getOrDefault(a,-1000L)<20||l.getGameTime()-LAST_FIRE.getOrDefault(a,-1000L)<160)return false;
        var spirit=(SalamanderEntity)a;var spell=(FireMagic)i.getSkill();var store=TensuraStorages.getSpiritFrom(a);
        var grade=store==null?null:store.getSpiritLevel(Element.FLAME);var skills=SkillAPI.getSkillsFrom(a);
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return skills!=null&&skills.getSkill(ID).orElse(null)==i&&spirit.getElemental()==Element.FLAME
            &&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0&&(grade==null||grade.compareTo(spell.getLevel())>=0)
            &&spell.getDefaultCastTime()==1&&spell.getMagiculeCost(a,i,0)==10&&spell.getAuraCost(a,i,0)==0
            &&(!payment||x!=null&&Double.isFinite(max)&&x.getMagicule()>=10+Math.max(1,max*.1));
    }
    static void join(EntityJoinLevelEvent e){
        if(Settings.salamanderFireRay&&!e.loadedFromDisk()&&e.getLevel() instanceof ServerLevel l
            &&e.getEntity() instanceof FireBoltProjectile p&&p.getOwner() instanceof SalamanderEntity a
            &&a.getClass()==SalamanderEntity.class&&!ProjectileSpells.marked(p))LAST_BOLT.put(a,l.getGameTime());
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!eligibleScope(a,t,i,true)||INPUT.select(a,i)!=t)return false;
        var f=new Frame(a,t,i);ACTIVE.set(f);
        try{original.run();return f.applied;}
        finally{ACTIVE.remove();}
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance i,int mode){
        var f=ACTIVE.get();if(f==null)return true;
        if(f.entered||f.actor!=a||f.ability!=i||mode!=0||!eligibleScope(f.actor,f.target,i,true))return false;
        f.entered=true;return true;
    }
    public static boolean scoped(){return ACTIVE.get()!=null;}
    public static Entity select(LivingEntity a,Entity selected,double range){
        var f=ACTIVE.get();if(f==null)return selected;
        if(!f.entered||f.chosen||f.actor!=a||selected!=f.target||range!=6||!direct(f.actor,f.target)||!eligibleScope(f.actor,f.target,f.ability,true))return null;
        f.chosen=true;return selected;
    }
    public static boolean mayDebit(LivingEntity a,ManasSkillInstance i,int mode){
        var f=ACTIVE.get();if(f==null)return true;
        if(!f.chosen||f.debited||f.actor!=a||f.ability!=i||mode!=0||!direct(f.actor,f.target)||!eligibleScope(f.actor,f.target,i,true))return false;
        f.debited=true;return true;
    }
    public static boolean mayIgnite(LivingEntity t,int ticks){
        var f=ACTIVE.get();if(f==null)return true;
        if(!f.debited||f.applied||f.target!=t||ticks!=100||!direct(f.actor,f.target)||!eligibleScope(f.actor,f.target,f.ability,false))return false;
        f.applied=true;LAST_FIRE.put(f.actor,f.actor.level().getGameTime());return true;
    }
}
