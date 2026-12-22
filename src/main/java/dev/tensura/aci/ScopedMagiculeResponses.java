package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Lend an empty slot just for a provider's own predicate. Neither callback is dispatched here. */
public final class ScopedMagiculeResponses {
    private ScopedMagiculeResponses(){}
    private enum Route {
        FEED("tensura:gourmand","io.github.manasmods.tensura.ability.skill.unique.GourmandSkill",1,null),
        TOUCH("tensura:usurper","io.github.manasmods.tensura.ability.skill.unique.UsurperSkill",3,null),
        SOTHOTH("trnightmare:yog_sothoth","com.github.hvnbael.trnightmare.ability.skill.ultimate.YogSothothSkill",8,"YogSothothLastSeizeTick"),
        SOTOHORT("trnightmare:yog-sotohort","com.github.hvnbael.trnightmare.ability.skill.ultimate.YogSotohortSkill",5,"YogSotohortLastSeizeTick"),
        LOYAL("mysticism:subjugator","io.github.Memoires.mysticism.ability.skill.unique.SubjugatorSkill",6,null),
        LUCK("mysticism:gatekeeper","io.github.Memoires.mysticism.ability.skill.unique.GatekeeperSkill",3,null),
        RECOVERY("mysticism:dreamer","io.github.Memoires.mysticism.ability.skill.unique.DreamerSkill",3,null);
        final ResourceLocation id;
        final String type,seizeTag;
        final int modes;
        Route(String id,String type,int modes,String seizeTag){this.modes=modes;this.seizeTag=seizeTag;this.id=ResourceLocation.parse(id);this.type=type;}
    }
    private static final class Mystic {
        static final boolean EXACT=installed();
        private static boolean installed(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
        static boolean noGates(Mob a){
            return a.level().getEntitiesOfClass(io.github.Memoires.mysticism.entity.skill.GateEntity.class,
                a.getBoundingBox().inflate(40)).isEmpty();
        }
        static boolean rates(){
            var c=ConfigRegistry.getConfig(io.github.Memoires.mysticism.config.ability.skill.UniqueMysticismSkillConfig.class);
            return c!=null&&c.Dreamer!=null&&c.Dreamer.magiculeRecovery==.5&&c.Dreamer.magiculeRecoveryMastered==1;
        }
    }
    // A real subordinate is required. Never create, take over or change a command relation.
    public interface LoyaltyWoven {}
    private record LoyaltyOffer(Offer source,java.lang.ref.WeakReference<Mob> beneficiary){}
    private static final WeakHashMap<Mob,LoyaltyOffer> LOYALTY=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> LAST_LOYALTY=new WeakHashMap<>();
    private static final class LoyaltyProvider {
        static Mob recipient(ManasSkillInstance i,Mob a,Zombie t,ServerLevel w){
            var c=io.github.Memoires.mysticism.ability.skill.unique.SubjugatorSkill.CONFIG;
            if(c==null||c.loyaltyRange!=8D||c.loyaltyRangeMastery!=16D||c.loyaltyPointGain!=2||
                c.loyaltyPointGainMastery!=4||c.loyaltyResistance!=1||c.loyaltyResistanceMastered!=2||
                c.maximumTotalLoyaltyPoints!=50000||c.unbreakableDefenseStep!=2000||c.unbreakableDefenseGain!=.02)return null;
            var box=a.getBoundingBox().inflate(i.isMastered(a)?c.loyaltyRangeMastery:c.loyaltyRange);
            var recipients=w.getEntitiesOfClass(LivingEntity.class,box,
                x->io.github.manasmods.tensura.util.SubordinateHelper.isSubordinate(a,x));
            if(recipients.size()!=1||!(recipients.get(0) instanceof Mob b)||b.getClass()!=GoblinEntity.class||
                !b.isAlive()||b.isBaby()||b.isNoAi()||b.isInvulnerable()||b.isPassenger()||b.isVehicle()||
                b.isRemoved()||w.getEntity(b.getUUID())!=b||b.level()!=w||b.getTarget()!=t||
                b.isAlliedTo(t)||t.isAlliedTo(b)||!b.canAttack(t)||!a.hasLineOfSight(b)||
                !a.getUUID().equals(Combat.owner(b))||StockCastOwnership.blocksAci(b)||SerpentLance.summoned(b)||
                NativeOrigins.changing(b)||b.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE))return null;
            var ep=TensuraStorages.getExistenceFrom(b);
            if(ep==null||ep.getTemporaryOwner()!=null||!a.getUUID().equals(ep.getPermanentOwner()))return null;
            var n=i.getTag();
            if(n!=null&&n.contains("LoyaltyMap")){
                if(!n.contains("LoyaltyMap",10))return null;
                var map=n.getCompound("LoyaltyMap");String key=b.getStringUUID();
                if(map.contains(key)&&!map.contains(key,3)||map.getInt(key)<0||map.getInt(key)>Integer.MAX_VALUE-4)return null;
            }
            return b;
        }
    }
    // Lend only for Manas' own canTick query. No direct onTick invocation or repeated effect refresh.
    private static boolean loyaltyOffer(ManasSkillInstance i,Mob a,BooleanSupplier stock){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!(a.getTarget() instanceof Zombie t)
            ||t.getClass()!=Zombie.class||CHECK.get()!=null)return stock.getAsBoolean();
        long now=w.getGameTime();
        var last=LAST_LOYALTY.get(a);
        if(last!=null&&(now<last||now-last<100))return stock.getAsBoolean();
        CHECK.set(i);
        try{
            if(!legal(Route.LOYAL,i,a,t,w))return stock.getAsBoolean();
            var b=LoyaltyProvider.recipient(i,a,t,w);
            if(b==null)return stock.getAsBoolean();
            var slot=NativeSlot.choose(a,i,0,true);
            if(slot==null||!slot.temporary())return stock.getAsBoolean();
            boolean[] entered={false};
            boolean pass=slot.perform(a,i,0,()->{entered[0]=true;return stock.getAsBoolean();});
            if(!entered[0])return stock.getAsBoolean();
            if(!pass||!legal(Route.LOYAL,i,a,t,w)||LoyaltyProvider.recipient(i,a,t,w)!=b)return false;
            LAST_LOYALTY.put(a,now);
            LOYALTY.put(a,new LoyaltyOffer(new Offer(now,new java.lang.ref.WeakReference<>(i),
                new java.lang.ref.WeakReference<>(t)),new java.lang.ref.WeakReference<>(b)));
            return true;
        }finally{CHECK.remove();}
    }
    // A tick event may have changed the owner, caster, skill, combat target or native recipient set.
    public static void loyaltyTick(ManasSkillInstance i,LivingEntity actor,Runnable stock){
        if(!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()){
            stock.run();return;
        }
        var offer=LOYALTY.get(a);
        if(offer==null||offer.source().skill().get()!=i){stock.run();return;}
        LOYALTY.remove(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        if(bar!=null&&bar.isAbilityInActivePreset(i.getSkill())){stock.run();return;}
        var t=offer.source().foe().get();var b=offer.beneficiary().get();
        if(t!=null&&b!=null&&offer.source().tick()==w.getGameTime()&&CHECK.get()==null&&
            legal(Route.LOYAL,i,a,t,w)&&LoyaltyProvider.recipient(i,a,t,w)==b)stock.run();
    }
    private static final class Seize {
        static boolean rates(){
            var cfg=ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig.class);
            return cfg!=null&&cfg.YogSothoth!=null&&cfg.YogSothoth.seizeMpFraction==.015;
        }
    }
    private static final ThreadLocal<ManasSkillInstance> CHECK=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> CONTACT=new WeakHashMap<>(),RECOVER=new WeakHashMap<>();

    public static boolean touch(ManasSkillInstance i,LivingEntity actor,LivingEntity target,DamageSource d,
                                Float hit,BooleanSupplier stock){
        if((!Settings.scopedGourmandTouch&&!Settings.scopedUsurperTouch&&!Settings.scopedSeizeTouch)||i==null||!(actor instanceof Mob a)||target==null||a.getTarget()!=target||
            hit==null||!Float.isFinite(hit)||hit<=0||!(d instanceof TensuraDamageSource td)||
            d.getEntity()!=actor||d.getDirectEntity()!=actor||!d.is(DamageTypes.MOB_ATTACK)||
            td.tensura$getAbilityInstance()!=null||!TensuraDamageHelper.isPhysicalAttack(d)||
            !a.isWithinMeleeAttackRange(target))return stock.getAsBoolean();
        var id=i.getSkillId();
        if(Settings.scopedGourmandTouch&&Route.FEED.id.equals(id))return equipped(Route.FEED,i,a,target,stock);
        if(Settings.scopedUsurperTouch&&Route.TOUCH.id.equals(id))return equipped(Route.TOUCH,i,a,target,stock);
        if(Settings.scopedSeizeTouch){
            if(Route.SOTHOTH.id.equals(id))return equipped(Route.SOTHOTH,i,a,target,stock);
            if(Route.SOTOHORT.id.equals(id))return equipped(Route.SOTOHORT,i,a,target,stock);
        }
        return stock.getAsBoolean();
    }
    public static boolean tracksRecovery(ManasSkillInstance i,LivingEntity a){
        if(Settings.scopedSubjugatorLoyalty&&i!=null&&a instanceof Mob&&Route.LOYAL.id.equals(i.getSkillId()))return true;
        return (Settings.scopedDreamerRecovery||Settings.scopedGatekeeperLuck)&&i!=null&&
            (a instanceof GoblinEntity||Settings.scopedFieldResponses&&a instanceof Mob m&&VerifiedLanes.fieldResponseBody(m))&&
            (Settings.scopedDreamerRecovery&&Route.RECOVERY.id.equals(i.getSkillId())||
             Settings.scopedGatekeeperLuck&&Route.LUCK.id.equals(i.getSkillId()));
    }
    public static boolean recovery(ManasSkillInstance i,LivingEntity actor,BooleanSupplier stock){
        if(Settings.scopedSubjugatorLoyalty&&i!=null&&actor instanceof Mob a&&Route.LOYAL.id.equals(i.getSkillId()))
            return loyaltyOffer(i,a,stock);
        if(Settings.scopedGatekeeperLuck&&actor instanceof Mob a&&i!=null&&Route.LUCK.id.equals(i.getSkillId()))
            return equipped(Route.LUCK,i,a,a.getTarget(),stock);
        if(!Settings.scopedDreamerRecovery||i==null||!Route.RECOVERY.id.equals(i.getSkillId())||
            !(actor instanceof Mob a))return stock.getAsBoolean();
        return equipped(Route.RECOVERY,i,a,a.getTarget(),stock);
    }
    public interface GateWoven {}
    private record Offer(long tick,java.lang.ref.WeakReference<ManasSkillInstance> skill,java.lang.ref.WeakReference<Zombie> foe){}
    private static final WeakHashMap<Mob,Offer> PENDING=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> LUCK=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> LUCK_TICK=new ThreadLocal<>();
    public static void gateTick(ManasSkillInstance i,LivingEntity actor,Runnable stock){
        if(!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||i==null||!Route.LUCK.id.equals(i.getSkillId())){stock.run();return;}
        var offer=PENDING.remove(a);
        if(offer==null||offer.tick()!=w.getGameTime()||offer.skill().get()!=i){stock.run();return;}
        var bar=TensuraStorages.getAbilityFrom(a);
        if(bar!=null&&bar.isAbilityInActivePreset(i.getSkill())){stock.run();return;}
        var t=offer.foe().get();
        if(t==null||LUCK_TICK.get()!=null||!legal(Route.LUCK,i,a,t,w))return;
        LUCK_TICK.set(i);
        try{stock.run();}finally{LUCK_TICK.remove();}
    }
    public static boolean allowGateCleanup(ManasSkillInstance i,LivingEntity a){
        // Do not discard gates that arrived via a reentrant effect callback.
        return i==null||LUCK_TICK.get()!=i||a instanceof Mob m&&Mystic.noGates(m);
    }
    private static boolean needed(Route r,ManasSkillInstance i,Mob a,Zombie t){
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null)return false;
        double mp=ep.getMagicule(),max=EnergyHelper.getMaxMagicule(a);
        if(!Double.isFinite(mp)||!Double.isFinite(max)||mp<0||mp>=max)return false;
        if(r==Route.RECOVERY)return mp<=max*.4&&Mystic.EXACT&&Mystic.rates();
        var donor=TensuraStorages.getExistenceFrom(t);
        if(donor==null||!Double.isFinite(donor.getMagicule())||donor.getMagicule()<=0)return false;
        if(r.seizeTag!=null){
            // Both providers test this tag but only write it inside their Player feedback branch.
            // Respect existing data. Our extra mob throttle limits offers even when the roll misses.
            var tag=i.getTag();
            long last=tag==null?0:tag.getLong(r.seizeTag),now=a.level().getGameTime();
            return a.tickCount>=10&&last>=0&&now>=last&&now-last>=10&&(r!=Route.SOTHOTH||Seize.rates());
        }
        return drainRates(r==Route.FEED);
    }
    static boolean drainRates(boolean feed){
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class);
        if(feed)return cfg!=null&&cfg.Gourmand!=null&&cfg.Gourmand.epStealPercentage==.01&&
            cfg.Gourmand.epStealChance==50&&cfg.Gourmand.epStealChanceMastered==75;
        return cfg!=null&&cfg.Usurper!=null&&cfg.Usurper.epDrain==.01;
    }
    private static boolean legal(Route r,ManasSkillInstance i,Mob a,Zombie t,ServerLevel w){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            !VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches()||
            (a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldResponseFighter(a,t))||
            a.level()!=w||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            a.isBaby()||t.isBaby()||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||a.isInvulnerable()||t.isInvulnerable()||
            a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>100||!a.hasLineOfSight(t)||
            w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||SpellcraftPriority.blocks(a)||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||
            ScopedNightmareSlotReactions.occupied()||!(i.getSkill() instanceof Skill skill)||
            !r.id.equals(i.getSkillId())||!r.type.equals(skill.getClass().getName())||i.getModes()!=r.modes||
            i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.shouldRemove()||i.isToggled()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        for(int m=0;m<i.getModes();m++)if(i.onCoolDown(m))return false;
        var book=SkillAPI.getSkillsFrom(a);var bar=TensuraStorages.getAbilityFrom(a);
        if(book==null)return false;
        if(r==Route.LOYAL)return Settings.scopedSubjugatorLoyalty&&Mystic.EXACT&&skill instanceof LoyaltyWoven&&
            !Combat.insideNativeInput()&&!StockCastOwnership.blocksAci(t)&&
            book.getOwner()==a&&book.getSkill(r.id).orElse(null)==i&&book.getHeldSkills().isEmpty()&&
            book.getLearnedSkills().size()<=128&&book.getLearnedSkills().stream().noneMatch(s->s.isToggled())&&
            bar!=null&&!bar.isAbilityInActivePreset(skill)&&
            w.players().stream().noneMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096);
        if(r==Route.LUCK)return Settings.scopedGatekeeperLuck&&Mystic.EXACT&&skill instanceof GateWoven&&
            !Settings.scopedGoldenRule&&!a.hasEffect(net.minecraft.world.effect.MobEffects.LUCK)&&
            (i.getTag()==null||!i.getTag().getBoolean("GateActive")&&!i.getTag().contains("GateSubMode"))&&
            book.getOwner()==a&&book.getSkill(r.id).orElse(null)==i&&book.getHeldSkills().isEmpty()&&
            book.getLearnedSkills().size()<=128&&book.getLearnedSkills().stream().noneMatch(s->s.isToggled())&&
            bar!=null&&!bar.isAbilityInActivePreset(skill)&&Mystic.noGates(a);
        if(r!=Route.RECOVERY)for(var sibling:Route.values())
            if(sibling!=Route.LOYAL&&sibling!=Route.FEED&&sibling!=r&&sibling!=Route.LUCK&&sibling!=Route.RECOVERY&&book.getSkill(sibling.id).isPresent())return false;
        return book.getOwner()==a&&book.getSkill(r.id).orElse(null)==i&&book.getHeldSkills().isEmpty()&&
            book.getLearnedSkills().size()<=128&&book.getLearnedSkills().stream().noneMatch(s->s.isToggled())&&
            bar!=null&&!bar.isAbilityInActivePreset(skill)&&needed(r,i,a,t);
    }
    private static boolean equipped(Route r,ManasSkillInstance i,Mob a,LivingEntity target,BooleanSupplier stock){
        if(i==null||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldResponseBody(a))||!(target instanceof Zombie t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return stock.getAsBoolean();
        var outer=CHECK.get();
        if(outer!=null)return outer!=i&&stock.getAsBoolean();
        CHECK.set(i);
        try{
            var offers=r==Route.LUCK?LUCK:r==Route.RECOVERY?RECOVER:CONTACT;
            Long previous=offers.get(a);
            long now=w.getGameTime();
            if(previous!=null&&(now<previous||now-previous<(r.seizeTag==null?1:10)))return stock.getAsBoolean();
            if(!legal(r,i,a,t,w))return stock.getAsBoolean();
            var slot=NativeSlot.choose(a,i,0,true);
            if(slot==null||!slot.temporary())return stock.getAsBoolean();
            boolean[] entered={false};
            boolean accepted=slot.perform(a,i,0,()->{
                entered[0]=true;
                return stock.getAsBoolean();
            });
            if(!entered[0])return stock.getAsBoolean();
            // No slot is visible to drainEnergy, the Manas pre-tick event or Dreamer's recovery.
            if(!accepted||!legal(r,i,a,t,w))return false;
            if(r==Route.LUCK)PENDING.put(a,new Offer(now,new java.lang.ref.WeakReference<>(i),new java.lang.ref.WeakReference<>(t)));
            offers.put(a,now);
            return true;
        }finally{CHECK.remove();}
    }
}
