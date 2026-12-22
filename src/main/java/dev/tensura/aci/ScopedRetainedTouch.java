package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.subclass.ISubAbilityModeHolder;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Expose one retained slot to its own holder during one genuine vanilla melee callback.
 * The native parent, never this bridge, dispatches the child's onTouchEntity. */
public final class ScopedRetainedTouch {
    private ScopedRetainedTouch(){}
    private enum Root {
        PRIDE("tensura:pride","io.github.manasmods.tensura.ability.skill.unique.PrideSkill",1),
        LUCIFER("trnightmare:lucifer","com.github.hvnbael.trnightmare.ability.skill.ultimate.LuciferSkill",2),
        ARROGANZ("trnightmare:ultimate_arroganz","com.github.hvnbael.trnightmare.ability.skill.extra.UltimateArroganzSkill",3),
        MEMORIAL("trnightmare:secretive_manas","com.github.hvnbael.trnightmare.ability.skill.ultimate.SecretiveManasSkill",2);
        final ResourceLocation id;
        final String type;
        final int slot;
        Root(String key,String type,int slot){id=ResourceLocation.parse(key);this.type=type;this.slot=slot;}
        static Root match(ManasSkillInstance i){
            for(var r:values())if(r.id.equals(i.getSkillId())&&r.type.equals(i.getSkill().getClass().getName()))return r;
            return null;
        }
    }
    private enum Payload {
        DRAIN("usurper","unique.UsurperSkill",3),
        FEED("gourmand","unique.GourmandSkill",1),
        STUN("paralysis","common.ParalysisSkill",1),
        FIGHTER("fighter","unique.FighterSkill",1),
        MARTIAL("martial_master","unique.MartialMasterSkill",1),
        CULTIVATOR("mysticism:cultivator","io.github.Memoires.mysticism.ability.skill.unique.CultivatorSkill",1);
        boolean modifiesHit(){return this==FIGHTER||this==MARTIAL||this==CULTIVATOR;}
        final ResourceLocation id;
        final String type;
        final int modes;
        Payload(String name,String suffix,int modes){
            id=ResourceLocation.parse(name.contains(":")?name:"tensura:"+name);
            type=name.contains(":")?suffix:"io.github.manasmods.tensura.ability.skill."+suffix;
            this.modes=modes;
        }
        boolean accepts(Mob a,Zombie t,ManasSkillInstance child){
            if(!id.equals(child.getSkillId())||!type.equals(child.getSkill().getClass().getName())||
                child.getModes()!=modes||!ready(a,child,0))return false;
            if(modifiesHit()){
                if(!Settings.scopedPhysicalModifiers)return false;
                if(this==CULTIVATOR)return a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
                    &&child.getSkill() instanceof MysticHook&&Mystic.rates();
                var config=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(
                    io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class);
                if(config==null)return false;
                if(this==MARTIAL)return config.MartialMaster!=null&&config.MartialMaster.damageMultiplier==1.5F;
                return config.Fighter!=null&&config.Fighter.attackBoost==75&&config.Fighter.attackBoostMastered==150&&
                    (child.getTag()==null||!child.getTag().contains("scale"));
            }
            if(this==STUN){
                if(!Settings.touchSkills||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS)))return false;
                var p=dev.tensura.aci.mixin.ParalysisConfigAccessor.aci$config();
                return p!=null&&p.paralysisDuration==200&&p.paralysisLevel==1&&p.paralysisLevelMastered==2;
            }
            var ep=TensuraStorages.getExistenceFrom(a);
            var donor=TensuraStorages.getExistenceFrom(t);
            double max=EnergyHelper.getMaxMagicule(a);
            return ep!=null&&donor!=null&&Double.isFinite(max)&&Double.isFinite(ep.getMagicule())&&
                ep.getMagicule()>=0&&ep.getMagicule()<max&&Double.isFinite(donor.getMagicule())&&
                donor.getMagicule()>0&&ScopedMagiculeResponses.drainRates(this==FEED);
        }
    }
    public interface MysticHook {}
    private static final class Mystic {
        static boolean rates(){
            var config=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(
                io.github.Memoires.mysticism.config.ability.skill.UniqueMysticismSkillConfig.class);
            return config!=null&&config.Cultivator!=null&&config.Cultivator.attackBoost==50F&&
                config.Cultivator.attackBoostMastered==100F;
        }
    }
    private static final ResourceLocation NODENS=ResourceLocation.parse("trnightmare:nodens");
    private static final ResourceLocation SEIZE=ResourceLocation.parse("trnightmare:yog_sothoth");
    private static final ResourceLocation SEIZE_ALT=ResourceLocation.parse("trnightmare:yog-sotohort");
    private static final WeakHashMap<Mob,Long> OFFER=new WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> ACTIVE=new ThreadLocal<>();
    private record View(Root root,ManasSkillInstance child){
        int mode(){return root==null?0:root.slot;}
    }
    private static boolean sameChild(View one,View two){
        return two!=null&&one.root()==two.root()&&one.child()==two.child();
    }
    private static boolean ready(Mob a,ManasSkillInstance i,int mode){
        if(i.isToggled()||i.shouldRemove()||i.isTemporarySkill()||!Double.isFinite(i.getMastery())||
            i.getMastery()<0||!i.canInteractSkill(a)||!i.canActivateSkill(a,mode))return false;
        for(int m=0;m<i.getModes();m++)if(i.onCoolDown(m))return false;
        return true;
    }
    private static View resolve(Mob a,Zombie t,ManasSkillInstance i,Root root,boolean damage){
        // The leaf hook sees parent-owned instances too. They must stay in the actual parent callback.
        if(i.isSubInstance())return null;
        if(root==null)return damage?direct(a,t,i):null;
        if(!Settings.scopedRetainedTouch)return null;
        if(!(i.getSkill() instanceof ISubAbilityModeHolder holder)||
            i.getTag()==null||!i.getTag().contains("subSlots",Tag.TAG_LIST)||
            i.getTag().getList("subSlots",Tag.TAG_COMPOUND).size()!=1||
            i.getSubInstances().size()!=1||holder.getSubModeOffset(i)!=root.slot)return null;
        var list=ISubAbilityModeHolder.getSubSlots(i);
        if(list.size()!=1||list.get(0)==null||list.get(0).isEmpty()||list.get(0).getMode()!=0)return null;
        var key=list.get(0).getSkill();
        var child=i.getSubInstances().get(key);
        if(child==null||child==i||key==null||child.getSkill()!=key||!child.isSubInstance()||
            child.getParentSkill()!=i.getSkill()||!child.getSubInstances().isEmpty()||i.getModes()!=root.slot+1)return null;
        var book=SkillAPI.getSkillsFrom(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        if(book==null||book.getOwner()!=a||book.getSkill(root.id).orElse(null)!=i||book.getLearnedSkills().size()>128||
            !book.getHeldSkills().isEmpty()||bar==null||
            bar.isAbilityInActivePreset(i.getSkill())||bar.isAbilityInActivePreset(key)||
            book.getSkill(NODENS).isPresent()||book.getSkill(SEIZE).isPresent()||book.getSkill(SEIZE_ALT).isPresent())return null;
        for(var other:book.getLearnedSkills()){
            if(other.isToggled()||other!=i&&(other.getSkill() instanceof ISubAbilityModeHolder||
                other.getSkill()==key))return null;
        }
        for(var p:Payload.values())if(book.getSkill(p.id).isPresent())return null;
        for(var p:Payload.values())if(p.modifiesHit()==damage&&p.accepts(a,t,child)&&ready(a,i,root.slot))return new View(root,child);
        return null;
    }
    private static View direct(Mob a,Zombie t,ManasSkillInstance i){
        var bag=SkillAPI.getSkillsFrom(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        if(i.getSkillId()==null||bag==null||bar==null||bag.getOwner()!=a||bag.getSkill(i.getSkillId()).orElse(null)!=i||
            !bag.getHeldSkills().isEmpty()||bar.isAbilityInActivePreset(i.getSkill())||
            bag.getLearnedSkills().size()>128)return null;
        for(var other:bag.getLearnedSkills()){
            if(other.isToggled()||other.getSkill() instanceof ISubAbilityModeHolder)return null;
            if(other!=i)for(var p:Payload.values())if(p.modifiesHit()&&p.id.equals(other.getSkillId()))return null;
        }
        for(var p:Payload.values())if(p.modifiesHit()&&p.accepts(a,t,i))return new View(null,i);
        return null;
    }
    private static boolean duel(ServerLevel w,Mob a,Zombie t){
        return (a.getClass()==GoblinEntity.class||VerifiedLanes.fieldResponseFighter(a,t))&&
            w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&t.level()==w&&!a.isBaby()&&!t.isBaby()&&
            !a.isShiftKeyDown()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isInvulnerable()&&!t.isInvulnerable()&&
            !a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&a.isWithinMeleeAttackRange(t)&&
            a.hasLineOfSight(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)&&
            !SpellcraftPriority.blocks(a)&&!ScopedNightmareSlotReactions.occupied()&&
            ScopedNightmareSlotReactions.ordinary(a,t)&&Combat.eligibleBaseDelayedAttack(a,t);
    }
    public static boolean contact(boolean damage,Object provider,ManasSkillInstance i,LivingEntity owner,LivingEntity victim,
                                  DamageSource d,Float hit,BooleanSupplier stock){
        if((damage?!Settings.scopedPhysicalModifiers:!Settings.scopedRetainedTouch)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            !(owner instanceof Mob a)||!(victim instanceof Zombie t)||t.getClass()!=Zombie.class||
            !(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||
            i==null||i.isSubInstance()||i.getSkill()!=provider||Combat.insideNativeInput()||hit==null||!Float.isFinite(hit)||hit<=0||
            !(d instanceof TensuraDamageSource source)||source.tensura$getAbilityInstance()!=null||
            !d.is(DamageTypes.MOB_ATTACK)||d.getEntity()!=a||d.getDirectEntity()!=a||
            !TensuraDamageHelper.isPhysicalAttack(d)||!VerifiedLanes.pinnedCore()||
            !StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())return stock.getAsBoolean();
        if(ACTIVE.get()!=null)return ACTIVE.get()==i||stock.getAsBoolean();
        long now=w.getGameTime();
        if(now<OFFER.getOrDefault(a,0L)||!duel(w,a,t))return stock.getAsBoolean();
        var root=Root.match(i);
        var view=resolve(a,t,i,root,damage);
        if(view==null)return stock.getAsBoolean();
        int mode=view.mode();
        var slot=NativeSlot.choose(a,i,mode,true);
        if(slot==null||!slot.temporary()||!duel(w,a,t)||!sameChild(view,resolve(a,t,i,root,damage)))return stock.getAsBoolean();
        boolean[] entered={false};
        ACTIVE.set(i);
        try{
            boolean result=slot.perform(a,i,mode,()->{
                var bar=TensuraStorages.getAbilityFrom(a);
                if(bar==null||!bar.isAbilityInActivePreset(slot.index(),i.getSkill(),mode)||
                    (root!=null&&i.getSubInstances().get(view.child().getSkill())!=view.child())||!duel(w,a,t))return false;
                entered[0]=true;
                OFFER.put(a,now+(damage?1:10));
                return stock.getAsBoolean();
            });
            // Even a false result belongs to stock. Never retry a dispatched contact.
            return entered[0]?result:stock.getAsBoolean();
        }finally{ACTIVE.remove();}
    }
}

