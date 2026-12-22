package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/** A borrowed native press, conditional on real progress belonging to this exact instance. */
public enum ScopedEarnedPress implements AciApi.Adapter {
    FORWARD("mysticism:provider","io.github.Memoires.mysticism.ability.skill.unique.ProviderSkill",1,2),
    VIDAR("trnightmare:vidar","com.github.hvnbael.trnightmare.ability.skill.ultimate.vidar.VidarSkill",0,6),
    ODDS("trnightmare:reprisal","com.github.hvnbael.trnightmare.ability.skill.unique.ReprisalSkill",0,3);

    public interface Woven {}
    private final ResourceLocation id;
    private final String type;
    private final int mode, modes;
    ScopedEarnedPress(String name,String type,int mode,int modes){
        this.id=ResourceLocation.parse(name);
        this.type=type;
        this.mode=mode;
        this.modes=modes;
    }
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Attempt> CURRENT=new ThreadLocal<>();
    private static final class Attempt {
        final ScopedEarnedPress route;
        final Mob actor;
        final LivingEntity foe;
        final ManasSkillInstance learned;
        final int key;
        boolean checking, entered;
        Attempt(ScopedEarnedPress r,Mob a,LivingEntity t,ManasSkillInstance i,int key){
            route=r; actor=a; foe=t; learned=i; this.key=key;
        }
    }

