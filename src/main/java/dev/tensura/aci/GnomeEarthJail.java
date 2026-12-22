package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthJailMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.monster.WarGnomeEntity;
import io.github.manasmods.tensura.entity.template.subclass.IElementalSpirit;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.skill.ResistanceSkills;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

/** Scoped synchronous release of an existing Earth Jail, never a terrain-field substitute. */
public final class GnomeEarthJail implements AciApi.Adapter {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:earth_jail");
    static final GnomeEarthJail INPUT=new GnomeEarthJail();
    static final int WINDUP=140, RETRY=440;
    static final double MIN=16.25, MAX=19.0, COST=30_000, NATIVE_RANGE=20;
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ResourceLocation GNOME=ResourceLocation.parse("tensura:war_gnome");
    private static final WeakHashMap<Mob,Long> ATTEMPTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> SPHERE=new WeakHashMap<>();
    private static final class Frame {
        final Mob a,t;
        final ManasSkillInstance i;
        boolean offered,paid,struck,landed,stale;
        int statusAttempts;
        Frame(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;}
    }
    private GnomeEarthJail(){}
    public static void stockSphere(WarGnomeEntity actor){
        if(Settings.gnomeEarthJail&&actor.getClass()==WarGnomeEntity.class&&actor.level() instanceof ServerLevel l&&l.getServer().isSameThread())
            SPHERE.put(actor,l.getGameTime()+4);
    }
    static boolean exact(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==EarthJailMagic.class;
    }
    static boolean shape(ManasSkillInstance i){return Settings.gnomeEarthJail&&exact(i);}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&qualified(a,t,i,true);
    }
    private static boolean statusesClear(Mob t){
        return !t.hasEffect(interference())&&!t.hasEffect(burden())&&!t.hasEffect(fragility());
    }
    private static Holder<MobEffect> interference(){return TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE);}
    private static Holder<MobEffect> burden(){return TensuraMobEffects.getReference(TensuraMobEffects.BURDEN);}
    private static Holder<MobEffect> fragility(){return TensuraMobEffects.getReference(TensuraMobEffects.FRAGILITY);}
    private static boolean qualified(Mob a,Mob t,ManasSkillInstance i,boolean pre){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||a.getClass()!=WarGnomeEntity.class||!GNOME.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()
            ||a.getTarget()!=t||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!VerifiedLanes.fieldOpponent(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||a.isBaby()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||!a.onGround()||!t.onGround()||a.isInWaterOrBubble()||t.isInWaterOrBubble()
            ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())||!(t instanceof Enemy)
            ||!t.isPickable()||t.isInvulnerable()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)
            ||((WarGnomeEntity)a).getMagicID()!=0||l.getGameTime()<SPHERE.getOrDefault(a,-1L)||a.distanceToSqr(t)<MIN*MIN||a.distanceToSqr(t)>MAX*MAX
            ||SkillUtils.isSkillToggled(t,ResistanceSkills.EARTH_ATTACK_NULLIFICATION.get()))return false;
        var from=a.getEyePosition();var to=t.getEyePosition();
        if(!DirectVoiceCannon.loaded(l,from,to)||!DirectVoiceCannon.clear(l,a,from,to)
            ||l.players().stream().anyMatch(p->new AABB(from,to).inflate(12).intersects(p.getBoundingBox())))return false;
        var book=SkillAPI.getSkillsFrom(a);var spirit=(IElementalSpirit)a;
        var x=TensuraStorages.getExistenceFrom(a);var s=(EarthJailMagic)i.getSkill();
        var cfg=ConfigRegistry.getConfig(SpiritualMagicConfig.class).EarthJail;
        var space=TensuraStorages.getSpiritFrom(a);var grade=space==null?null:space.getSpiritLevel(Element.EARTH);
        double reserve=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&x!=null&&spirit.getElemental()==Element.EARTH
            &&spirit.getSpiritLevel().compareTo(s.getLevel())>=0&&(grade==null||grade.compareTo(s.getLevel())>=0)
            &&cfg!=null&&cfg.range==NATIVE_RANGE&&cfg.jailDamage==50&&cfg.jailDuration==1200
            &&cfg.jailSpeed==6&&cfg.jailSpeedResisted==4&&cfg.jailBurden==2&&cfg.jailFragility==2&&cfg.cooldown==20
            &&s.getCastingTime(i,a)==WINDUP&&s.getMagiculeCost(a,i,0)==COST&&s.getAuraCost(a,i,0)==0
            &&(!pre||statusesClear(t)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)&&!i.onCoolDown(0)
               &&Double.isFinite(reserve)&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=COST+Math.max(1,reserve*.10)
               &&l.getGameTime()>=ATTEMPTS.getOrDefault(a,-1L));
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return 68;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return WINDUP;}
    @Override public double range(Mob a,ManasSkillInstance i){return MAX;}
    @Override public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){return target instanceof Mob t&&qualified(a,t,i,true);}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return ray(a);}
    @Override public Boolean observedControl(LivingEntity t){return t.hasEffect(interference());}
    private static LivingEntity ray(LivingEntity a){return ObjectSelectionHelper.getTargetingEntity(a,NATIVE_RANGE,false,true);}
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,Runnable nativeRelease){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!qualified(a,t,i,true)||ray(a)!=t)return false;
        var f=new Frame(a,t,i);
        ACTIVE.set(f);
        try{nativeRelease.run();return f.landed&&t.hasEffect(interference());}
        finally{ACTIVE.remove();}
    }
    public static boolean scoped(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a;}
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier n){
        var f=ACTIVE.get();if(f==null||f.a!=a)return n.getAsBoolean();
        if(f.offered||f.i!=i||mode!=0||!qualified(f.a,f.t,i,true)||ray(a)!=f.t)return true;
        f.offered=true;
        f.paid=!n.getAsBoolean();
        if(f.paid)ATTEMPTS.put(f.a,a.level().getGameTime()+RETRY);
        return !f.paid;
    }
    public static LivingEntity select(LivingEntity a,LivingEntity actual){
        var f=ACTIVE.get();if(f==null||f.a!=a)return actual;
        return f.paid&&actual==f.t&&qualified(f.a,f.t,f.i,false)?actual:null;
    }
    public static boolean damage(LivingEntity a,LivingEntity t,DamageSource src,float amount,BooleanSupplier n){
        var f=ACTIVE.get();if(f==null||f.a!=a)return n.getAsBoolean();
        if(!f.paid||f.struck||t!=f.t||src.getEntity()!=a||amount!=50||!statusesClear(f.t)
            ||!qualified(f.a,f.t,f.i,false)||ray(a)!=t)return false;
        f.struck=true;
        f.landed=n.getAsBoolean();
        return f.landed;
    }
    public static boolean effect(LivingEntity a,LivingEntity t,MobEffectInstance e,BooleanSupplier n){
        var f=ACTIVE.get();if(f==null||f.a!=a)return n.getAsBoolean();
        if(!f.landed||f.stale||t!=f.t||!qualified(f.a,f.t,f.i,false)||e.getDuration()!=1200)return false;
        var effect=e.getEffect();int branch=effect.equals(interference())?1:effect.equals(burden())?2:effect.equals(fragility())?4:0;
        if(branch==0||(f.statusAttempts&branch)!=0||t.hasEffect(effect))return false;
        f.statusAttempts|=branch;
        var accepted=n.getAsBoolean();
        if(!qualified(f.a,f.t,f.i,false))f.stale=true;
        return accepted;
    }
}
