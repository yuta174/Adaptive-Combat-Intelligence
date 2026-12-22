package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.skill.MagicElementalTransformSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** The native ordered spirit list is authoritative. ACI cannot create a spirit or synthesize a union. */
public enum ScopedSpiritUnion implements AciApi.Adapter {
    FLAME(Element.FLAME), WATER(Element.WATER), EARTH(Element.EARTH), WIND(Element.WIND),
    LIGHT(Element.LIGHT), DARKNESS(Element.DARKNESS), SPACE(Element.SPACE);
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.extra.FusionSkill";
    public static final String EFFECT="com.github.hvnbael.trnightmare.effect.SpiritUnionEffect";
    public interface InputHook {}
    public interface EffectHook {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:fusion");
    private static final String OWNER="tensura_aci_union_owner",FOE="tensura_aci_union_foe";
    private static final List<AciApi.Adapter> INPUTS=List.of(values());
    private final Element element;
    ScopedSpiritUnion(Element element){this.element=element;}
    private static boolean enabled(){
        return Settings.scopedSpiritUnion&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    // Resolve optional types only after the profile, class and mixin gates.
    private static final class Provider {
        static boolean ready(){
            return EffectHook.class.isAssignableFrom(com.github.hvnbael.trnightmare.effect.SpiritUnionEffect.class);
        }
        static boolean owns(Mob a,ScopedSpiritUnion r,ManasSkillInstance i){
            return com.github.hvnbael.trnightmare.ability.skill.extra.FusionSkill.getUnionElement(r.mode())==r.element
                &&com.github.hvnbael.trnightmare.ability.skill.extra.FusionSkill.hasSpiritLord(a,r.element)
                &&((com.github.hvnbael.trnightmare.ability.skill.extra.FusionSkill)i.getSkill()).nextMode(a,i,r.mode()-1,false)==r.mode();
        }
        static MobEffectInstance current(LivingEntity a){
            return a.getEffect(com.github.hvnbael.trnightmare.effect.SpiritUnionEffect.holder());
        }
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.scopedSpiritUnion&&i!=null&&ID.equals(i.getSkillId())&&TYPE.equals(i.getSkill().getClass().getName())
            &&i.getSkill() instanceof InputHook&&enabled()&&i.getModes()==7&&Provider.ready();
    }
    static List<AciApi.Adapter> inputs(){return INPUTS;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!matches(i))return false;
        for(var r:values())if(r.ready(a,i))return true;
        return false;
    }
    private static boolean duel(Mob a,Mob t,ManasSkillInstance i){
        if(a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||!matches(i)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.isBaby()||t.isBaby()||a.isVehicle()||t.isVehicle()||a.isPassenger()||t.isPassenger()
            ||a.isSleeping()||a.isInvulnerable()||t.isInvulnerable()||w.getNearestPlayer(a,64)!=null
            ||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private boolean ready(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!duel(a,t,i)||!a.getActiveEffects().isEmpty()
            ||a.getHealth()<=0||a.getHealth()>.7F*a.getMaxHealth()||!a.onGround()||a.isInLiquid()
            ||a.isUsingItem()||a.isShiftKeyDown()||!Combat.ordinaryMovementMob(a)
            ||!Provider.owns(a,this,i)||!i.canActivateSkill(a,mode()))return false;
        var skill=(io.github.manasmods.tensura.ability.TensuraSkill)i.getSkill();
        var cfg=MagicElementalTransformSkill.CONFIG;
        if(cfg.magiculeCost!=10000D||cfg.transformationDuration!=3600||cfg.transformationDurationMastered!=7200
            ||cfg.cooldown!=600||skill.getMagiculeCost(a,i,mode())!=10000D||skill.getAuraCost(a,i,mode())!=0D)return false;
        for(int m=0;m<7;m++)if(i.onCoolDown(m))return false;
        var ep=TensuraStorages.getExistenceFrom(a);var bar=TensuraStorages.getAbilityFrom(a);
        return bar!=null&&ep!=null&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=10000
            &&Double.isFinite(ep.getAura())&&ep.getAura()>=0;
    }
    private record Union(WeakReference<MobEffectInstance> carrier,WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,
                         ScopedSpiritUnion mode){}
    private static final WeakHashMap<Mob,Union> ACTIVE=new WeakHashMap<>();
    private static final ThreadLocal<Press> LIVE=new ThreadLocal<>();
    private static final class Press {
        final Mob actor,foe;
        final ManasSkillInstance skill;
        final ScopedSpiritUnion route;
        final NativeSlot slot;
        final AbilitySlot placed;
        final IExistence ep;
        final double mp,ap;
        boolean entered,attempted,paid,offered,installed;
        Press(Mob a,Mob t,ManasSkillInstance i,ScopedSpiritUnion r,NativeSlot s,AbilitySlot placed){
            actor=a;foe=t;skill=i;route=r;slot=s;this.placed=placed;
            ep=TensuraStorages.getExistenceFrom(a);mp=ep.getMagicule();ap=ep.getAura();
        }
        boolean owns(){
            var bar=TensuraStorages.getAbilityFrom(actor);
            if(bar==null||bar.getActivePreset()!=slot.preset()||!duel(actor,foe,skill)
                ||!Provider.owns(actor,route,skill)||ep!=TensuraStorages.getExistenceFrom(actor))return false;
            var list=bar.getAbilitySlots(slot.preset());
            return slot.index()<list.size()&&list.get(slot.index())==placed&&ScopedActionSlotMask.stillPrivate(placed)
                &&bar.isAbilityInActivePreset(slot.index(),skill.getSkill(),route.mode());
        }
        boolean before(){return owns()&&route.ready(actor,skill)&&ep.getMagicule()==mp&&ep.getAura()==ap;}
    }
    boolean press(Mob a,LivingEntity original,ManasSkillInstance i,NativeSlot slot,BooleanSupplier stock){
        if(LIVE.get()!=null||!slot.temporary()||!(original instanceof Mob t)||a.getTarget()!=t||!ready(a,i))return false;
        var bar=TensuraStorages.getAbilityFrom(a);
        var list=bar.getAbilitySlots(slot.preset());
        var placed=list.get(slot.index());
        if(list.stream().anyMatch(s->s!=null&&s!=placed&&s.getSkill()==i.getSkill()))return false;
        var f=new Press(a,t,i,this,slot,placed);
        LIVE.set(f);
        try{return f.before()&&stock.getAsBoolean()&&f.installed;}
        finally{LIVE.remove();}
    }
    public static void enter(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=LIVE.get();
        if(f==null||f.actor!=a){stock.run();return;}
        if(f.entered||i!=f.skill||key!=f.slot.index()||mode!=f.route.mode()||!f.before())return;
        f.entered=true;
        stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(!f.entered||f.attempted||i!=f.skill||mode!=f.route.mode()||!f.before())return true;
        f.attempted=true;
        if(stock.getAsBoolean())return true;
        f.paid=f.owns()&&f.ep.getMagicule()==f.mp-10000D&&f.ep.getAura()==f.ap;
        return !f.paid;
    }
    public static boolean offer(LivingEntity a,MobEffectInstance effect,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(!f.paid||f.offered||!f.owns()||!a.getActiveEffects().isEmpty()
            ||!EFFECT.equals(effect.getEffect().value().getClass().getName())
            ||effect.getDuration()!=(f.skill.isMastered(a)?7200:3600)
            ||!f.skill.onCoolDown(f.route.mode()))return false;
        var tag=((TensuraMobEffectInstance)(Object)effect).tensura$getOrCreateTag();
        if(!tag.contains("elemental")||tag.getInt("elemental")!=f.route.element.getId())return false;
        f.offered=true;
        tag.putUUID(OWNER,a.getUUID());tag.putUUID(FOE,f.foe.getUUID());
        ACTIVE.put(f.actor,new Union(new WeakReference<>(effect),new WeakReference<>(f.foe),new WeakReference<>(f.skill),f.route));
        f.installed=stock.getAsBoolean()&&Provider.current(a)==effect;
        return f.installed;
    }
    public static boolean offensive(LivingEntity a,LivingEntity target,DamageSource damage,BooleanSupplier stock){
        if(!(a instanceof Mob actor)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return stock.getAsBoolean();
        var effect=Provider.current(a);
        if(effect==null)return stock.getAsBoolean();
        var data=(TensuraMobEffectInstance)(Object)effect;
        if(!data.tensura$hasTag()||!data.tensura$getTag().hasUUID(OWNER))return stock.getAsBoolean();
        var tag=data.tensura$getTag();var u=ACTIVE.get(actor);
        if(u==null||u.carrier.get()!=effect||u.foe.get()!=target||!(target instanceof Mob foe)
            ||!tag.getUUID(OWNER).equals(a.getUUID())||!tag.hasUUID(FOE)||!tag.getUUID(FOE).equals(foe.getUUID())
            ||tag.getInt("elemental")!=u.mode.element.getId()||!damage.is(DamageTypes.MOB_ATTACK)
            ||damage.getEntity()!=a||damage.getDirectEntity()!=a||!actor.isWithinMeleeAttackRange(foe))return true;
        var i=u.skill.get();
        if(i==null||!duel(actor,foe,i)||!Provider.owns(actor,u.mode,i))return true;
        return stock.getAsBoolean();
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return ordinal();}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public double priority(){return 86;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){return target==a&&ready(a,i);}
}