    static ScopedEarnedPress adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            (!Settings.scopedPayForward&&!Settings.scopedAgainstOdds&&!Settings.scopedOvercomeOdds)||i==null||!(i.getSkill() instanceof Woven))return null;
        var r=Settings.scopedPayForward&&FORWARD.id.equals(i.getSkillId())?FORWARD:
            Settings.scopedOvercomeOdds&&VIDAR.id.equals(i.getSkillId())?VIDAR:
            Settings.scopedAgainstOdds&&ODDS.id.equals(i.getSkillId())?ODDS:null;
        return r!=null&&r.type.equals(i.getSkill().getClass().getName())&&i.getModes()==r.modes&&
            VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()?r:null;
    }

    /** Keep optional types out of the dispatch surface. Never issue an energy probe that debits. */
    private static final class Forward {
        static net.minecraft.world.effect.MobEffectInstance effect(Mob a){
            return a.getEffect(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
                io.github.Memoires.mysticism.registry.effects.MysticismMobEffects.PAY_IT_FORWARD));
        }
        static boolean ready(Mob a,ManasSkillInstance i,Skill k,double mp){
            var tag=i.getTag();
            if(tag==null||tag.contains("ProviderHaloId")||tag.contains("ProviderHaloDim")||
                !tag.contains("Contributions",Tag.TAG_INT)||tag.getInt("Contributions")<1000||
                tag.getInt("Contributions")>=1100||effect(a)!=null)return false;
            var root=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(
                io.github.Memoires.mysticism.config.ability.skill.UniqueMysticismSkillConfig.class);
            if(root==null||root.Provider==null)return false;
            var cfg=root.Provider;
            if(cfg.contributionsTier1!=1000||cfg.contributionsTier2!=2500||cfg.contributionsTier3!=5000||
                cfg.contributionsTier4<=1099||cfg.contributionsTier5<=1099||
                cfg.payItForwardCooldown!=300||cfg.payItForwardCooldownMastered!=300||
                cfg.payItForwardCost!=1500||cfg.payItForwardCostTicking!=750||k.getMagiculeCost(a,i,1)!=750)return false;
            // 200 ticks at this contribution band. This is an admission floor, never a reservation or debit.
            double max=EnergyHelper.getMaxMagicule(a);
            return Double.isFinite(max)&&max>0&&mp>=9000+Math.max(1,max*.1);
        }
    }

    private static final class Odds {
        static final ResourceLocation BONUS=ResourceLocation.parse("trnightmare:against_all_odds_damage");
        static final ResourceLocation OVERCOME=ResourceLocation.parse("trnightmare:overcome_odds_damage");
        static boolean ready(ScopedEarnedPress r,Mob a,LivingEntity t,ManasSkillInstance i,Skill k){
            var tag=i.getTag();
            var attack=a.getAttribute(Attributes.ATTACK_DAMAGE);
            if(attack==null||attack.getModifier(BONUS)!=null||attack.getModifier(OVERCOME)!=null||k.getMagiculeCost(a,i,0)!=0||tag==null||
                tag.getLong("ReprisalOddsUntil")!=0||tag.getLong("ReprisalOpusUntil")!=0||
                !tag.contains("ReprisalRivals",Tag.TAG_COMPOUND))return false;
            var rivals=tag.getCompound("ReprisalRivals");
            var key=t.getUUID().toString();
            if(!rivals.contains(key,Tag.TAG_COMPOUND)||!rivals.getCompound(key).contains("marks",Tag.TAG_INT))return false;
            if(r==VIDAR){
                if(tag.getLong("VidarPerfectUntil")!=0)return false;
                var v=com.github.hvnbael.trnightmare.ability.skill.ultimate.vidar.VidarSkill.cfg();
                return v!=null&&v.oddsRange==30&&v.oddsMarks==3&&v.oddsDurationSeconds==60&&
                    v.oddsCooldownSeconds==120&&v.oddsDamagePerMark==.1&&v.oddsDamageCap==3&&
                    v.oddsPerfectSeconds==30&&v.oddsPerfectSecondsMastered==40&&
                    v.oddsDodge==99&&v.oddsNegate==100&&v.oddsCrit==100&&markedAndTargeted(a,t,i);
            }
            var cfg=com.github.hvnbael.trnightmare.config.ability.skill.ReprisalConfig.get();
            if(cfg==null||cfg.oddsMarks!=3||cfg.oddsRange!=30||cfg.oddsDurationSeconds!=60||
                cfg.oddsCooldownSeconds!=120||cfg.oddsDamagePerMark!=.05||cfg.oddsDamageCap!=1||
                cfg.oddsDodgePerMark!=2.5||cfg.oddsDodgeCap!=50)return false;
            return markedAndTargeted(a,t,i);
        }
        private static boolean markedAndTargeted(Mob a,LivingEntity t,ManasSkillInstance i){
            int marks=com.github.hvnbael.trnightmare.ability.skill.unique.reprisal.ReprisalData.marks(i,t.getUUID());
            return marks>=3&&io.github.manasmods.tensura.util.ObjectSelectionHelper.getTargetingEntity(
                LivingEntity.class,a,30D,.2,false,false,false)==t;
        }
        static boolean applied(ScopedEarnedPress r,Mob a,ManasSkillInstance i){
            var attack=a.getAttribute(Attributes.ATTACK_DAMAGE);
            return i.getTag()!=null&&i.getTag().getLong("ReprisalOddsUntil")>a.level().getGameTime()&&
                (r!=VIDAR||i.getTag().getLong("VidarPerfectUntil")>a.level().getGameTime())&&
                i.onCoolDown(0)&&attack!=null&&attack.getModifier(r==VIDAR?OVERCOME:BONUS)!=null;
        }
    }

    private boolean legal(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(adapter(i)!=this||!(enemy instanceof Zombie t)||t.getClass()!=Zombie.class||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldResponseFighter(a,t))||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||
            w.getEntity(t.getUUID())!=t||w.getGameTime()<NEXT.getOrDefault(a,0L)||a.isBaby()||t.isBaby()||
            a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||a.isPassenger()||a.isVehicle()||a.hasInfiniteMaterials()||
            t.isPassenger()||t.isVehicle()||a.isInvulnerable()||t.isInvulnerable()||a.distanceToSqr(t)>100||
            !a.hasLineOfSight(t)||!Combat.ordinaryMovementMob(a)||SpellcraftPriority.blocks(a)||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)||
            i.isToggled()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||!(i.getSkill() instanceof Skill k)||
            !i.canInteractSkill(a)||k.getAuraCost(a,i,mode)!=0)return false;
        var bag=SkillAPI.getSkillsFrom(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        var ep=TensuraStorages.getExistenceFrom(a);
        var fx=TensuraStorages.getEffectFrom(a);
        if(bag==null||bag.getOwner()!=a||bag.getSkill(id).orElse(null)!=i||!bag.getHeldSkills().isEmpty()||
            bar==null||ep==null||fx==null||fx.getSeveranceAmount()!=0||
            !Double.isFinite(ep.getMagicule())||ep.getMagicule()<0||!Double.isFinite(ep.getAura())||
            bag.getLearnedSkills().size()>128||bag.getLearnedSkills().stream().anyMatch(s->s.isToggled()))return false;
        if(this!=FORWARD&&bag.getSkill(this==VIDAR?ODDS.id:VIDAR.id).isPresent())return false;
        for(int m=0;m<modes;m++)if(i.onCoolDown(m))return false;
        int slots=0;
        for(var s:bar.getAbilitySlots(bar.getActivePreset()))
            if(s.getSkill()==k&&(s.getMode()!=mode||++slots>1))return false;
        return i.canActivateSkill(a,mode)&&(this==FORWARD?Forward.ready(a,i,k,ep.getMagicule()):Odds.ready(this,a,t,i,k));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&r.legal(a,a.getTarget(),i);
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return mode;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return 57;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeCost){
        return this==FORWARD?9000:nativeCost;
    }
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&legal(a,a.getTarget(),i);}
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(CURRENT.get()!=null||a.getTarget()!=t||!legal(a,t,i))return false;
        var f=new Attempt(this,a,t,i,key);
        CURRENT.set(f);
        try{
            if(!nativePress.getAsBoolean()||!f.entered)return false;
            if(this!=FORWARD)return Odds.applied(this,a,i);
            var effect=Forward.effect(a);
            return effect!=null&&effect.getAmplifier()==0&&effect.getDuration()>0;
        }finally{
            CURRENT.remove();
            if(f.entered)NEXT.put(a,a.level().getGameTime()+40);
        }
    }
    public static boolean enter(ScopedEarnedPress route,LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=CURRENT.get();
        if(f==null||a!=f.actor)return true;
        if(f.checking||f.entered||route!=f.route||i!=f.learned||mode!=route.mode||key!=f.key)return false;
        f.checking=true;
        var bar=TensuraStorages.getAbilityFrom(a);
        if(bar==null||!bar.isAbilityInActivePreset(key,i.getSkill(),mode)||!route.legal(f.actor,f.foe,i))return false;
        f.entered=true;
        return true;
    }
}

