package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedBattlewillLionConfig;
import dev.tensura.aci.mixin.ScopedBattlewillKickConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;

/** Source-only native immediate strikes. Nothing grants skills, attributes, aura or a native cooldown. */
public enum ScopedBattlewill implements AciApi.Adapter {
    LION("roaring_lion_punch","RoaringLionPunchArt"), KICK("earthshatter_kick","EarthshatterKickArt");
    public static final String PKG="io.github.manasmods.tensura.ability.battlewill.melee.";
    final ResourceLocation id;final String type;
    ScopedBattlewill(String id,String type){this.id=ResourceLocation.parse("tensura:"+id);this.type=type;}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> RETRY=new WeakHashMap<>();
    private static final class Frame {
        final ScopedBattlewill lane;final Mob actor,foe;final ServerLevel level;final ManasSkillInstance known;final int key;final double aura;
        boolean entered,billed,billing,tried,landed,knock,mastery;
        Frame(ScopedBattlewill lane,Mob actor,Mob foe,ManasSkillInstance known,int key,double aura){
            this.lane=lane;this.actor=actor;this.foe=foe;this.known=known;this.key=key;this.aura=aura;level=(ServerLevel)actor.level();
        }
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matches()
            ||OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    static ScopedBattlewill adapter(ManasSkillInstance i){
        if(i==null||!Settings.scopedBattlewill||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!Profile.MATCH||!StockCastOwnership.pinnedPair()||i.getModes()!=1)return null;
        for(var a:values())if(a.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(PKG+a.type))return a;
        return null;
    }
    private static boolean pinned(ScopedBattlewill a){
        if(a==LION){
            var c=ScopedBattlewillLionConfig.aci$config();
            return c!=null&&c.auraCost==10&&c.maxAuraMultiplier==.1&&c.maxAuraUsed==2000&&c.maxAuraUsedMastered==4000;
        }
        var c=ScopedBattlewillKickConfig.aci$config();
        return c!=null&&c.auraCost==150&&c.radius==5&&c.baseDamage==10;
    }
    private double reach(Mob a){
        if(this==KICK)return 4.5;
        var attr=a.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        // No synthesized player attribute, even if a modded body does not expose it.
        return attr==null?0:3+attr.getValue();
    }
    private double aura(Mob a){return this==LION?Math.min(.1*EnergyHelper.getMaxAura(a),2000):150;}
    static boolean groundPressBody(Mob a,Mob t,ManasSkillInstance i){
        if(a.getClass()==GoblinEntity.class)return true;
        // Keep both stock teaching and the amphibian's native flight controller out.
        return Settings.scopedFieldArts&&Settings.nativeSpellcraftPriority&&VerifiedLanes.fieldInput(a,t,i)&&a.onGround()&&!a.isInLiquid()&&!a.isNoGravity()
            &&!(a instanceof io.github.manasmods.tensura.entity.monster.LizardmanEntity l&&l.isFlying())
            &&!a.getPersistentData().contains("trnightmare_taught_spells");
    }
    private static boolean live(ScopedBattlewill lane,Mob a,Mob t,ManasSkillInstance i){
        if(lane==null||adapter(i)!=lane||!pinned(lane)||!groundPressBody(a,t,i)||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||t.isNoAi()||!a.isAlive()||!t.isAlive()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||NativeOrigins.changing(a)
            ||a.isShiftKeyDown()||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isSleeping()||!a.onGround()
            ||a.isInLiquid()||t.isPassenger()||t.isVehicle()||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill skill)||skill.getMagiculeCost(a,i,0)!=0)return false;
        double reach=lane.reach(a);
        if(!Double.isFinite(reach)||reach<=0||reach>9||a.distanceToSqr(t)>reach*reach)return false;
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(a);
        if(storage==null||storage.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        return lane==LION?a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&skill.getAuraCost(a,i,0)==10&&Double.isFinite(a.getAttributeValue(Attributes.ATTACK_DAMAGE))
            :skill.getAuraCost(a,i,0)==150&&t.onGround()&&!TensuraGameRules.canSkillGrief(w)
             &&a.getBoundingBox().inflate(5).intersects(t.getBoundingBox());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var lane=adapter(i);
        if(lane==null||!(a.getTarget() instanceof Mob t)||!live(lane,a,t,i)
            ||a.level().getGameTime()<RETRY.getOrDefault(a,0L)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        return funded(lane,a);
    }
    private static boolean funded(ScopedBattlewill lane,Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);
        double max=EnergyHelper.getMaxAura(a),due=lane.aura(a);
        return ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(max)&&max>0&&Double.isFinite(due)&&due>0
            &&ep.getAura()>=due+Math.max(1,max*.1);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public boolean pressed(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 64;}
    @Override public double range(Mob a,ManasSkillInstance i){return reach(a);}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var lane=adapter(i);
        if(lane==null||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,t.getBoundingBox().getCenter());
        a.setYHeadRot(a.getYRot());
        return lane==KICK||ObjectSelectionHelper.getTargetingEntity(a,lane.reach(a),false)==t;
    }
    private static boolean owns(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.actor);
        return live(f.lane,f.actor,f.foe,f.known)&&Combat.authorizesDirectPress(f.actor,f.foe,f.known,0)
            &&slots!=null&&slots.isAbilityInActivePreset(f.key,f.known.getSkill(),0);
    }
    static boolean press(Mob actor,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(target instanceof Mob foe)||!aim(actor,target,i))return false;
        var lane=adapter(i);if(lane==null)return false;
        var f=new Frame(lane,actor,foe,i,key,lane.aura(actor));ACTIVE.set(f);
        try{original.getAsBoolean();return f.billed&&f.tried;}
        finally{
            ACTIVE.remove();
            if(f.billed)RETRY.put(actor,f.level.getGameTime()+40); // attempt interval; not native cooldown
        }
    }
    private static Frame scope(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.actor==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode,ScopedBattlewill lane){
        var f=scope(a);if(f==null)return true;
        return !f.entered&&key==f.key&&mode==0&&i==f.known&&f.lane==lane&&owns(f)&&(f.entered=true);
    }
    public static LivingEntity aimed(LivingEntity a,double reach,boolean through,Supplier<LivingEntity> original){
        var f=scope(a);if(f==null)return original.get();
        return f.entered&&f.lane==LION&&!through&&reach==f.lane.reach(f.actor)&&owns(f)&&original.get()==f.foe?f.foe:null;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,double aura,double mp,BooleanSupplier nativePay){
        var f=scope(a);if(f==null)return nativePay.getAsBoolean();
        if(i!=f.known||!f.entered||f.billed||f.billing||mode!=0||!owns(f)||!funded(f.lane,f.actor)
            ||aura!=f.aura||mp!=0)return true;
        f.billing=true;
        try{boolean refused=nativePay.getAsBoolean();f.billed=!refused;return refused;}
        finally{f.billing=false;}
    }
    public static List<LivingEntity> neighbors(LivingEntity a,Class<LivingEntity> type,Supplier<List<LivingEntity>> original){
        var f=scope(a);if(f==null)return original.get();
        if(f.lane!=KICK||type!=LivingEntity.class||!f.entered||!f.billed||!owns(f))return List.of();
        return original.get().stream().filter(t->t==f.foe).toList();
    }
    private static boolean source(Frame f,DamageSource d){
        return d!=null&&d.getEntity()==f.actor&&d instanceof TensuraDamageSource sd&&sd.tensura$getAbilityInstance()==f.known
            &&sd.tensura$getAbilityMode()==0;
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource d,float damage,BooleanSupplier nativeHit){
        var f=scope(a);if(f==null)return nativeHit.getAsBoolean();
        if(!f.billed||f.tried||!owns(f)||t!=f.foe||!source(f,d)||!Float.isFinite(damage)
            ||damage<=0||(f.lane==KICK&&damage!=10)||damage>1000)return false;
        f.tried=true;f.landed=nativeHit.getAsBoolean();return f.landed;
    }
    public static boolean knock(LivingEntity a,LivingEntity t,float force){
        var f=scope(a);if(f==null)return true;
        return t==f.foe&&f.landed&&!f.knock&&owns(f)&&Float.isFinite(force)&&force>=0&&force<=15&&(f.knock=true);
    }
    public static boolean itemHook(LivingEntity actor,Entity victim,ItemStack item,DamageSource cause){
        var f=scope(actor);
        // The selected native branch uses bare hands; an item acquired by a nested hit cannot gain this cast.
        return f==null||victim==f.foe&&f.landed&&item.isEmpty()&&source(f,cause)&&owns(f);
    }
    public static boolean mastery(LivingEntity a,ManasSkillInstance i){
        var f=scope(a);if(f==null)return true;
        return i==f.known&&f.billed&&!f.mastery&&(f.lane==KICK||f.landed)&&(f.mastery=true);
    }
    public static boolean allowNativeGrief(LivingEntity a,BooleanSupplier source){
        return scope(a)==null&&source.getAsBoolean();
    }
}
