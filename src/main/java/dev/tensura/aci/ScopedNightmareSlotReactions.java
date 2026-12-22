package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.Tags;

/** Equip one real, learned NPC skill into an empty slot for its existing passive callback.
 * Never originates an attack, guesses a press, charges a manual cost or calls a callback twice. */
public final class ScopedNightmareSlotReactions {
    public enum Phase { HIT,TAKEN,BEFORE }
    private record Row(String name,String type,int mode) {
        boolean tacticalBlessing(){return switch(name){
            case "unarmed_combat_blessing","wind_reading","insensitivity","gathering_spirits_blessing",
                "shedding_blood_blessing","holy_blessing","wind_evasion" -> true;
            default -> false;
        };}
        boolean elementalBlessing(){return type.startsWith("skill.laguna.")&&!tacticalBlessing();}
        boolean stockpile(){return name.equals("endorse")||name.equals("raguel")||name.equals("cthugha");}
        ResourceLocation id(){return ResourceLocation.fromNamespaceAndPath("trnightmare",name);}
        boolean matches(ManasSkillInstance i){return i!=null&&id().equals(i.getSkillId())&&i.getSkill()!=null&&
            i.getSkill().getClass().getName().equals("com.github.hvnbael.trnightmare.ability."+type);}
    }
    private static final List<Row> ROWS=List.of(
        new Row("lemegeton","skill.unique.LemegetonSkill",2),new Row("raziel","skill.ultimate.RazielSkill",2),
        new Row("cultist","skill.unique.CultistSkill",0),new Row("solomon","skill.ultimate.SolomonSkill",0),
        new Row("dragon_factor_haki","skill.intrinsic.DragonFactorHakiSkill",0),
        new Row("camael","skill.ultimate.CamaelSkill",0),new Row("spin","battlewill.SpinSkill",0),
        new Row("coffin_of_darkness","skill.unique.CoffinOfDarknessSkill",1),
        new Row("cthugha","skill.ultimate.CthughaSkill",1),new Row("raguel","skill.ultimate.RaguelSkill",1),
        new Row("endorse","skill.unique.EndorseSkill",1),
        new Row("lunatic","skill.unique.LunaticSkill",2),new Row("merlin","skill.ultimate.MerlinSkill",0),
        new Row("huntress","skill.unique.HuntressSkill",0),new Row("carnation","skill.unique.CarnationSkill",0),
        new Row("mammon","skill.ultimate.MammonSkill",0),
        new Row("stealer","skill.unique.StealerSkill",0),new Row("beelzebuth","skill.ultimate.BeelzebuthSkill",0),
        new Row("belial","skill.ultimate.BelialSkill",0),
        new Row("sunshine","skill.unique.SunshineSkill",0),
        new Row("tenebrosum","skill.ultimate.TenebrosumSkill",0),
        new Row("fire_blessing","skill.laguna.FireBlessingSkill",0),
        new Row("water_blessing","skill.laguna.WaterBlessingSkill",0),
        new Row("wind_blessing","skill.laguna.WindBlessingSkill",0),
        new Row("earth_blessing","skill.laguna.EarthBlessingSkill",0),
        new Row("light_blessing","skill.laguna.LightBlessingSkill",0),
        new Row("dark_blessing","skill.laguna.DarkBlessingSkill",0),
        new Row("unarmed_combat_blessing","skill.laguna.UnarmedCombatBlessingSkill",0),
        new Row("wind_reading","skill.laguna.WindReadingSkill",0),
        new Row("insensitivity","skill.laguna.InsensitivitySkill",0),
        new Row("gathering_spirits_blessing","skill.laguna.GatheringSpiritsBlessingSkill",0),
        new Row("shedding_blood_blessing","skill.laguna.SheddingBloodBlessingSkill",0),
        new Row("holy_blessing","skill.laguna.HolyBlessingSkill",0),
        new Row("wind_evasion","skill.laguna.WindEvasionSkill",0));
    private static final class Pins { static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
        OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11); }
    private record Frame(Mob actor,ManasSkillInstance skill,NativeSlot slot,AbilitySlot lease){}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    static boolean occupied(){return ACTIVE.get()!=null;}
    static boolean ordinary(Mob a,Mob t){
        return a!=t&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&
            a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.isAlive()&&t.isAlive()&&
            !a.isNoAi()&&!t.isNoAi()&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&
            !SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&NativeOwnership.confirmedUnowned(a)&&
            NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)&&
            !NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a);
    }
    private static boolean family(AbilitySlot slot){
        if(slot==null||slot.isEmpty()||slot.getSkill()==null)return false;
        String type=slot.getSkill().getClass().getName();
        return ROWS.stream().anyMatch(r->(!r.tacticalBlessing()||Settings.scopedLagunaTacticalResponses)&&(!r.elementalBlessing()||Settings.scopedLagunaElementResponses)&&(!r.name.equals("tenebrosum")||Settings.scopedTenebrosumHit)&&
            (!r.name.equals("sunshine")||Settings.scopedSunshineHit)&&(!r.name.equals("belial")||Settings.scopedBelialHit)&&type.equals("com.github.hvnbael.trnightmare.ability."+r.type));
    }
    // Choose an exact resident affinity and incoming natural attack, not a new toggle/press.
    // The provider resolves its own affinity and native modifier; variant-only boons are not claimed.
    private static boolean ordinaryElement(ManasSkillInstance i,DamageSource d){
        var tag=i.getTag();if(tag==null)return false;
        return switch(tag.getString("DragonFactorElementType")){
            case "FIRE" -> TensuraDamageHelper.isFireDamage(d);
            case "WATER" -> TensuraDamageHelper.isWaterDamage(d);
            case "EARTH" -> TensuraDamageHelper.isEarthDamage(d);
            case "WIND" -> TensuraDamageHelper.isWindDamage(d);
            case "LIGHT" -> TensuraDamageHelper.isLightDamage(d);
            case "DARKNESS" -> TensuraDamageHelper.isDarkDamage(d);
            case "NETHER" -> TensuraDamageHelper.isHeat(d);
            case "HOLY" -> TensuraDamageHelper.isHoly(d);
            case "DAEMONIC" -> TensuraDamageHelper.isTensuraMagic(d);
            case "VAMPIRIC" -> d.is(TensuraDamageTypes.BLOOD_DRAIN)||d.is(TensuraDamageTypes.BLOOD_RAY);
            default -> false;
        };
    }
    private static boolean canAbsorb(Mob a,Mob t){
        var existence=TensuraStorages.getExistenceFrom(t);
        if(existence==null)return false;
        var targetBarrier=t.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
        return existence.getMagicule()>0D||existence.getAura()>0D||
            targetBarrier!=null&&targetBarrier.getValue()>0D&&a.getAttribute(TensuraAttributes.MULTILAYER_BARRIER)!=null;
    }
    private static final String STOCK="endorse_stockpile",CONSUMING="endorse_stockpile_consuming";
    private static int stockpileBalance(ManasSkillInstance i){
        var tag=i.getTag();return tag==null?0:tag.getInt(STOCK);
    }
    private static boolean eligibleStockpile(ManasSkillInstance i,Mob a,DamageSource d){
        var tag=i.getTag();int stockpile=stockpileBalance(i);
        // Scope the original bonus branch only. Even with Nightmare's native 1.15 multiplier,
        // 170 resident stockpile stays below the 200-point native secondary flame threshold.
        return d.is(DamageTypes.MOB_ATTACK)&&d.getDirectEntity()==a&&!i.isToggled()&&
            !a.getPersistentData().getBoolean("trnightmare:stockpile_flame")&&
            (tag==null||!tag.getBoolean(CONSUMING))&&stockpile>=0&&stockpile<=170;
    }
    // The native callback first dispatches equipped subskills. Admit only a bare parent,
    // without creating a tag or selecting a submode while checking eligibility.
    private static boolean soulContact(ManasSkillInstance i,Mob a,Mob t,DamageSource d){
        if(!TensuraDamageHelper.isPhysicalAttack(d)||!i.getSubInstances().isEmpty()||
            i.getModes()!=4||i.getTag()!=null&&i.getTag().contains("subSlots")&&
            (!(i.getTag().get("subSlots") instanceof net.minecraft.nbt.ListTag slots)||!slots.isEmpty()))return false;
        var from=TensuraStorages.getExistenceFrom(a);
        var to=TensuraStorages.getExistenceFrom(t);
        return from!=null&&from.getSoulPoints()>0&&to!=null&&to.getSpiritualHealth()>0;
    }
    private static boolean trigger(Row r,Phase p,ManasSkillInstance i,Mob a,Mob t,DamageSource d){
        // All six pinned providers gate their HIT/TAKEN callback on their own mode-0 slot.
        // Parent-managed blessings must use their actual Zehirete/Gift loadout, never a substitute slot.
        if(r.elementalBlessing()){
            if(p==Phase.BEFORE||i.getParentSkill()!=null||i.getOwningStorage()!=SkillAPI.getSkillsFrom(a))return false;
            return switch(r.name){
                case "fire_blessing" -> TensuraDamageHelper.isFireDamage(d);
                case "water_blessing" -> TensuraDamageHelper.isWaterDamage(d);
                case "wind_blessing" -> TensuraDamageHelper.isWindDamage(d);
                case "earth_blessing" -> TensuraDamageHelper.isEarthDamage(d);
                case "light_blessing" -> TensuraDamageHelper.isLightDamage(d);
                case "dark_blessing" -> TensuraDamageHelper.isDarkDamage(d);
                default -> false;
            };
        }
        if(r.tacticalBlessing()){
            if(i.getParentSkill()!=null||i.getOwningStorage()!=SkillAPI.getSkillsFrom(a))return false;
            // Match the provider's actual event; neither fabricate an elemental tag or crouch,
            // nor pulse a player tick. An already ON holy blessing keeps its own state.
            return switch(r.name){
                case "unarmed_combat_blessing" -> p==Phase.HIT&&d.getDirectEntity()==a&&a.getMainHandItem().isEmpty()
                    &&TensuraDamageHelper.isPhysicalAttack(d);
                case "wind_reading" -> p==Phase.HIT&&TensuraDamageHelper.isWindDamage(d);
                case "insensitivity" -> p==Phase.TAKEN&&TensuraDamageHelper.isSpiritual(d)&&TensuraDamageHelper.isTensuraMagic(d);
                case "gathering_spirits_blessing" -> p==Phase.TAKEN&&(
                    TensuraDamageHelper.isFireDamage(d)||TensuraDamageHelper.isWaterDamage(d)||TensuraDamageHelper.isLightningDamage(d)||
                    TensuraDamageHelper.isWindDamage(d)||TensuraDamageHelper.isEarthDamage(d)||TensuraDamageHelper.isSpatialDamage(d)||
                    TensuraDamageHelper.isLightDamage(d)||TensuraDamageHelper.isDarkDamage(d));
                case "shedding_blood_blessing" -> p==Phase.TAKEN&&d.getDirectEntity()==t&&TensuraDamageHelper.isPhysicalAttack(d);
                case "holy_blessing" -> p==Phase.TAKEN&&i.isToggled()&&TensuraDamageHelper.isHoly(d);
                case "wind_evasion" -> p==Phase.BEFORE&&d.getDirectEntity()==t&&a.getPose()==net.minecraft.world.entity.Pose.CROUCHING
                    &&!d.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)&&!d.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR);
                default -> false;
            };
        }
        if(r.stockpile())return p==Phase.HIT&&eligibleStockpile(i,a,d);
        return switch(r.name){
            // Stock hit response only. Sunshine must already be toggled by its own provider.
            case "belial","sunshine","tenebrosum" -> p==Phase.HIT&&d.is(DamageTypes.MOB_ATTACK)&&d.getDirectEntity()==a&&d.getEntity()==a&&
                d instanceof TensuraDamageSource td&&td.tensura$getAbilityInstance()==null&&
                (r.name.equals("sunshine") ? i.isToggled()&&TensuraDamageHelper.isPhysicalAttack(d) : !i.isToggled())&&
                a.getClass()==io.github.manasmods.tensura.entity.monster.GoblinEntity.class&&
                t.getClass()==net.minecraft.world.entity.monster.Zombie.class&&!a.isBaby()&&!t.isBaby()&&
                !a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&a.hasLineOfSight(t)&&
                a.isWithinMeleeAttackRange(t)&&a.level().getNearestPlayer(a,64)==null&&t.level().getNearestPlayer(t,64)==null&&
                (!r.name.equals("tenebrosum")||soulContact(i,a,t,d));
            case "lemegeton" -> p==Phase.BEFORE&&i.isMastered(a)&&d instanceof TensuraDamageSource td&&
                td.tensura$getAbilityInstance()!=null;
            case "raziel" -> p==Phase.BEFORE&&d instanceof TensuraDamageSource td&&td.tensura$isDodgeBypass();
            case "cultist" -> p==Phase.TAKEN&&TensuraDamageHelper.isSpiritual(d);
            case "solomon" -> (p==Phase.TAKEN||p==Phase.HIT)&&
                (TensuraDamageHelper.isTensuraMagic(d)||p==Phase.HIT&&(TensuraDamageHelper.isHoly(d)||TensuraDamageHelper.isSpiritual(d)));
            case "dragon_factor_haki" -> p==Phase.TAKEN&&ordinaryElement(i,d);
            case "camael" -> p==Phase.TAKEN&&d.getSourcePosition()!=null;
            // Exact dark native branch augments the existing damage in place; never enter its
            // non-dark branch, which resets invulnerability and originates a second hit.
            case "coffin_of_darkness" -> p==Phase.HIT&&d.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)&&
                d instanceof TensuraDamageSource td&&td.tensura$getAbilityInstance()!=null&&td.tensura$getAbilityInstance()!=i;
            case "mammon" -> p==Phase.HIT&&d.getDirectEntity()==a&&TensuraDamageHelper.isPhysicalAttack(d)&&canAbsorb(a,t);
            case "spin" -> p==Phase.HIT&&d.getDirectEntity() instanceof AbstractArrow&&!d.is(Tags.DamageTypes.IS_MAGIC);
            case "lunatic" -> p==Phase.HIT&&t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INSANITY));
            case "merlin" -> p==Phase.HIT&&d.getDirectEntity() instanceof Projectile&&TensuraDamageHelper.isTensuraMagic(d)&&
                d instanceof TensuraDamageSource td&&td.tensura$getAbilityInstance()!=null;
            case "huntress" -> p==Phase.HIT&&d.getDirectEntity()==a&&i.isMastered(a);
            case "carnation" -> p==Phase.HIT&&d.getDirectEntity()==a;
            case "stealer","beelzebuth" -> p==Phase.HIT;
            default -> false; };
    }
    // An unrelated synchronous callback still runs normally. Hide our exact lease while the same
    // skill processes a nested event; never erase a genuine slot change made by the provider.
    private static boolean nested(Frame f,LivingEntity actor,ManasSkillInstance i,BooleanSupplier stock){
        if(f.actor!=actor||f.skill!=i)return stock.getAsBoolean();
        var b=TensuraStorages.getAbilityFrom(f.actor);if(b==null||b.getActivePreset()!=f.slot.preset())return stock.getAsBoolean();
        var s=b.getAbilitySlots(f.slot.preset());int ix=f.slot.index();
        if(ix>=s.size()||s.get(ix)!=f.lease)return stock.getAsBoolean();
        var original=f.slot.original();s.set(ix,original);
        try{return stock.getAsBoolean();}finally{if(ix<s.size()&&s.get(ix)==original&&original.isEmpty())s.set(ix,f.lease);}
    }
    public static boolean apply(Phase p,ManasSkillInstance i,LivingEntity actor,LivingEntity other,DamageSource d,Float amount,BooleanSupplier stock){
        Frame f=ACTIVE.get();if(f!=null)return nested(f,actor,i,stock);
        if(!Settings.enabled||!Settings.verifiedDefaults||!(Settings.scopedLagunaTacticalResponses||Settings.scopedLagunaElementResponses||Settings.scopedNightmareSlotReactions||Settings.scopedNightmareStockpiles||Settings.scopedBelialHit||Settings.scopedSunshineHit||Settings.scopedTenebrosumHit)||Settings.legacyNativeAdapters||
            i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())||
            !ROWS.stream().anyMatch(r->r.name.equals(i.getSkillId().getPath()))||!(actor instanceof Mob a)||
            d==null||amount==null||!Float.isFinite(amount)||amount<=0F||!Pins.EXACT)return stock.getAsBoolean();
        Entity source=d.getEntity(); Entity foe=p==Phase.HIT?other:source;
        if(!(foe instanceof Mob t)||source!=(p==Phase.HIT?a:t)||!ordinary(a,t))return stock.getAsBoolean();
        var direct=d.getDirectEntity();
        if(direct!=source&&(!(direct instanceof Projectile proj)||proj.getOwner()!=source))return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var book=TensuraStorages.getAbilityFrom(a);
        if(b==null||book==null||!b.getHeldSkills().isEmpty()||
            book.getAbilitySlots(book.getActivePreset()).stream().anyMatch(ScopedNightmareSlotReactions::family))return stock.getAsBoolean();
        for(Row r:ROWS){
            if(r.tacticalBlessing() ? !Settings.scopedLagunaTacticalResponses :
                r.elementalBlessing() ? !Settings.scopedLagunaElementResponses :
                r.name.equals("tenebrosum") ? !Settings.scopedTenebrosumHit :
                r.name.equals("sunshine") ? !Settings.scopedSunshineHit :
                r.name.equals("belial") ? !Settings.scopedBelialHit :
                r.stockpile() ? !Settings.scopedNightmareStockpiles : !Settings.scopedNightmareSlotReactions)continue;
            var candidate=b.getSkill(r.id()).orElse(null);
            if(!r.matches(candidate)||candidate.isTemporarySkill()||candidate.isSubInstance()||candidate.shouldRemove()||
                !(candidate.getSkill() instanceof TensuraSkill)||r.mode>=candidate.getModes()||!trigger(r,p,candidate,a,t,d))continue;
            // Stable priority; do not progress to another route once this callback changes state.
            if(i!=candidate||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.onCoolDown(r.mode)||
                !i.canInteractSkill(a)||!i.canActivateSkill(a,r.mode))break;
            if(r.name.equals("lemegeton")){
                var incoming=((TensuraDamageSource)d).tensura$getAbilityInstance();var theirBook=SkillAPI.getSkillsFrom(t);
                if(incoming.isTemporarySkill()||incoming.isSubInstance()||incoming.shouldRemove()||theirBook==null||
                   theirBook.getSkill(incoming.getSkillId()).orElse(null)!=incoming)break;
            }
            if(r.name.equals("merlin")||r.name.equals("coffin_of_darkness")){
                var outgoing=((TensuraDamageSource)d).tensura$getAbilityInstance();
                if(outgoing.isTemporarySkill()||outgoing.isSubInstance()||outgoing.shouldRemove()||
                    b.getSkill(outgoing.getSkillId()).orElse(null)!=outgoing)break;
            }
            if(r.name.equals("carnation")){
                var barrier=t.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MULTILAYER_BARRIER);
                if(barrier==null||barrier.getValue()<=0D||barrier.getModifiers().isEmpty())break;
            }
            if(r.name.equals("spin")&&i.getTag()!=null&&(i.getTag().getBoolean("RatioArmed")||i.getTag().getBoolean("RatioOn")))break;
            if(r.name.equals("lunatic")&&t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.CONFUSION)))break;
            if(r.name.equals("beelzebuth")&&t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SOUL_DRAIN)))break;
            // The pinned builder is a zero-energy native press; never bypass a nonzero quote.
            boolean buildStockpile=r.stockpile()&&stockpileBalance(i)==0;
            if(buildStockpile){
                var nativeSkill=(TensuraSkill)i.getSkill();
                if(nativeSkill.getMagiculeCost(a,i,r.mode)!=0D||nativeSkill.getAuraCost(a,i,r.mode)!=0D)break;
            }
            NativeSlot slot=NativeSlot.choose(a,i,r.mode,true);if(slot==null||!slot.temporary())break;
            boolean[] result={true};
            boolean ran=slot.perform(a,i,r.mode,()->{
                ACTIVE.set(new Frame(a,i,slot,book.getAbilitySlots(slot.preset()).get(slot.index())));
                try{
                    if(buildStockpile){
                        // Real mode 1 awards the profile's stock and sets its cooldown. Do not
                        // let the initial hit spend that stock: the slot is restored first.
                        var chosen=Changeable.of(i);
                        if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(chosen,a,slot.index(),r.mode).isFalse()
                            ||chosen.get()!=i||!ordinary(a,t)||!eligibleStockpile(i,a,d)||stockpileBalance(i)!=0
                            ||b.getSkill(r.id()).orElse(null)!=i||!i.canActivateSkill(a,r.mode)||i.onCoolDown(r.mode)
                            ||!book.isAbilityInActivePreset(slot.index(),i.getSkill(),r.mode)||!b.getHeldSkills().isEmpty())return false;
                        i.onPressed(a,slot.index(),r.mode);
                    }else result[0]=stock.getAsBoolean();
                    return true;
                }finally{ACTIVE.remove();}
            });
            if(ran&&!buildStockpile)return result[0];
            break;
        }
        return stock.getAsBoolean();
    }
}
