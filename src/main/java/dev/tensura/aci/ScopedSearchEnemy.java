package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.aspectual.misc.SearchEnemyMagic;
import io.github.manasmods.tensura.effect.ability.EnemySearchEffect;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;

/** Native radius buff only. Never acquire, highlight, expose or replace a combat target. */
enum ScopedSearchEnemy implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:search_enemy");
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final int CHANT=40, LIFE=2400;
    private static final double MP=100D, BONUS=(double).1F;

    static boolean shape(ManasSkillInstance i){
        if(!Settings.scopedSearchEnemy||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||!ID.equals(i.getSkillId())||i.getModes()!=2||i.getSkill()==null
            ||i.getSkill().getClass()!=SearchEnemyMagic.class||!VerifiedLanes.pinnedCore()
            ||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())return false;
        var c=SearchEnemyMagic.CONFIG;
        return c!=null&&c.castTime==CHANT&&c.magiculeCost==MP&&c.searchDuration==LIFE;
    }

    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!shape(i)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||StockCastOwnership.blocksAci(t)
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!w.players().isEmpty()
            ||a.isBaby()||t.isBaby()||a.isInvulnerable()||t.isInvulnerable()||a.isVehicle()||t.isVehicle()
            ||a.isPassenger()||t.isPassenger()||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||a.hasInfiniteMaterials()||SpellcraftPriority.blocks(a)||Combat.operatorDisabled(a)
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
            ||w.getGameTime()<NEXT.getOrDefault(a,0L)||a.distanceToSqr(t)<16D||a.distanceToSqr(t)>144D
            ||(!t.isInvisible()&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT)))
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.ENEMY_SEARCH)))return false;
        // An existing search must never turn mode 0 into the native deactivation press.
        var radius=a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS);
        if(radius==null||radius.getModifier(EnemySearchEffect.ENEMY_SEARCH)!=null
            ||!Double.isFinite(radius.getValue())||radius.getValue()<0||radius.getValue()>=a.distanceTo(t)
            ||!(radius.getAttribute().value().sanitizeValue(radius.getValue()+BONUS)>radius.getValue()))return false;
        var b=SkillAPI.getSkillsFrom(a);
        var x=TensuraStorages.getExistenceFrom(a);
        var m=(SearchEnemyMagic)i.getSkill();
        double max=EnergyHelper.getMaxMagicule(a);
        return b!=null&&b==i.getOwningStorage()&&b.getOwner()==a&&b.getSkill(ID).orElse(null)==i
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.isToggled()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&!i.isMastered(a)
            &&i.canInteractSkill(a)&&!i.onCoolDown(0)&&!i.onCoolDown(1)&&i.canActivateSkill(a,0)
            &&m.getCastingTime(i,a)==CHANT&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D
            &&x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=MP+Math.max(1D,max*.1D)&&Double.isFinite(x.getAura())&&x.getAura()>=0;
    }

    static boolean release(Mob a,LivingEntity foe,ManasSkillInstance i,Runnable original){
        if(foe==null||a.getTarget()!=foe||!candidate(a,i))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        var radius=a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS);
        double before=radius.getValue(),mp=x.getMagicule(),ap=x.getAura();
        long now=a.level().getGameTime();
        // Manas/Tensura own the release, energy debit, application and any subsequent mastery ticks.
        try{original.run();}
        finally{NEXT.put(a,now+LIFE);}
        var e=a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.ENEMY_SEARCH));
        if(e==null||e.getDuration()!=LIFE||e.getAmplifier()!=0||x!=TensuraStorages.getExistenceFrom(a)
            ||!(Math.abs(mp-x.getMagicule()-MP)<=1e-6)||ap!=x.getAura())return false;
        var source=(TensuraMobEffectInstance)(Object)e;
        var slot=source.tensura$getSourceAbility();
        var bonus=radius.getModifier(EnemySearchEffect.ENEMY_SEARCH);
        return a.getUUID().equals(source.tensura$getSource())&&slot!=null&&slot.getSkill()==i.getSkill()
            &&slot.getMode()==0&&bonus!=null&&bonus.operation()==AttributeModifier.Operation.ADD_VALUE
            &&bonus.amount()==BONUS&&radius.getValue()>before;
    }

    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public double priority(){return 36;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
}
