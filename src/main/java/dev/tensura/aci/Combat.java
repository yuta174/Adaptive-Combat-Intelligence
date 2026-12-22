package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.impl.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.entity.template.subclass.IArenaBoss;
import io.github.manasmods.tensura.entity.template.subclass.ISubordinate;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.neoforged.fml.ModList;
import java.util.*;
import java.lang.ref.WeakReference;

public final class Combat {
    private static final System.Logger LOG=System.getLogger("TensuraACI");
    private static final Map<Mob,State> STATES=new WeakHashMap<>();
    private static final Map<Level,DecisionBudget> BUDGETS=new WeakHashMap<>();
    private record NativeInput(Mob actor, ManasSkillInstance skill, LivingEntity target, AciApi.Adapter adapter, UUID owner, int key, ProjectileSpells.Prepared prepared, boolean releasing,LivingEntity defenseFoe) {}
    static boolean insideNativeInput(){return nativeInput!=null;}
    private static NativeInput nativeInput;
    static boolean progressionBusy(Mob actor){
        var state=STATES.get(actor);
        return state!=null&&state.cast!=null||nativeInput!=null&&nativeInput.actor==actor;
    }

    record DartInput(ManasSkillInstance skill,LivingEntity target,AciApi.Adapter adapter,UUID owner){}
    static DartInput activeDart(LivingEntity caster){
        var input=nativeInput;
        return input!=null&&input.releasing&&input.actor==caster&&NightmaresDarts.delayed(input.adapter)
            ?new DartInput(input.skill,input.target,input.adapter,input.owner):null;
    }

    static boolean ownsMysticInput(LivingEntity actor,ManasSkillInstance i){
        if(!(actor instanceof Mob m)||!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var s=STATES.get(m);return s!=null&&s.cast!=null&&s.cast.adapter==MysticPulse.INPUT&&s.cast.instance.get()==i;
    }
    static boolean holdsSpiderCarapace(Mob a,ManasSkillInstance i){
        var s=STATES.get(a);return s!=null&&s.cast!=null&&s.cast.adapter==SpiderCarapace.INPUT&&s.cast.instance.get()==i;
    }
    record FieldInput(Mob actor,LivingEntity target,ManasSkillInstance skill,UUID owner){}
    record CoffinInput(Mob actor,LivingEntity foe,ManasSkillInstance skill){}
    static CoffinInput activeCoffin(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=nativeInput;
        return input!=null&&input.releasing&&input.adapter==NativeRestraint.COFFIN
            &&input.actor==caster&&input.skill==skill&&mode==0
            ?new CoffinInput(input.actor,input.defenseFoe,input.skill):null;
    }
    static FieldInput activeField(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=nativeInput;
        return input!=null&&input.releasing&&input.actor==caster&&input.skill==skill
            &&mode==input.adapter.mode()&&ScopedFields.tracked(input.adapter)
            ?new FieldInput(input.actor,input.target,input.skill,input.owner):null;
    }

    static FieldInput activeSnakeEye(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&SnakeEyeChannel.tracked(input.adapter)
            &&authorizesDirectInput(actor,target,skill,SnakeEyeChannel.MODE,false)&&abilities!=null
            &&abilities.isAbilityInActivePreset(key,skill.getSkill(),SnakeEyeChannel.MODE)
            ?new FieldInput(actor,target,skill,input.owner):null;
    }

    static FieldInput activeStickyThread(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&StickyThreadPress.tracked(input.adapter)
            &&authorizesDirectPress(actor,target,skill,0)&&abilities!=null
            &&abilities.isAbilityInActivePreset(key,skill.getSkill(),0)
            ?new FieldInput(actor,target,skill,input.owner):null;
    }

    static FieldInput activeHeatWave(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&HeatWavePress.tracked(input.adapter)
            &&authorizesDirectPress(actor,target,skill,0)&&abilities!=null
            &&abilities.isAbilityInActivePreset(key,skill.getSkill(),0)
            ?new FieldInput(actor,target,skill,input.owner):null;
    }

    static FieldInput activeBlackLightning(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&BlackLightningPress.tracked(input.adapter)
            &&authorizesDirectPress(actor,target,skill,0)&&abilities!=null
            &&abilities.isAbilityInActivePreset(key,skill.getSkill(),0)
            ?new FieldInput(actor,target,skill,input.owner):null;
    }

    static FieldInput activeGravityField(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&GravityArea.tracked(input.adapter)
            && authorizesDirectPress(actor,target,skill,1) && skill.canInteractSkill(actor)
            && abilities!=null&&abilities.isAbilityInActivePreset(key,skill.getSkill(),1)
            ?new FieldInput(actor,target,skill,input.owner):null;
    }

    static FieldInput activeQueuedField(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=nativeInput;
        return input!=null&&input.releasing&&input.actor==caster&&input.skill==skill
            &&mode==input.adapter.mode()&&NightmaresQueuedFields.tracked(input.adapter)
            ?new FieldInput(input.actor,input.target,input.skill,input.owner):null;
    }

    public static void validateNativeInput(ManasSkillInstance skill, LivingEntity actor, int key, int mode) {
        NativeInput input = nativeInput;
        if (input == null || key != input.key || input.actor != actor) return;
        if (actor instanceof Mob m&&SpellcraftPriority.blocks(m))throw new InputDeclined();
        if(input.adapter==ScopedConstellationMark.INPUT&&ScopedConstellationMark.validateRemote(skill,actor,key,mode))return;
        if (input.skill != skill || input.adapter.mode() != mode
                || SkillAPI.getSkillsFrom(actor).getSkill(skill.getSkillId()).orElse(null) != skill
                || !Objects.equals(input.owner, owner(actor)) || !Settings.enabled
                || !castEntity(input.actor,input.adapter) || !mobile(input.actor)
                || !TensuraStorages.getAbilityFrom(actor).isAbilityInActivePreset(key, skill.getSkill(), mode)
                || !valid(input.actor, input.target, input.adapter.role())
                || (input.adapter instanceof HybridForms||input.adapter instanceof ScopedDualDragonForms||input.adapter instanceof ScopedNightmareHybrids||input.adapter instanceof ScopedInscribedBursts||input.adapter==ScopedSearchEnemy.INPUT||input.adapter==ScopedCoreClouds.ANTI_SHOCK) && (input.defenseFoe==null||input.actor.getTarget()!=input.defenseFoe)
                || input.adapter==NativeRestraint.COFFIN && (input.defenseFoe==null||GrimoireCoffin.threat(input.actor)!=input.defenseFoe)
                || !ready(input.actor, skill, input.adapter)
                || !affordable(input.actor, input.target, skill, input.adapter)
                || !aimCheck(input.actor, input.target, skill, input.adapter)
                || !ProjectileSpells.checkPreparation(input.actor, skill, input.prepared, input.releasing)) throw new InputDeclined();
    }

    /** Audited opt-ins whose native handlers advertise a cost but do not collect it. */
    public static void debitScopedInput(ManasSkillInstance skill,LivingEntity actor,int key,int mode,boolean releasing) {
        var input=nativeInput;
        if(input==null||input.actor!=actor||input.key!=key)return;
        if(input.adapter==ScopedCaptivator.UNVEIL){
            if(releasing||input.releasing||input.skill!=skill||input.adapter.mode()!=mode
                ||!ScopedCaptivator.authorize(input.actor,skill,key,mode))throw new InputDeclined();
            return;
        }
        if(input.adapter instanceof ScopedAscensionHalo){
            if(releasing||input.releasing||input.skill!=skill||input.adapter.mode()!=mode
                ||!ScopedAscensionHalo.pay(input.actor,skill,key,mode))throw new InputDeclined();
            return;
        }
        if(!(releasing?AntidoteCast.routed(input.adapter):AscensionLight.routed(input.adapter)))return;
        if(input.releasing!=releasing||input.skill!=skill||input.adapter.mode()!=mode
                ||io.github.manasmods.tensura.util.EnergyHelper.isOutOfEnergy(actor,skill,mode))throw new InputDeclined();
    }

    /** Used only at audited native effect sites; ordinary player and mod casts are unchanged. */
    public static boolean allowNativeEffectTarget(ManasSkill nativeSkill, UUID caster, LivingEntity target, int mode) {
        var input=nativeInput;
        if(input==null||input.skill.getSkill()!=nativeSkill||!input.actor.getUUID().equals(caster))return true;
        return input.target==target&&input.adapter.mode()==mode&&Objects.equals(input.owner,owner(input.actor))
            &&Settings.enabled&&eligibleEntity(input.actor)&&mobile(input.actor)
            &&valid(input.actor,target,input.adapter.role())&&input.adapter.eligible(input.actor,target,input.skill);
    }

    // Do not re-aim or require pre-cast resources after native debit and mastery.
    static boolean stillAuthorizesProjectilePress(Mob actor, LivingEntity target, ManasSkillInstance skill, int mode) {
        var input = nativeInput;
        var storage = SkillAPI.getSkillsFrom(actor);
        return input != null && !input.releasing && input.actor == actor && input.target == target
            && input.skill == skill && input.adapter.mode() == mode && input.adapter.pressed()
            && input.adapter.projectile() && ProjectileSpells.enabledBlade(actor,skill) && Objects.equals(input.owner, owner(actor))
            && eligibleBaseDelayedAttack(actor, target) && stillTargets(actor, target)
            && actor.distanceToSqr(target) <= 18 * 18
            && storage != null && storage.getSkill(skill.getSkillId()).orElse(null) == skill
            && !skill.shouldRemove() && (!NightmaresOgres.matches(actor) || NightmaresOgres.ownsSkillLane(skill.getSkillId()))
            && NativeOwnership.singleOwnerLane(actor,target,input.owner)
            && input.adapter.select(actor, skill) == target;
    }

    static boolean learnedProjectileAuthority(Mob actor, LivingEntity target, ManasSkillInstance learned) {
        if(learned==null||!ProjectileSpells.enabledBlade(actor,learned)||learned.shouldRemove())return false;
        var id=learned.getSkillId();
        if (!eligibleBaseDelayedAttack(actor, target) || !stillTargets(actor,target)
                || NightmaresOgres.matches(actor) && !NightmaresOgres.ownsSkillLane(id)
                || !NativeOwnership.singleOwnerLane(actor,target,owner(actor))) return false;
        var storage = SkillAPI.getSkillsFrom(actor);
        return storage != null && storage.getSkill(id).orElse(null)==learned;
    }

    // getLastDamageSource can expire before native casting completes. Only the
    // admitted hold may continue on the original opponent without a fresh hit.
    static boolean wardThreat(Mob actor, LivingEntity foe, ReactiveWard ward, ManasSkillInstance skill,
                              net.minecraft.world.damagesource.DamageSource hit) {
        State state=STATES.get(actor);
        if (state==null || !foe.getUUID().equals(state.opponent)) return false;
        if (state.cast!=null)
            return state.cast.adapter()==ward && state.cast.instance().get()==skill;
        int age=actor.tickCount-actor.getLastHurtByMobTimestamp();
        return hit!=null && actor.getLastHurtByMob()==foe && age>=0 && age<=40;
    }

    static LivingEntity currentHostile(Mob actor) {
        var target=combatTarget(actor,boss(actor));
        return hostileTarget(actor,target)?target:null;
    }

    static boolean authorizesGravitySelf(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key){
        return authorizesExactSelfPress(actor,enemy,skill,key,false);
    }
    static boolean authorizesStrengthPress(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key){
        return authorizesExactSelfPress(actor,enemy,skill,key,true);
    }
    private static boolean authorizesExactSelfPress(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key,boolean strength) {
        var input=nativeInput;
        var storage=SkillAPI.getSkillsFrom(actor);
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&!input.releasing&&input.actor==actor&&input.target==actor&&input.skill==skill
            &&input.key==key&&(strength?StrengthPress.tracked(input.adapter):GravitySelf.tracked(input.adapter))&&input.adapter.mode()==0
            &&Objects.equals(input.owner,owner(actor))&&eligibleBaseDelayedAttack(actor,enemy)&&stillTargets(actor,enemy)
            &&storage!=null&&storage.getSkill(skill.getSkillId()).orElse(null)==skill&&!skill.shouldRemove()
            &&skill.canInteractSkill(actor)&&abilities!=null&&abilities.isAbilityInActivePreset(key,skill.getSkill(),0)
            &&(!NightmaresOgres.matches(actor)||NightmaresOgres.ownsSkillLane(skill.getSkillId()));
    }

    static boolean authorizesSelfEffectPress(Mob actor,LivingEntity enemy,ManasSkillInstance skill,int key,int mode) {
        var input=nativeInput;
        var store=SkillAPI.getSkillsFrom(actor);
        var slots=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&!input.releasing&&input.actor==actor&&input.target==actor&&input.skill==skill&&input.key==key
            &&NativeSelfEffectPress.tracked(input.adapter)&&input.adapter.mode()==mode
            &&Objects.equals(input.owner,owner(actor))&&eligibleBaseDelayedAttack(actor,enemy)&&stillTargets(actor,enemy)
            &&NativeOwnership.singleOwnerLane(actor,enemy,input.owner)
            &&store!=null&&store.getSkill(skill.getSkillId()).orElse(null)==skill&&!skill.shouldRemove()
            &&slots!=null&&slots.isAbilityInActivePreset(key,skill.getSkill(),mode);
    }

    static boolean authorizesHeavySlash(Mob actor,LivingEntity target,ManasSkillInstance skill,int key){
        var input=nativeInput;
        var abilities=TensuraStorages.getAbilityFrom(actor);
        return input!=null&&input.key==key&&HeavySlashPress.tracked(input.adapter)&&authorizesDirectPress(actor,target,skill,0)
            &&abilities!=null&&abilities.isAbilityInActivePreset(key,skill.getSkill(),0)&&NativeOwnership.singleOwnerLane(input.actor,input.target,input.owner);
    }

    static boolean haemalHeld(Mob actor,ManasSkillInstance i){
        var state=STATES.get(actor);return state!=null&&state.cast!=null
            &&state.cast.adapter()==ScopedHaemalCrown.INPUT&&state.cast.instance().get()==i;
    }
    static boolean aciBatDrain(LivingEntity e,ManasSkillInstance i){var n=nativeInput;return n!=null&&n.actor==e&&n.skill==i&&n.adapter==GiantBatDrain.INPUT&&!n.releasing;}
    static boolean authorizesDirectPress(Mob actor,LivingEntity target,ManasSkillInstance skill,int mode) {
        return authorizesDirectInput(actor,target,skill,mode,true);
    }
    private static boolean authorizesDirectInput(Mob actor,LivingEntity target,ManasSkillInstance skill,int mode,boolean pressed){
        var input=nativeInput;
        var storage=SkillAPI.getSkillsFrom(actor);
        return input!=null && !input.releasing && input.actor==actor && input.target==target
            && input.skill==skill && input.adapter.pressed()==pressed && input.adapter.mode()==mode
            && Objects.equals(input.owner,owner(actor)) && eligibleBaseDelayedAttack(actor,target)
            && stillTargets(actor,target) && storage!=null
            && storage.getSkill(skill.getSkillId()).orElse(null)==skill && !skill.shouldRemove()
            && (!NightmaresOgres.matches(actor)||NightmaresOgres.ownsSkillLane(skill.getSkillId()));
    }

    static boolean eligibleDelayedTouch(Mob actor,LivingEntity target) {
        var state=STATES.get(actor);
        return (state==null||!state.failed) && ordinaryMovementMob(actor) && AddonEntities.get(actor)==null
            && eligibleBaseDelayedAttack(actor,target)
            && (!addonMob(actor) || NightmaresOgres.matches(actor));
    }

    static boolean eligibleTouch(Mob actor,LivingEntity target) {
        return eligibleDelayedTouch(actor,target) && stillTargets(actor,target);
    }

    static void directControlOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill,boolean effective) {
        var state=STATES.get(actor);
        if(state!=null&&!state.failed&&Settings.enabled)
            observe(actor,state,skill,0,target.getUUID(),effective);
    }

    static void directOutcome(Mob actor, LivingEntity target, ResourceLocation id, boolean effective) {
        delayedOutcome(actor,target,id,effective,"direct");
    }

    static final class InputDeclined extends RuntimeException {
        InputDeclined() { super(null, null, false, false); }
    }

    private static void clearDeclinedHold(SkillStorage storage,Mob actor,Choice choice,NativeSlot slot){
        // There were no holds on entry. Native storage can add one despite a declined placement.
        for(var it=storage.getHeldSkills().iterator();it.hasNext();){
            var held=it.next();
            if(!held.matches(choice.skill.getSkill(),choice.adapter.mode(),slot.index()))continue;
            it.remove();
            choice.skill.getSkill().removeAttributeModifiers(choice.skill,actor,choice.adapter.mode());
            break;
        }
    }
    private static boolean press(SkillStorage storage, Mob actor, Choice choice, NativeSlot slot, ProjectileSpells.Prepared prepared, LivingEntity enemy) {
        if (nativeInput != null || StockCastOwnership.blocksAci(actor)) return false;
        nativeInput = new NativeInput(actor, choice.skill, choice.target, choice.adapter, owner(actor), slot.index(), prepared, false,(choice.adapter==NativeRestraint.COFFIN||choice.adapter instanceof ScopedInscribedBursts||choice.adapter==ScopedSearchEnemy.INPUT||choice.adapter==ScopedCoreClouds.ANTI_SHOCK||choice.adapter instanceof ScopedDualDragonForms||choice.adapter instanceof ScopedNightmareHybrids||choice.adapter instanceof HybridForms)?enemy:null);
        try {
            return slot.perform(actor, choice.skill, choice.adapter.mode(), () -> {
                java.util.function.BooleanSupplier nativePress =
                    () -> !StockCastOwnership.blocksAci(actor)
                        && storage.startHoldSkill(choice.skill, slot.index(), choice.adapter.mode());
                if(choice.adapter instanceof ScopedInscribedBursts r){
                    if(!slot.temporary()||enemy==null||enemy!=actor.getTarget())return false;
                    boolean admitted=false;
                    try{return admitted=r.begin(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedChainReaction.INPUT)
                    return slot.temporary()&&ScopedChainReaction.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedAnnihilationBloom.INPUT)
                    return slot.temporary()&&ScopedAnnihilationBloom.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedBlastStep.INPUT)
                    return slot.temporary()&&ScopedBlastStep.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedSkyDash.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedSkyDash.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedShadowBinding.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedShadowBinding.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedMentalTaunt.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedMentalTaunt.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedTuskNails.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedTuskNails.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedSunCircle.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    return ScopedSunCircle.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                }
                if(choice.adapter==ScopedExterminateRay.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedExterminateRay.press(actor,choice.target,choice.skill,slot,nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedBrilliantFlame.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean ok=false;
                    try{ok=ScopedBrilliantFlame.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                    finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedMeltdownerBeam.INPUT)
                    return slot.temporary()&&ScopedMeltdownerBeam.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedStickyCharge.INPUT)
                    return slot.temporary()&&ScopedStickyCharge.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedNuclearFlame.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedNuclearFlame.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started)ScopedNuclearFlame.finish(actor,choice.skill);}
                }
                if(choice.adapter==ScopedNuclearCollapse.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedNuclearCollapse.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started){ScopedNuclearCollapse.finish(actor,choice.skill);clearDeclinedHold(storage,actor,choice,slot);}}
                }
                if(choice.adapter==ScopedZinthosMeditation.INPUT)
                    return slot.temporary()&&ScopedZinthosMeditation.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedHatefulShiver.INPUT)
                    return slot.temporary()&&ScopedHatefulShiver.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedZombieBreath.INPUT){
                    if(!slot.temporary())return false;
                    boolean started=false;
                    try{started=ScopedZombieBreath.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedAgniWave.INPUT)
                    return slot.temporary()&&slot.original().getSkill()==null&&ScopedAgniWave.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedPatienceFortitude.INPUT)
                    return choice.target==actor&&slot.temporary()&&ScopedPatienceFortitude.press(actor,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedConstellationMark.INPUT)
                    return slot.temporary()&&ScopedConstellationMark.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedSteelAxoHaki.INPUT)
                    return slot.temporary()&&ScopedSteelAxoHaki.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter instanceof ScopedStarvedCorrosion)
                    return slot.temporary()&&ScopedStarvedCorrosion.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                if(choice.adapter==ScopedWrathReactor.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedWrathReactor.press(actor,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedMurderer.INPUT)return slot.temporary()&&ScopedMurderer.start(actor,choice.target,storage,choice.skill,slot.index(),nativePress);
                if(OriginsHeldFields.heroInput(choice.adapter))return slot.temporary()&&ScopedHeroHakiInput.dispatch(actor,
                    choice.target,storage,choice.skill,slot.index(),choice.adapter.mode(),nativePress);
                if(choice.adapter==ScopedCoreCube.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedCoreCube.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedThunderOrb.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedThunderOrb.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedChargeLances){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedChargeLances.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedKyuremPulse r){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedKyuremPulse.start(r,actor,choice.target,choice.skill,storage,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedWoeHeavyHeart.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedWoeHeavyHeart.start(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedNativeSevererBlade r){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedNativeSevererBlade.press(r,actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedNativeMegiddo r){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedNativeMegiddo.press(r,actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started||r==ScopedNativeMegiddo.FIRE)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedLiquidizePillar.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedLiquidizePillar.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedRisingDragon.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedRisingDragon.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedKillingArts){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedKillingArts.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedSwallowReturn.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedSwallowReturn.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedTriskelionPurification.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedTriskelionPurification.dispatch(actor,choice.target,choice.skill,slot.index(),nativePress);}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedSwipe.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedSwipe.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedChainExplosion.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedChainExplosion.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(ScopedNativeSummons.owns(choice.adapter)){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedNativeSummons.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedBenediction.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedBenediction.start(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter==ScopedFireChantBeam.CANNON){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedFireChantBeam.start(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedArkTwin){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedArkTwin.start(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedMoonNightBlade blade){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedMoonNightBlade.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started||blade.pressed())clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedBattlewillMotion motion){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean started=false;
                    try{started=ScopedBattlewillMotion.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                    finally{if(!started||motion.pressed())clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedBlackStorms){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedBlackStorms.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedBlizzardFields){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedBlizzardFields.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedFlameJails){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedFlameJails.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedAspectualJails){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    boolean admitted=false;
                    try{admitted=ScopedAspectualJails.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                    finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                }
                if((choice.adapter instanceof ScopedLavaAssault||choice.adapter==ScopedChantedSteel.INPUT&&ScopedChantedSteel.logsKey(choice.skill))
                    &&(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!(choice.adapter instanceof ScopedLavaAssault?ScopedLavaAssault.ready(actor,choice.target,choice.skill):ScopedChantedSteel.logsReady(actor,choice.target,choice.skill))))return false;
                if(choice.adapter==ScopedChargedFlight.INPUT&&(!slot.temporary()||!storage.getHeldSkills().isEmpty()
                    ||!ScopedChargedFlight.INPUT.eligible(actor,choice.target,choice.skill)))return false;
                if(choice.adapter==ScopedMolecularControl.INPUT){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedMolecularControl.cast(actor,choice.target,choice.skill,slot.index(),storage,nativePress,
                        ()->storage.handleSkillRelease(choice.skill,slot.index(),1,true));}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if(choice.adapter instanceof ScopedCoreFlight r){
                    if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                    try{return ScopedCoreFlight.pulse(r,actor,choice.target,choice.skill,slot.index(),storage,nativePress,
                        ()->storage.handleSkillRelease(choice.skill,slot.index(),0,true));}
                    finally{clearDeclinedHold(storage,actor,choice,slot);}
                }
                if (prepared == null) {
                    if(choice.adapter instanceof ScopedCoreIsolation)
                        return slot.temporary()&&storage.getHeldSkills().isEmpty()&&ScopedCoreIsolation.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    if(choice.adapter==ScopedDarkChi.INPUT)
                        return slot.temporary()&&storage.getHeldSkills().isEmpty()&&ScopedDarkChi.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    if(choice.adapter==ScopedWhiteFlame.INPUT)
                        return slot.temporary()&&storage.getHeldSkills().isEmpty()&&ScopedWhiteFlame.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    if(choice.adapter==ScopedTrueDragonFreezingBreath.INPUT)
                        return slot.temporary()&&storage.getHeldSkills().isEmpty()&&ScopedTrueDragonFreezingBreath.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    if(choice.adapter==ScopedMysticCorroder.INPUT)
                        return slot.temporary()&&ScopedMysticCorroder.press(actor,choice.target,choice.skill,storage,slot.index(),nativePress);
                    if(choice.adapter==ScopedNativeSelfStance.BUTCHER)
                        return slot.temporary()&&ScopedNativeSelfStance.start(actor,choice.skill,slot.index());
                    if(choice.adapter==ScopedMysticConstantHealth.INPUT)
                        return slot.temporary()&&ScopedMysticConstantHealth.press(actor,choice.target,choice.skill,storage,slot,nativePress);
                    if(choice.adapter==ScopedMysticHarden.INPUT)
                        return slot.temporary()&&ScopedMysticHarden.press(actor,choice.target,choice.skill,storage,slot,nativePress);
                    if(choice.adapter==ScopedPrismaticFracture.INPUT)
                        return slot.temporary()&&ScopedPrismaticFracture.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    if(choice.adapter.projectile()&&ScopedCutShots.pressed(choice.skill)){
                        if(!storage.getHeldSkills().isEmpty()||(ScopedCutShots.echo(choice.skill)||ScopedCutShots.fusion(choice.skill))&&!slot.temporary())return false;
                        try{return ScopedCutShots.fire(actor,choice.target,choice.skill,slot.index(),()->nativePress.getAsBoolean());}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter.projectile()&&ScopedCutShots.cannon(choice.skill)){
                        if(!storage.getHeldSkills().isEmpty())return false;
                        boolean ok=false;
                        try{ok=ScopedCutShots.beginCharge(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                        finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ChefSelfHeal.INVIGORATE){
                        if(!storage.getHeldSkills().isEmpty()||!choice.adapter.eligible(actor,actor,choice.skill))return false;
                        try{return nativePress.getAsBoolean();}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedSpiritUnion union){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return union.press(actor,enemy,choice.skill,slot,nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedSlothRest.INPUT){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedSlothRest.press(actor,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedMysticCounter.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedMysticCounter.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedCaptivator.UNVEIL){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedCaptivator.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedMysticFixation.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedMysticFixation.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedHazyPetals){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!ScopedHazyPetals.aim(actor,choice.target,choice.skill))return false;
                        boolean held=false;
                        try{held=nativePress.getAsBoolean();return held;}
                        finally{if(!held)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedNativeBladeDashes r){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedNativeBladeDashes.press(r,actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedFoxHellSniper.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean armed=false;
                        try{armed=ScopedFoxHellSniper.press(actor,choice.target,choice.skill,slot.index(),nativePress);return armed;}
                        finally{if(!armed)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(ScopedCoreThunder.tracked(choice.adapter)){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean armed=false;try{armed=ScopedCoreThunder.press(actor,choice.target,choice.skill,slot.index(),nativePress);return armed;}
                        finally{if(!armed)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedCoreMusician r){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return r.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedNativeShields){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!ScopedNativeShields.aim(actor,choice.target,choice.skill))return false;
                        boolean held=false;
                        try{held=nativePress.getAsBoolean();return held;}
                        finally{if(!held)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedWoeRest.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||
                           !ScopedWoeRest.candidate(actor,choice.skill)||actor.getTarget()!=choice.target)return false;
                    }
                    if(choice.adapter instanceof ScopedNightmareBodies){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!ScopedNightmareBodies.aim(actor,choice.target,choice.skill))return false;
                        boolean held=false;try{held=nativePress.getAsBoolean();return held;}
                        finally{if(!held)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedCometAzur.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!ScopedCometAzur.aim(actor,choice.target,choice.skill))return false;
                        boolean held=false;
                        try{held=nativePress.getAsBoolean();return held;}
                        finally{if(!held)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedPiercingBlood.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedPiercingBlood.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedBloodTechniques r&&r.deferred()){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedBloodTechniques.preparedPress(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==DemonChannels.INPUT&&DemonChannels.isGok(choice.skill)){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=DemonChannels.gokPress(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedNativeLightVolley.SOLAR){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedNativeLightVolley.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedCoreSpikes){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean ok=false;try{ok=ScopedCoreSpikes.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}
                        finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedGraceZones g){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||!g.aim(actor,choice.target,choice.skill))return false;
                        if(g==ScopedGraceZones.HELIOS){
                            boolean started=false;
                            try{started=nativePress.getAsBoolean();return started;}
                            finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                        }
                        try{return ScopedGraceZones.cast(g,actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedGracePulses g){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedGracePulses.press(g,actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedAscensionHalo){
                        if(!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedAscensionHalo.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedCoreClouds.DUST){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedCoreClouds.pressDust(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedKindness.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedKindness.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedSoulPatience.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedSoulPatience.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==XzsHeatBlade.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return XzsHeatBlade.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==XzsIceHail.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return XzsIceHail.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==XzsSovereignRays.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return XzsSovereignRays.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==StarlightCones.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return StarlightCones.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==OriginsSpiritCoat.INPUT){
                        if(!storage.getHeldSkills().isEmpty()||!OriginsSpiritCoat.ready(actor,choice.skill))return false;
                        try{return nativePress.getAsBoolean();}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (choice.adapter==BatSonicPress.INPUT){
                        if(!storage.getHeldSkills().isEmpty())return false;
                        try{return BatSonicPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);} // Press-only: native bookkeeping hold is not a second action.
                    }
                    if(choice.adapter instanceof ScopedSoulOffense soul&&soul.pressed()){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedSoulOffense.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedEscapeAnchor.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedEscapeAnchor.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedExplosionField.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedExplosionField.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedMarionette.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedMarionette.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedMudHands.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedMudHands.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedEarthConstructs){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedEarthConstructs.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedNativeAuraVolleys){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean started=false;
                        try{started=ScopedNativeAuraVolleys.press(actor,choice.target,choice.skill,slot.index(),nativePress);return started;}
                        finally{if(!started)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (choice.adapter==WingedCatBlink.INPUT) return WingedCatBlink.press(actor,choice.target,choice.skill,nativePress);
                    if(HydraulicCast.routed(choice.adapter)&&actor instanceof net.minecraft.world.entity.animal.Dolphin){
                        boolean ok=false;try{ok=HydraulicCast.pressDolphin(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==WaterOrb.INPUT){
                        boolean ok=false;try{ok=WaterOrb.press(actor,choice.target,choice.skill,slot.index(),nativePress);return ok;}finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==SlimeDigestion.INPUT){
                        boolean ok=false;
                        try{ok=SlimeDigestion.press(actor,choice.skill,slot.index(),nativePress);return ok;}
                        finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(FlameBreathChannel.tracked(choice.adapter)){
                        boolean admitted=false;
                        try{admitted=FlameBreathChannel.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (choice.adapter.projectile() && choice.adapter.pressed() && ProjectileSpells.commonBlade(choice.skill)){
                        boolean admitted=false;
                        try{admitted=ProjectileSpells.press(actor,choice.target,choice.skill,slot.index(),choice.adapter.mode(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (DirectVoiceCannon.tracked(choice.adapter)){
                        if(!DirectVoiceCannon.stockOwns(actor,choice.skill))return DirectVoiceCannon.press(actor,choice.target,choice.skill,nativePress);
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return DirectVoiceCannon.press(actor,choice.target,choice.skill,nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (DirectCoercion.tracked(choice.adapter))
                        return DirectCoercion.press(actor,choice.target,choice.skill,nativePress);
                    if (GravitySelf.tracked(choice.adapter)) {
                        boolean completed=false;
                        try {
                            completed=GravitySelf.press(actor,choice.target,enemy,choice.skill,slot.index(),choice.adapter==GravityStep.INPUT,nativePress);
                            return completed;
                        } finally {
                            if(!completed&&choice.adapter==GravityStep.INPUT)clearDeclinedHold(storage,actor,choice,slot);
                        }
                    }
                    if(SnakeEyeChannel.tracked(choice.adapter)){
                        if(SnakeEyeChannel.pinnedSkill(choice.skill)&&(!slot.temporary()||!storage.getHeldSkills().isEmpty()))return false;
                        boolean admitted=false;
                        try{admitted=SnakeEyeChannel.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedNativeMindPress.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedNativeMindPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedNativeGrowth.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedNativeGrowth.press(actor,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedNativeDominance.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean accepted=false;try{accepted=ScopedNativeDominance.press(actor,choice.target,choice.skill,slot.index(),nativePress);return accepted;}
                        finally{if(!accepted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(NativeSelfEffectPress.tracked(choice.adapter)){
                        boolean completed=false;
                        try{completed=NativeSelfEffectPress.press(actor,enemy,choice.skill,slot.index(),nativePress);return completed;}
                        finally{if(!completed)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedMerlinPress){
                        if(!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedMerlinPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);} // Native press only, no second release.
                    }
                    if(choice.adapter==ScopedFoxSpecialties.ISOLATION){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedFoxSpecialties.isolate(actor,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedFoxSpecialties.ANALYSIS){
                        if(!storage.getHeldSkills().isEmpty())return false;
                        boolean armed=false;
                        try{armed=ScopedFoxSpecialties.startAnalysis(actor,choice.target,choice.skill,slot.index(),nativePress)
                            &&storage.getHeldSkills().stream().anyMatch(h->h.matches(choice.skill.getSkill(),0,slot.index()));
                            return armed;
                        }finally{if(!armed){ScopedFoxSpecialties.finish(actor,choice.skill);clearDeclinedHold(storage,actor,choice,slot);}}
                    }
                    if(choice.adapter==ScopedHiddenVoid.INPUT){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean ok=false;
                        try{return ok=ScopedHiddenVoid.start(actor,enemy,choice.skill,slot.index(),nativePress);}
                        finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedFurnaceRecovery furnace){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean ok=false;
                        try{return ok=furnace.begin(actor,enemy,choice.skill,slot.index(),nativePress);}
                        finally{if(!ok)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof NightmareStatePress r){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty()||choice.target!=r.select(actor,choice.skill))return false;
                        try{return r.press(actor,enemy,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedEarnedPress earnedPress){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return earnedPress.press(actor,enemy,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedLilithRestoration restore){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return restore.press(actor,enemy,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedLawCleanse){
                        if(choice.target!=actor||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedLawCleanse.press(actor,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedTimedControl){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedTimedControl.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedTennoPress){
                        boolean admitted=false;
                        try{admitted=ScopedTennoPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedCoreInstantMove.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedCoreInstantMove.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedForestStampede.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedForestStampede.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedOrpheusStrikes r){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return r.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(GrimoireBursts.tracked(choice.adapter)&&(GrimoireBursts.scopedDragonChant(choice.skill)||GrimoireBursts.exclusiveShadowStep(choice.skill)||GrimoireBursts.exclusiveWhiteClaw(choice.skill))){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean admitted=false;
                        try{admitted=nativePress.getAsBoolean();return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedLumin.INPUT&&ScopedLumin.swordRoute(choice.skill)){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean admitted=false;
                        try{admitted=nativePress.getAsBoolean();return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedThousandCuts.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        boolean armed=false;
                        try{
                            armed=ScopedThousandCuts.press(actor,choice.target,choice.skill,slot.index(),nativePress)
                                &&storage.getHeldSkills().stream().anyMatch(h->h.matches(choice.skill.getSkill(),0,slot.index()));
                            return armed;
                        }finally{if(!armed){ScopedThousandCuts.finish(actor,choice.skill,0);clearDeclinedHold(storage,actor,choice,slot);}}
                    }
                    if(choice.adapter==ScopedNightmareCleaveBody.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedNightmareCleaveBody.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedBattlewillStrikes){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedBattlewillStrikes.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedBattlewill){
                        boolean admitted=false;
                        try{admitted=ScopedBattlewill.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(HeavySlashPress.tracked(choice.adapter)){
                        boolean admitted=false;
                        try{admitted=HeavySlashPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(StickyThreadPress.tracked(choice.adapter)){
                        boolean admitted=false;
                        try{admitted=StickyThreadPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);return admitted;}
                        finally{if(!admitted)clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedPlantTrap.INPUT){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedPlantTrap.INPUT.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedSoulAttacks soul){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return soul.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedProjection projection){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return projection.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedBlasterPress blaster){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return blaster.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedHuntPress hunt){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return hunt.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedCreationRocks rock){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        return rock.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    }
                    if(choice.adapter instanceof ScopedElectricSpear spear){
                        if(choice.target!=enemy||!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        return spear.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    }
                    if(choice.adapter==ScopedDivineSaiga.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        return ScopedDivineSaiga.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                    }
                    if(choice.adapter==ScopedDragonLightning.INPUT){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedDragonLightning.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedAddonRadial rule){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedAddonRadial.press(rule,actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter==ScopedNightmareRadial.PRESENCE){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedNightmareRadial.run(ScopedNightmareRadial.PRESENCE,actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(choice.adapter instanceof ScopedCommandment c){
                        if(!slot.temporary()||!c.eligible(actor,choice.target,choice.skill)||!storage.getHeldSkills().isEmpty())return false;
                        try{return ScopedCommandment.press(actor,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if(BlackLightningPress.isMysticAdapter(choice.adapter)){
                        if(!slot.temporary()||!storage.getHeldSkills().isEmpty())return false;
                        try{return BlackLightningPress.press(actor,choice.target,choice.skill,slot.index(),nativePress);}
                        finally{clearDeclinedHold(storage,actor,choice,slot);}
                    }
                    if (GravityArea.tracked(choice.adapter)||StrengthPress.tracked(choice.adapter)||BlackLightningPress.tracked(choice.adapter)||HeatWavePress.tracked(choice.adapter)){
                        boolean admitted=false;
                        try{
                            admitted=StrengthPress.tracked(choice.adapter)
                                ?StrengthPress.press(actor,choice.target,enemy,choice.skill,slot.index(),nativePress)
                                :BlackLightningPress.tracked(choice.adapter)
                                ?BlackLightningPress.press(actor,choice.target,choice.skill,slot.index(),nativePress)
                                :HeatWavePress.tracked(choice.adapter)
                                ?HeatWavePress.press(actor,choice.target,choice.skill,slot.index(),nativePress)
                                :GravityArea.press(actor,choice.target,choice.skill,slot.index(),nativePress);
                            return admitted;
                        }finally{
                            if(!admitted)clearDeclinedHold(storage,actor,choice,slot);
                        }
                    }
                    if(NightmaresQueuedFields.experiment(choice.adapter)
                        &&(!slot.temporary()||!storage.getHeldSkills().isEmpty()))return false;
                    return nativePress.getAsBoolean();
                }
                boolean armed = false;
                try {
                    armed = ProjectileSpells.prepare(actor, choice.target, choice.skill, choice.adapter.mode(), prepared, nativePress);
                    return armed;
                } finally {
                    if(!armed)clearDeclinedHold(storage,actor,choice,slot);
                }
            });
        } catch (InputDeclined ignored) {
            return false;
        } finally {
            nativeInput = null;
        }
    }

    private static boolean release(SkillStorage storage, Mob actor, ManasSkillInstance skill,
                                LivingEntity target, AciApi.Adapter adapter, NativeSlot slot, ProjectileSpells.Prepared prepared,
                                LivingEntity defenseFoe) {
        if (nativeInput != null || StockCastOwnership.blocksAci(actor)) return false;
        nativeInput = new NativeInput(actor, skill, target, adapter, owner(actor), slot.index(), prepared, true,defenseFoe);
        try {
            return slot.perform(actor, skill, adapter.mode(), () -> {
                Runnable nativeRelease = () -> {
                    if (StockCastOwnership.blocksAci(actor)) throw new InputDeclined();
                    storage.handleSkillRelease(skill, slot.index(), adapter.mode(), true);
                };
                if(adapter instanceof NightmareChargedReleases){
                    if(StockCastOwnership.blocksAci(actor))return false;
                    storage.handleSkillRelease(skill,slot.index(),adapter.mode(),false);
                    return true;
                }
                if(adapter==SlayerChannels.INPUT)return SlayerChannels.release(actor,target,skill,nativeRelease);
                if(adapter==DragonDashes.INPUT)return DragonDashes.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SchoolControl.INPUT)return SchoolControl.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedConstellationMark.INPUT){
                    if(!slot.temporary())return false;
                    var h=storage.getHeldSkills().stream().filter(y->y.matches(skill.getSkill(),0,slot.index())).findFirst().orElse(null);
                    return h!=null&&ScopedConstellationMark.release(actor,target,skill,h,slot.index(),
                        ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                }
                if(adapter==ScopedStarfallRush.INPUT){
                    if(!slot.temporary())return false;
                    var h=storage.getHeldSkills().stream().filter(y->y.matches(skill.getSkill(),0,slot.index())).findFirst().orElse(null);
                    return h!=null&&ScopedStarfallRush.release(actor,target,skill,h,slot.index(),nativeRelease);
                }
                if(adapter instanceof ScopedVoidRoutes r){
                    if(!slot.temporary())return false;
                    var h=storage.getHeldSkills().stream().filter(y->y.matches(skill.getSkill(),0,slot.index())).findFirst().orElse(null);
                    return h!=null&&ScopedVoidRoutes.release(r,actor,target,skill,h,slot.index(),nativeRelease);
                }
                if(adapter==ScopedNightmareBodies.DRILL){
                    if(!slot.temporary())return false;
                    var h=storage.getHeldSkills().stream().filter(y->y.getSkill()==skill.getSkill()&&y.getMode()==0&&y.getKeyNumber()==slot.index())
                        .findFirst().orElse(null);
                    return h!=null&&ScopedNightmareBodies.drillRelease(actor,target,skill,slot.index(),h.getDuration(),nativeRelease);
                }
                if(adapter==ScopedMarionette.INPUT)return slot.temporary()&&ScopedMarionette.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNativeDominance.INPUT)return ScopedNativeDominance.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SchoolBursts.INPUT)return SchoolBursts.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SchoolShots.INPUT)return SchoolShots.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedIronDragonSword.Input.INPUT)return slot.temporary()&&ScopedIronDragonSword.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedChantedSteel.INPUT)return ScopedChantedSteel.release(actor,target,skill,slot.index(),nativeRelease);
                if(AscensionBlood.observed(adapter))return AscensionBlood.releaseObserved(actor,target,skill,slot.index(),nativeRelease);
                if(adapter.projectile()&&ScopedCutShots.shape(skill))
                    return !ScopedCutShots.pressed(skill)&&ScopedCutShots.fire(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedNightmareHybrids)return slot.temporary()&&ScopedNightmareHybrids.release(actor,defenseFoe,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedDualDragonForms)return slot.temporary()&&ScopedDualDragonForms.release(actor,defenseFoe,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedHazyPetals r)return slot.temporary()&&ScopedHazyPetals.release(r,actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNativeShields.MAGIC)return slot.temporary()&&ScopedNativeShields.deploy(ScopedNativeShields.MAGIC,actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedWindTornado.INPUT)return slot.temporary()&&ScopedWindTornado.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedInscribedBursts r)return slot.temporary()&&defenseFoe!=null&&actor.getTarget()==defenseFoe
                    &&r.finish(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedSearchEnemy.INPUT)return slot.temporary()&&target==actor
                    &&ScopedSearchEnemy.release(actor,defenseFoe,skill,nativeRelease);
                if(adapter instanceof ScopedCoreClouds)return slot.temporary()&&(adapter!=ScopedCoreClouds.ANTI_SHOCK
                    ||defenseFoe!=null&&actor.getTarget()==defenseFoe)&&ScopedCoreClouds.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNativeMegiddo.PREPARE)return slot.temporary()&&ScopedNativeMegiddo.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedLiquidizePillar.INPUT)return slot.temporary()&&ScopedLiquidizePillar.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedDarknessPair d)return slot.temporary()&&ScopedDarknessPair.release(d,actor,target,d==ScopedDarknessPair.BLADE?defenseFoe:target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedTempoField.INPUT)return slot.temporary()&&ScopedTempoField.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedTimeAccelerate.INPUT)return slot.temporary()&&ScopedTimeAccelerate.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedGraceZones.HELIOS)return slot.temporary()&&ScopedGraceZones.cast(ScopedGraceZones.HELIOS,actor,target,skill,slot.index(),()->{nativeRelease.run();return true;});
                if(adapter==ScopedIceEagles.INPUT)return slot.temporary()&&ScopedIceEagles.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedLegacyIceDragon)return slot.temporary()&&ScopedLegacyIceDragon.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedCoreCube.INPUT)return slot.temporary()&&ScopedCoreCube.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedThunderCoat.INPUT)return slot.temporary()&&ScopedThunderCoat.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedFoxHellSniper.INPUT)return slot.temporary()&&ScopedFoxHellSniper.release(actor,target,skill,slot.index(),nativeRelease);
                if(ScopedCoreThunder.tracked(adapter))return slot.temporary()&&ScopedCoreThunder.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedNativeCleaves)return slot.temporary()&&ScopedNativeCleaves.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNativeLightVolley.SOLAR)return slot.temporary()&&ScopedNativeLightVolley.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedCoreSpikes)return slot.temporary()&&ScopedCoreSpikes.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedFireWalls)return ScopedFireWalls.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedCoreRadial)return ScopedCoreRadial.release(actor,target,skill,slot.index(),nativeRelease);
                if(GrimoireBursts.tracked(adapter))return (!(GrimoireBursts.scopedDragonChant(skill)||GrimoireBursts.exclusiveShadowStep(skill)||GrimoireBursts.exclusiveWhiteClaw(skill))||slot.temporary())&&GrimoireBursts.release(actor,target,skill,slot.index(),adapter.mode(),nativeRelease);
                if(adapter==ScopedNightmareRadial.TREMOUR)return slot.temporary()&&ScopedNightmareRadial.run(ScopedNightmareRadial.TREMOUR,actor,target,skill,slot.index(),()->{nativeRelease.run();return true;});
                if(adapter==ScopedWoodFields.INPUT)return slot.temporary()&&ScopedWoodFields.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedRequip.INPUT)return slot.temporary()&&ScopedRequip.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedLumin.INPUT)return (!ScopedLumin.swordRoute(skill)||slot.temporary())
                    &&ScopedLumin.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedPaper.INPUT)return ScopedPaper.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedTimeReactions)return slot.temporary()&&ScopedTimeReactions.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedCrystalPillar.INPUT)return slot.temporary()&&ScopedCrystalPillar.release(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedSkyDash.INPUT)return slot.temporary()&&ScopedSkyDash.release(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedShadowBinding.INPUT)return slot.temporary()&&ScopedShadowBinding.release(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedMentalTaunt.INPUT)return slot.temporary()&&ScopedMentalTaunt.release(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedHeavenDrop.INPUT)return slot.temporary()&&ScopedHeavenDrop.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedSwordHorn.INPUT)return slot.temporary()&&ScopedSwordHorn.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedCorpseRites)return slot.temporary()&&ScopedCorpseRites.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNuclearCollapse.INPUT)return slot.temporary()&&ScopedNuclearCollapse.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNuclearFlame.INPUT)return slot.temporary()&&ScopedNuclearFlame.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedStickyCharge.INPUT)return slot.temporary()&&ScopedStickyCharge.launch(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedChainReaction.INPUT)return slot.temporary()&&ScopedChainReaction.release(actor,target,skill,slot.index(),()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedAnnihilationBloom.INPUT)return slot.temporary()&&ScopedAnnihilationBloom.release(actor,target,skill,slot.index(),
                    ()->storage.handleSkillRelease(skill,slot.index(),0,false));
                if(adapter==ScopedTime.INPUT)return ScopedTime.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedSkySupport)return ScopedSkySupport.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedAscensionDisintegration.INPUT)return slot.temporary()&&ScopedAscensionDisintegration.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedDevour.INPUT)return slot.temporary()&&ScopedDevour.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedHaemalCrown.INPUT)return slot.temporary()&&ScopedHaemalCrown.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedCrimsonThorns.INPUT)return slot.temporary()&&ScopedCrimsonThorns.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedBloodTechniques b)return slot.temporary()&&ScopedBloodTechniques.release(b,actor,target,skill,slot.index(),nativeRelease);
                if(adapter instanceof ScopedLavaAssault lava)return slot.temporary()&&ScopedLavaAssault.release(lava,actor,target,skill,slot.index(),nativeRelease);
                if(NightmaresQueuedFields.experiment(adapter))return slot.temporary()&&NightmaresQueuedFields.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedPoisonSweeps.INPUT)return ScopedPoisonSweeps.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SchoolZones.INPUT)return SchoolZones.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedMoldings.INPUT)return ScopedMoldings.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerGravityCones.INPUT)return SlayerGravityCones.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerSteps.INPUT)return SlayerSteps.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerCoatings.INPUT)return (!SlayerCoatings.hazard(skill)||slot.temporary())&&SlayerCoatings.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedGravityGodOrbit.INPUT)return slot.temporary()&&ScopedGravityGodOrbit.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedGravitySingularity.INPUT)return slot.temporary()&&ScopedGravitySingularity.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedDevilZeroth.INPUT)return slot.temporary()&&ScopedDevilZeroth.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerZones.INPUT)return SlayerZones.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedArcaneBeams.INPUT)return slot.temporary()&&ScopedArcaneBeams.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedSkyCyclones.INPUT)return slot.temporary()&&ScopedSkyCyclones.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedSlayerStrikeMarks.INPUT)return slot.temporary()&&ScopedSlayerStrikeMarks.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerBursts.INPUT)return SlayerBursts.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerLines.INPUT)return SlayerLines.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerSlams.INPUT)return (!SlayerSlams.nativeFission(skill)||slot.temporary())&&SlayerSlams.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerRushes.INPUT)return (!SlayerRushes.hazard(skill)||slot.temporary())&&SlayerRushes.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==SlayerHolds.INPUT)return SlayerHolds.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==DemonChannels.INPUT)return (!DemonChannels.isGok(skill)||slot.temporary())&&DemonChannels.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==NativeRestraint.COFFIN)return GrimoireCoffin.release(actor,defenseFoe,skill,nativeRelease);
                if(adapter==SerpentWindRepel.INPUT)return SerpentWindRepel.release(actor,target,skill,nativeRelease);
                if(adapter==WingedCatCover.INPUT)return WingedCatCover.release(actor,target,skill,nativeRelease);
                if(adapter==ScopedEscapeAnchor.INPUT)return slot.temporary()&&ScopedEscapeAnchor.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedExplosionField.INPUT)return slot.temporary()&&ScopedExplosionField.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedMudHands.INPUT)return slot.temporary()&&ScopedMudHands.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedMagmaSurge.INPUT)return slot.temporary()&&ScopedMagmaSurge.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==ScopedNativeAuraVolleys.DARK)return slot.temporary()&&ScopedNativeAuraVolleys.release(actor,target,skill,slot.index(),nativeRelease);
                if(adapter==WingedCatBlink.INPUT)return WingedCatBlink.release(actor,target,skill,nativeRelease);
                if(adapter==SpiritStagSolarWave.INPUT)return SpiritStagSolarWave.release(actor,target,skill,nativeRelease);
                if(adapter.projectile()&&SerpentWindBlade.lane(actor,skill))return SerpentWindBlade.release(actor,target,skill,nativeRelease);
                if(adapter==GnomeEarthJail.INPUT)return GnomeEarthJail.release(actor,target,skill,nativeRelease);
                if(adapter==GnomeEarthSpikes.INPUT)return GnomeEarthSpikes.release(actor,target,skill,nativeRelease);
                if(adapter==SalamanderFireRay.INPUT)return SalamanderFireRay.release(actor,target,skill,nativeRelease);
                if(adapter.projectile()&&ScopedAuraBullet.id(skill))return ScopedAuraBullet.release(actor,target,skill,slot.index(),prepared,nativeRelease);
                if (NightmaresDarts.delayed(adapter)) nativeRelease.run();
                else if (adapter.projectile()) ProjectileSpells.release(actor, target, skill, adapter.mode(), nativeRelease);
                else if(NightmaresGeysers.delayed(adapter)) NightmaresGeysers.release(actor,target,skill,nativeRelease);
                else if(NightmaresBows.delayed(adapter)) NightmaresBows.release(actor,target,skill,nativeRelease);
                else if(NightmaresSaucers.delayed(adapter)) NightmaresSaucers.release(actor,target,skill,nativeRelease);
                else if(NightmaresPrisons.trackedControl(adapter)) NightmaresPrisons.release(actor,target,skill,nativeRelease);
                else if(NightmaresWoodBind.trackedControl(adapter)) NightmaresWoodBind.release(actor,target,skill,nativeRelease);
                else if(NightmaresRamparts.trackedBuff(adapter)) NightmaresRamparts.release(actor,skill,nativeRelease);
                else if(NightmaresUnlimited.delayed(adapter)) NightmaresUnlimited.release(actor,target,skill,nativeRelease);
                else if(NightmaresGrapples.grapple(adapter)) NightmaresGrapples.release(actor,target,skill,nativeRelease);
                else if(NightmaresBlades.trackedBuff(adapter)) NightmaresBlades.release(actor,skill,nativeRelease);
                else if(NightmaresCannons.delayed(adapter)) NightmaresCannons.release(actor,target,skill,nativeRelease);
                else if(NightmaresFloors.delayed(adapter)) NightmaresFloors.release(actor,target,skill,nativeRelease);
                else if(AscensionBlood.routed(adapter)) AscensionBlood.release(actor,target,skill,nativeRelease);
                else if(adapter instanceof SlayerVolley) SlayerVolley.release(actor,target,skill,nativeRelease);
                else if(SlayerMarks.delayed(adapter)) SlayerMarks.release(actor,target,skill,nativeRelease);
                else if(NightmaresHammers.delayed(adapter)) NightmaresHammers.release(actor,target,skill,nativeRelease);
                else NightmaresLances.release(actor,target,skill,adapter,nativeRelease);
                return true;
            });
        } catch (InputDeclined ignored) {
            // The native held tick removes the exact ACI input and its modifiers.
            return false;
        } finally {
            nativeInput = null;
        }
    }
    private static final Map<Level,Coordination> COORDINATION=new WeakHashMap<>();
    private static final Map<String,Optional<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>>> COMBO_EFFECTS=new HashMap<>();
    private static final Set<String> BOSS_NAMESPACES=Set.of("tensura_neb","trnightmare"), BOSS_PATHS=Set.of("wither","ender_dragon","charybdis","elemental_colossus","orc_disaster","ifrit","ifrit_clone","supermassive_slime");
    private static final String ADMIN_DISABLED = "tensura_aci_admin_disabled";
    private static class State {int skillCursor;long next=0,nextEvolution=0,lastBuff=Long.MIN_VALUE,lastSample=Long.MIN_VALUE,nextMove=0; double previousHealth=Double.NaN,recentLoss=0; Cast cast; boolean failed; Policy.Profile profile=Policy.Profile.INSTINCTIVE; UUID opponent; final Specialization specialty=new Specialization(); final SpellDiscovery discovery=new SpellDiscovery(); final Map<String,Double> memory=new HashMap<>(); final Set<ResourceLocation> logged=new HashSet<>();}
    private record Cast(TickingSkill held,WeakReference<ManasSkillInstance> instance,ResourceLocation id,AciApi.Adapter adapter,WeakReference<LivingEntity> target,UUID owner,WeakReference<Level> level,long started,NativeSlot slot,Coordination.Reservation reservation,ProjectileSpells.Prepared prepared,SnakeEyeChannel.Channel gaze,FlameBreathChannel.Channel breath,GnomeStorm.Channel storm,WeakReference<LivingEntity> defenseFoe,WeakReference<Mob> pairedCaster){
        void finish(){finish(false);}
        void finish(boolean inLeaveCallback) {
            if (prepared != null) prepared.cancel();
            if(adapter==ScopedKindness.INPUT)ScopedKindness.end(held,inLeaveCallback);
            if(adapter instanceof ScopedInscribedBursts)ScopedInscribedBursts.retire(instance.get());
            if(adapter==SlayerArms.INPUT && target.get() instanceof Mob actor) SlayerModes.end(actor);
            if(pairedCaster!=null){Mob caster=pairedCaster.get();if(caster!=null)SlayerModes.end(caster);}
            // EntityLeaveLevelEvent can run within the section manager iterator. Revoke now,
            // but leave removal to the next breath tick or normal world unload.
            if(breath!=null)breath.stop(!inLeaveCallback);
            if(storm!=null)storm.end(!inLeaveCallback);
            if (gaze!=null) SnakeEyeChannel.finish(gaze,target.get());
            if(reservation!=null)reservation.release();
        }
    }
    private record Choice(ManasSkillInstance skill,AciApi.Adapter adapter,LivingEntity target,double score,NativeSlot slot,String discoveryKey){}
    private static boolean luminous(ResourceLocation id){return id.getNamespace().equals("tensura_neb")&&id.getPath().contains("luminous");}
    private static boolean addonMob(Mob e) {
        if (!Settings.nightmaresSubordinates || !NightmaresSupport.matched()) return false;
        if (NightmaresOgres.matches(e)) return true;
        String prefix="com.github.hvnbael.trnightmare.entity.angel.";
        String type=e.getClass().getName();
        if(!type.startsWith(prefix))return false;
        return switch(type.substring(prefix.length())){
            case "LesserAngelEntity","LesserFallenEntity","LesserPhantomEntity",
                 "GreaterAngelEntity","GreaterFallenEntity","GreaterPhantomEntity",
                 "ArchAngelEntity","ArchFallenEntity","ArchPhantomEntity" -> true;
            default -> false;
        };
    }
    private static boolean boss(Mob e){if(RaphaelBodies.selected(e))return false;var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());if(id==null)return true;return e instanceof IArenaBoss||id.getPath().contains("boss")||(BOSS_NAMESPACES.contains(id.getNamespace())&&!addonMob(e))||BOSS_PATHS.contains(id.getPath())||Settings.bossTypes.contains(id.toString())||id.getNamespace().equals("tensura")&&!e.getClass().getName().startsWith("io.github.manasmods.tensura.entity.monster.");}
    static boolean ordinaryMovementMob(Mob e){return !RaphaelBodies.matches(e)&&!boss(e);}
    private static boolean solarLane(AciApi.Adapter a){return a==SpiritStagSolarWave.INPUT||a==SpiritStagSolarBeam.INPUT;}
    private static boolean castEntity(Mob e,AciApi.Adapter a){
        return a==SpiritStagSolarWave.INPUT?SpiritStagSolarWave.actor(e):a==SpiritStagSolarBeam.INPUT?SpiritStagSolarBeam.actor(e):eligibleEntity(e);
    }
    static boolean operatorDisabled(Mob e){return e.getPersistentData().getBoolean(ADMIN_DISABLED);}
    private static boolean eligibleEntity(Mob e){
        if (operatorDisabled(e) || StockCastOwnership.blocksAci(e) || ScopedNativeAquaFrog.frog(e)) return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());if(id==null)return false;String name=id.toString();if(Settings.blocked.contains(name)||luminous(id))return false;
        if(RaphaelBodies.matches(e))return RaphaelBodies.link(e)!=null;
        var binding = AddonEntities.get(id);
        if(binding != null) return Settings.addonEntityBindings && e.getClass() == binding.type() && !boss(e) && owner(e) != null;
        if(addonMob(e) && !boss(e)) return owner(e)!=null;
        if(boss(e))return BossPolicy.allowed(Settings.bossAssist,Settings.bossTypes.contains(name),owner(e)!=null,false,false);
        return Settings.entities.contains(name)||Settings.namespaces.contains(id.getNamespace());
    }
    private static LivingEntity ownerEntity(Mob e){if(e instanceof OwnableEntity o&&o.getOwner()!=null)return o.getOwner();UUID id=owner(e);return id!=null&&e.level() instanceof ServerLevel l&&l.getEntity(id) instanceof LivingEntity target?target:null;}
    private static boolean hasComboEffect(LivingEntity t,String id){if(t==null)return false;var effect=COMBO_EFFECTS.computeIfAbsent(id,k->{try{return Optional.ofNullable(Effects.resolve(k));}catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return Optional.empty();}});return effect.isPresent()&&t.hasEffect(effect.get());}
    static UUID owner(Entity e){if(e instanceof OwnableEntity o&&o.getOwnerUUID()!=null)return o.getOwnerUUID();if(e instanceof LivingEntity l){var x=TensuraStorages.getExistenceFrom(l);if(x!=null){UUID temp=x.getTemporaryOwner();return temp!=null?temp:x.getPermanentOwner();}}return null;}
    static boolean friendly(Mob e,LivingEntity t){UUID o=owner(e),other=owner(t);if(t==e||e.isAlliedTo(t)||t.isAlliedTo(e))return true;if(o!=null&&(o.equals(t.getUUID())||o.equals(other)))return true;if(e.getUUID().equals(other))return true;var x=TensuraStorages.getExistenceFrom(e);var y=TensuraStorages.getExistenceFrom(t);if(x!=null&&x.isTargetNeutral(t.getUUID())||y!=null&&y.isTargetNeutral(e.getUUID()))return true;
        LivingEntity a=ownerEntity(e);return a!=null&&(a.isAlliedTo(t)||t.isAlliedTo(a));}
    private static boolean mobile(Mob e){if(!e.isAlive()||e.isRemoved()||e.isNoAi()||e instanceof TamableAnimal tame&&tame.isOrderedToSit()||e instanceof ISubordinate sub&&sub.isOrderedToSit())return false;var x=TensuraStorages.getExistenceFrom(e);return x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0;}
    private static final int OWNER_PROTECTION_TICKS = 100;
    private static final double OWNER_PROTECTION_DISTANCE_SQUARED = 24 * 24;

    private static LivingEntity nativeTarget(Mob actor, boolean bossMob) {
        LivingEntity current = actor.getTarget();
        if (current != null || bossMob) return current;

        var brain = actor.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT)) {
            return brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        }
        return null;
    }

    private static LivingEntity combatTarget(Mob actor, boolean bossMob) {
        LivingEntity current = nativeTarget(actor, bossMob);
        if (current != null || bossMob || AddonEntities.get(actor) != null || !Settings.ownerProtection) return current;
        LivingEntity owner = ownerEntity(actor);
        if (!targetInLevel(actor, owner) || actor.distanceToSqr(owner) > OWNER_PROTECTION_DISTANCE_SQUARED) return null;

        LivingEntity attacker = owner.getLastHurtByMob();
        int age = owner.tickCount - owner.getLastHurtByMobTimestamp();
        if (age < 0 || age > OWNER_PROTECTION_TICKS || !targetInLevel(actor, attacker)
                || actor.distanceToSqr(attacker) > OWNER_PROTECTION_DISTANCE_SQUARED
                || owner.distanceToSqr(attacker) > OWNER_PROTECTION_DISTANCE_SQUARED
                || !actor.canAttack(attacker)) return null;
        return hostileTarget(actor, attacker) ? attacker : null;
    }

    private static boolean targetInLevel(Mob actor, LivingEntity target) {
        return target != null && target.isAlive() && !target.isRemoved()
            && target.level() == actor.level() && !target.isSpectator();
    }

    private static boolean hostileTarget(Mob actor, LivingEntity target) {
        return targetInLevel(actor, target) && !target.hasInfiniteMaterials()
            && !friendly(actor, target) && actor.hasLineOfSight(target);
    }

    static boolean stillTargets(Mob actor,LivingEntity target) {
        return valid(actor,target,AciApi.Role.CONTROL);
    }

    static boolean eligibleDelayedAttack(Mob actor,LivingEntity target){
        return Settings.nightmaresMagic&&eligibleBaseDelayedAttack(actor,target);
    }
    static boolean eligibleBaseDelayedAttack(Mob actor,LivingEntity target){
        return Settings.enabled&&eligibleEntity(actor)&&mobile(actor)&&hostileTarget(actor,target);
    }

    private static boolean valid(Mob actor, LivingEntity target, AciApi.Role role) {
        if (!targetInLevel(actor, target)) return false;
        if (role == AciApi.Role.BUFF) return target == actor && !actor.isShiftKeyDown();
        if (role == AciApi.Role.HEAL) return friendly(actor, target) && target.getHealth() < target.getMaxHealth() * .75f;
        return hostileTarget(actor, target) && target == combatTarget(actor, boss(actor));
    }

    private static boolean ready(Mob e,ManasSkillInstance i,AciApi.Adapter a){int m=a.mode();
        if(a==ScopedExterminateRay.INPUT)return ScopedExterminateRay.candidate(e,i);
        if(a==ScopedHatefulShiver.INPUT)return ScopedHatefulShiver.candidate(e,i);
        if(a==ScopedZinthosMeditation.INPUT)return ScopedZinthosMeditation.candidate(e,i);
        if(a==ScopedZombieBreath.INPUT)return ScopedZombieBreath.candidate(e,i);
        if(a==ScopedAgniWave.INPUT)return ScopedAgniWave.candidate(e,i);
        if(a==ScopedPatienceFortitude.INPUT)return ScopedPatienceFortitude.candidate(e,i);
        if(a==ScopedSteelAxoHaki.INPUT)return ScopedSteelAxoHaki.candidate(e,i);
        if(a instanceof ScopedStarvedCorrosion)return ScopedStarvedCorrosion.candidate(e,i);
        if(a==ScopedWrathReactor.INPUT)return ScopedWrathReactor.candidate(e,i);
        if(a==ScopedMurderer.INPUT)return ScopedMurderer.candidate(e,e.getTarget(),i);
        if(a instanceof ScopedSoulAttacks soul&&!soul.permitted(e,i))return false;
        if(a==ScopedKindness.INPUT&&!ScopedKindness.permitted(e,i))return false;
        if(a==ScopedSoulPatience.INPUT&&!ScopedSoulPatience.nativePermission(e,i))return false;
        if(BlackLightningPress.stockOwns(e,i)||DirectCoercion.stockOwns(e,i)||(DirectVoiceCannon.stockOwns(e,i)&&(!DirectVoiceCannon.tracked(a)||!BladeTigerVoice.candidate(e,i)))
                ||StickyThreadPress.stockOwns(e,i)||NativeAdapters.stockOwnsMagicBarrier(e,i))return false;
        if (BlackLightningPress.tracked(a)) {
            if (!BlackLightningPress.enabled(e,i)) return false;
        } else if (DirectCoercion.tracked(a)) {
            if (!DirectCoercion.pollReady(e,i)) return false;
        } else if (!LegacyLanes.allows(i,a) && !VerifiedLanes.allows(e,i,a) && !LearnedFamilies.allows(e,i,a) && !AddonBindings.allows(e,i,a)) return false;
        if(StrengthPress.tracked(a)&&!StrengthPress.enabled(e,i)||HeavySlashPress.tracked(a)&&!Settings.heavySlash||a.projectile()&&!ProjectileSpells.enabled(e,i) || DirectVoiceCannon.tracked(a) && !DirectVoiceCannon.pollReady(e,i) || HeatWavePress.tracked(a) && !Settings.heatWave || SnakeEyeChannel.tracked(a) && !Settings.snakeEye && !SnakeEyeChannel.pinnedSkill(i) || StickyThreadPress.tracked(a) && !Settings.stickyThread)return false;
        if(RaphaelBodies.selected(e)&&!RaphaelBodies.candidate(i,a))return false;
        var binding=AddonEntities.get(e);
        if(binding!=null && (!(a instanceof StandardCast.Profile) || a.projectile() || DirectVoiceCannon.tracked(a) || DirectCoercion.tracked(a) || BlackLightningPress.tracked(a) || HeatWavePress.tracked(a) || SnakeEyeChannel.tracked(a) || StickyThreadPress.tracked(a)
            || (a.role()!=AciApi.Role.DAMAGE && a.role()!=AciApi.Role.HEAL && !AddonBindings.allows(e,i,a))
            || !binding.allows(e,i.getSkillId(),m)))return false;
        if(NightmaresOgres.matches(e)&&!NightmaresOgres.ownsSkillLane(i.getSkillId()))return false;if(i.shouldRemove()||m<0||m>=i.getModes()||i.onCoolDown(m)||!i.canInteractSkill(e)||!i.canActivateSkill(e,m))return false;
        if(a instanceof ScopedBattlewillHolds)return ScopedBattlewillHolds.candidate(e,i);
        if(a instanceof ScopedNativeMegiddo)return ScopedNativeMegiddo.candidate(e,i);
        if(a instanceof ScopedArkTwin)return ScopedArkTwin.candidate(e,i);
        if(ScopedNativeSummons.owns(a))return ScopedNativeSummons.candidate(e,i);
        if(a==ScopedWoeRest.INPUT)return ScopedWoeRest.candidate(e,i);
        if(a==ScopedWoeHeavyHeart.INPUT)return ScopedWoeHeavyHeart.candidate(e,i);
        if(a==ScopedPiercingBlood.INPUT)return ScopedPiercingBlood.candidate(e,i);
        if(a==ScopedFrostBlizzard.INPUT)return ScopedFrostBlizzard.candidate(e,i);
        if(a==ScopedFoxSpecialties.ISOLATION)return ScopedFoxSpecialties.candidate(ScopedFoxSpecialties.ISOLATION,e,i);
        if(a==ScopedEscapeAnchor.INPUT)return ScopedEscapeAnchor.candidate(e,i); // Genuine native free return.
        if(!(i.getSkill() instanceof TensuraSkill s))return false;var x=TensuraStorages.getExistenceFrom(e);double mp=s.getMagiculeCost(e,i,m),ap=s.getAuraCost(e,i,m);return x!=null&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&Double.isFinite(mp)&&Double.isFinite(ap)&&mp>=0&&ap>=0&&x.getMagicule()>=mp&&x.getAura()>=ap;}
    private static boolean affordable(Mob e,LivingEntity t,ManasSkillInstance i,AciApi.Adapter a){if(a==ScopedFoxSpecialties.ISOLATION)return t==e&&ScopedFoxSpecialties.candidate(ScopedFoxSpecialties.ISOLATION,e,i);if(a==ScopedPiercingBlood.INPUT)return t==e.getTarget()&&ScopedPiercingBlood.candidate(e,i);if(a==ScopedFrostBlizzard.INPUT)return t==e.getTarget()&&ScopedFrostBlizzard.candidate(e,i);if(a instanceof ScopedBlackStorms)return ScopedBlackStorms.aim(e,t,i);if(a instanceof ScopedBattlewillHolds)return ScopedBattlewillHolds.candidate(e,i);if(!(i.getSkill() instanceof TensuraSkill skill))return false;var x=TensuraStorages.getExistenceFrom(e);return x!=null&&TacticalPolicy.affordable(a.estimatedMagiculeCost(e,t,i,skill.getMagiculeCost(e,i,a.mode())),skill.getAuraCost(e,i,a.mode()),x.getMagicule(),x.getAura());}
    private static void aim(Mob e,LivingEntity t){if(t==e){e.setXRot(-90f);}else{e.lookAt(Anchor.EYES,t.getEyePosition());e.setYHeadRot(e.getYRot());}}
    private static boolean aimCheck(Mob actor, LivingEntity target, ManasSkillInstance skill, AciApi.Adapter adapter) {
        if(adapter instanceof NightmareBanishmentChannels b){
            if(!b.eligible(actor,target,skill))return false;
            aim(actor,target);return true;
        }
        if(adapter instanceof NightmareChargedReleases charged){
            if(!charged.eligible(actor,target,skill))return false;
            aim(actor,target);
            return true;
        }
        if(adapter instanceof NightmareThresholdChants chant){
            if(!chant.eligible(actor,target,skill))return false;
            aim(actor,target);
            return true;
        }
        if(adapter==ScopedKindness.INPUT)return adapter.eligible(actor,target,skill);
        if(adapter==ScopedHiddenVoid.INPUT)return adapter.eligible(actor,target,skill);
        if(adapter instanceof ScopedFurnaceRecovery)return adapter.eligible(actor,target,skill);
        if(adapter instanceof NightmareStatePress r)return r.eligible(actor,target,skill);
        if(adapter instanceof ScopedEarnedPress)return adapter.eligible(actor,target,skill);
        if(adapter instanceof ScopedLilithRestoration)return adapter.eligible(actor,target,skill);
        if(adapter==ScopedHatefulShiver.INPUT)return ScopedHatefulShiver.aim(actor,target,skill);
        if(adapter==ScopedZinthosMeditation.INPUT)return ScopedZinthosMeditation.aim(actor,target,skill);
        if(adapter==ScopedZombieBreath.INPUT)return ScopedZombieBreath.aim(actor,target,skill);
        if(adapter==ScopedAgniWave.INPUT)return target==actor.getTarget()&&ScopedAgniWave.candidate(actor,skill);
        if(adapter==ScopedPatienceFortitude.INPUT)return target==actor&&ScopedPatienceFortitude.candidate(actor,skill);
        if(adapter==ScopedSteelAxoHaki.INPUT)return adapter.eligible(actor,target,skill);
        if(adapter instanceof ScopedStarvedCorrosion)return adapter.eligible(actor,target,skill); // Radial, no native aim input.
        if(adapter==ScopedWrathReactor.INPUT)return target==actor&&ScopedWrathReactor.candidate(actor,skill);
        if(adapter instanceof ScopedAscensionHalo)return ScopedAscensionHalo.aim(actor,target,skill);
        if(adapter instanceof ScopedSpiritUnion union)return union.eligible(actor,target,skill);
        if(adapter==ScopedSlothRest.INPUT)return ScopedSlothRest.INPUT.eligible(actor,target,skill);
        if(adapter==ScopedMysticCounter.INPUT)return ScopedMysticCounter.aim(actor,target,skill);
        if(adapter==ScopedCaptivator.UNVEIL)return adapter.eligible(actor,target,skill);
        if(adapter==ScopedMysticFixation.INPUT)return ScopedMysticFixation.aim(actor,target,skill);
        if(adapter instanceof ScopedNightmareBodies)return ScopedNightmareBodies.aim(actor,target,skill);
        if(adapter==ScopedCometAzur.INPUT)return ScopedCometAzur.aim(actor,target,skill);
        if(adapter instanceof ScopedHazyPetals)return ScopedHazyPetals.aim(actor,target,skill);
        if(adapter instanceof ScopedNativeBladeDashes)return ScopedNativeBladeDashes.aim(actor,target,skill);
        if(adapter instanceof ScopedDarknessPair d)return d.eligible(actor,target,skill);
        if(adapter==ScopedTempoField.INPUT)return ScopedTempoField.INPUT.eligible(actor,target,skill);
        if(adapter==ScopedTimeAccelerate.INPUT)return ScopedTimeAccelerate.INPUT.eligible(actor,target,skill);
        if(adapter instanceof ScopedGracePulses g)return g.eligible(actor,target,skill);
        if(adapter instanceof ScopedGraceZones g)return g.aim(actor,target,skill);
        if(adapter==ScopedIceEagles.INPUT)return ScopedIceEagles.aim(actor,target,skill);
        if(adapter instanceof ScopedLegacyIceDragon)return ScopedLegacyIceDragon.aim(actor,target,skill);
        if(adapter==ScopedCoreCube.INPUT)return ScopedCoreCube.aim(actor,target,skill);
        if(adapter==ScopedThunderOrb.INPUT)return ScopedThunderOrb.aim(actor,target,skill);
        if(adapter instanceof ScopedChargeLances)return ScopedChargeLances.aim(actor,target,skill);
        if(adapter==ScopedWoeHeavyHeart.INPUT){if(!adapter.eligible(actor,target,skill))return false;aim(actor,target);return true;}
        if(adapter instanceof ScopedNativeSevererBlade r){
            if(!r.eligible(actor,target,skill))return false;
            aim(actor,target);return ScopedNativeSevererBlade.aim(r,actor,target,skill);
        }
        if(adapter instanceof ScopedNativeMegiddo r){
            if(!r.eligible(actor,target,skill))return false;
            aim(actor,target);return ScopedNativeMegiddo.aim(r,actor,target,skill);
        }
        if(adapter==ScopedLiquidizePillar.INPUT){
            if(target!=actor.getTarget()||!ScopedLiquidizePillar.candidate(actor,skill))return false;
            aim(actor,target);return ScopedLiquidizePillar.aim(actor,target,skill);
        }
        if(adapter==ScopedRisingDragon.INPUT)return ScopedRisingDragon.aim(actor,target,skill);
        if(adapter instanceof ScopedKillingArts)return ScopedKillingArts.aim(actor,target,skill);
        if(adapter==ScopedSwallowReturn.INPUT)return ScopedSwallowReturn.aim(actor,target,skill);
        if(adapter==ScopedTriskelionPurification.INPUT)return ScopedTriskelionPurification.aim(actor,target,skill);
        if(adapter==ScopedBenediction.INPUT)return target==actor&&ScopedBenediction.candidate(actor,skill);
        if(adapter==ScopedFireChantBeam.CANNON)return ScopedFireChantBeam.aim(actor,target,skill);
        if(adapter instanceof ScopedArkTwin)return ScopedArkTwin.aim(actor,target,skill);
        if(adapter instanceof ScopedMoonNightBlade)return ScopedMoonNightBlade.aim(actor,target,skill);
        if(adapter instanceof ScopedBattlewillMotion){
            if(target!=actor.getTarget()||!ScopedBattlewillMotion.candidate(actor,skill))return false;
            aim(actor,target); // same temporary native look operation; the provider still performs its real ray
            return ScopedBattlewillMotion.aim(actor,target,skill);
        }
        if(adapter instanceof ScopedBlackStorms)return ScopedBlackStorms.aim(actor,target,skill);
        if(adapter instanceof ScopedBlizzardFields)return actor.getTarget()==target&&ScopedBlizzardFields.candidate(actor,skill);
        if(adapter instanceof ScopedFlameJails)return ScopedFlameJails.aim(actor,target,skill);
        if(adapter instanceof ScopedAspectualJails)return ScopedAspectualJails.aim(actor,target,skill);
        if(adapter==ScopedChargedFlight.INPUT)return ScopedChargedFlight.INPUT.eligible(actor,target,skill);
        if(adapter==ScopedMolecularControl.INPUT)return ScopedMolecularControl.INPUT.eligible(actor,target,skill);
        if(adapter instanceof ScopedCoreFlight r)return r.eligible(actor,target,skill);
        if(adapter==ScopedFoxSpecialties.ISOLATION){
            if(!adapter.eligible(actor,target,skill))return false;
            aim(actor,actor);return true;
        }
        if(adapter==ScopedFoxSpecialties.ANALYSIS)return ScopedFoxSpecialties.aim(actor,target,skill);
        if(adapter==ScopedFoxHellSniper.INPUT)return ScopedFoxHellSniper.aim(actor,target,skill);
        if(ScopedCoreThunder.tracked(adapter))return ScopedCoreThunder.aim(actor,target,skill);
        if(adapter instanceof ScopedCoreMusician r)return r.aim(actor,target,skill);
        if(adapter instanceof ScopedNativeShields)return ScopedNativeShields.aim(actor,target,skill);
        if(adapter==ScopedWindTornado.INPUT)return ScopedWindTornado.aim(actor,target,skill);
        if(adapter instanceof ScopedCoreBeams)return ScopedCoreBeams.aim(actor,target,skill);
        if(adapter instanceof ScopedInscribedBursts r)return r.aim(actor,target,skill);
        if(adapter==ScopedPlantTrap.INPUT)return ScopedPlantTrap.INPUT.aim(actor,target,skill);
        if(adapter==ScopedSearchEnemy.INPUT)return target==actor&&ScopedSearchEnemy.candidate(actor,skill);
        if(adapter instanceof ScopedCoreClouds)return ScopedCoreClouds.aim(actor,target,skill);
        if(adapter==XzsHeatBlade.INPUT)return XzsHeatBlade.aim(actor,target,skill);
        if(adapter instanceof ScopedNativeCleaves)return ScopedNativeCleaves.aim(actor,target,skill);
        if(adapter==ScopedMysticHarden.INPUT)return ScopedMysticHarden.aim(actor,target,skill);
        if(adapter==ScopedMysticConstantHealth.INPUT)return target==actor&&ScopedMysticConstantHealth.candidate(actor,skill);
        if(adapter==ScopedPrismaticFracture.INPUT)return ScopedPrismaticFracture.aim(actor,target,skill);
        if(adapter==ScopedNativeLightVolley.SOLAR)return ScopedNativeLightVolley.aim(actor,target,skill);
        if(adapter instanceof ScopedCoreSpikes)return ScopedCoreSpikes.aim(actor,target,skill);
        if(adapter instanceof ScopedFireWalls)return ScopedFireWalls.aim(actor,target,skill);
        double range = adapter.range(actor, skill);
        if (!Double.isFinite(range) || range <= 0 || range > 64 || actor.distanceTo(target) > range
                || !adapter.eligible(actor, target, skill)) return false;
        if(adapter==WingedCatCover.INPUT)return true; // Self-only native release, no rotation or navigation takeover.
        if(adapter instanceof ScopedSoulOffense)return ScopedSoulOffense.aim(actor,target,skill);
        if(adapter==ScopedEscapeAnchor.INPUT)return true; // Native anchor is placed at the caster eye position.
        if(adapter==ScopedExplosionField.INPUT)return ScopedExplosionField.aim(actor,target,skill);
        if(adapter==ScopedMarionette.INPUT)return ScopedMarionette.aim(actor,target,skill);
        if(adapter==ScopedMudHands.INPUT)return ScopedMudHands.aim(actor,target,skill);
        if(adapter==ScopedMagmaSurge.INPUT)return ScopedMagmaSurge.aim(actor,target,skill);
        if(adapter==ScopedSwipe.INPUT)return ScopedSwipe.aim(actor,target,skill);
        if(adapter==ScopedChainExplosion.INPUT)return ScopedChainExplosion.aim(actor,target,skill);
        if(ScopedNativeSummons.owns(adapter))return ScopedNativeSummons.aim(actor,target,skill);
        if(adapter instanceof ScopedEarthConstructs)return ScopedEarthConstructs.aim(actor,target,skill);
        if(adapter instanceof ScopedNativeAuraVolleys)return ScopedNativeAuraVolleys.aim(actor,target,skill);
        if(adapter==WingedCatBlink.INPUT)return WingedCatBlink.aim(actor,target,skill);
        if(adapter==DragonDashes.INPUT)return DragonDashes.aim(actor,target,skill);
        if(adapter==SchoolControl.INPUT)return SchoolControl.aim(actor,target,skill);
        if(adapter==ScopedNativeMindPress.INPUT)return ScopedNativeMindPress.aim(actor,target,skill);
        if(adapter==ScopedNativeDominance.INPUT)return ScopedNativeDominance.aim(actor,target,skill);
        if(adapter==SchoolBursts.INPUT)return SchoolBursts.aim(actor,target,skill);
        if(adapter==SchoolShots.INPUT)return SchoolShots.aim(actor,target,skill);
        if(adapter==ScopedChantedSteel.INPUT)return ScopedChantedSteel.aim(actor,target,skill);
        if(adapter instanceof ScopedMerlinPress)return ScopedMerlinPress.aim(actor,target,skill);
        if(adapter instanceof ScopedTimedControl)return ScopedTimedControl.aim(actor,target,skill);
        if(adapter instanceof ScopedTennoPress)return ScopedTennoPress.aim(actor,target,skill);
        if(adapter==ScopedCoreInstantMove.INPUT)return ScopedCoreInstantMove.aim(actor,target,skill);
        if(adapter instanceof ScopedOrpheusStrikes r)return r.aim(actor,target,skill);
        if(adapter==ScopedThousandCuts.INPUT)return ScopedThousandCuts.aim(actor,target,skill);
        if(adapter==ScopedNightmareCleaveBody.INPUT)return ScopedNightmareCleaveBody.aim(actor,target,skill);
        if(adapter instanceof ScopedBattlewillStrikes)return ScopedBattlewillStrikes.aim(actor,target,skill);
        if(adapter instanceof ScopedBattlewill)return ScopedBattlewill.aim(actor,target,skill);
        if(AscensionBlood.observed(adapter))return AscensionBlood.areaAim(actor,target,skill);
        if(adapter instanceof ScopedCoreRadial)return ScopedCoreRadial.aim(actor,target,skill);
        if(GrimoireBursts.tracked(adapter))return GrimoireBursts.aim(actor,target,skill,adapter.mode());
        if(adapter==ScopedWoodFields.INPUT)return ScopedWoodFields.aim(actor,target,skill);
        if(adapter==ScopedRequip.INPUT)return ScopedRequip.aim(actor,target,skill);
        if(adapter==ScopedLumin.INPUT)return ScopedLumin.aim(actor,target,skill);
        if(adapter==ScopedPaper.INPUT)return ScopedPaper.aim(actor,target,skill);
        if(adapter instanceof ScopedTimeReactions)return target==actor&&ScopedTimeReactions.candidate(actor,skill);
        if(adapter==ScopedCrystalPillar.INPUT)return target==actor.getTarget()&&ScopedCrystalPillar.candidate(actor,skill);
        if(adapter==ScopedHeavenDrop.INPUT)return ScopedHeavenDrop.aim(actor,target,skill);
        if(adapter==ScopedSwordHorn.INPUT)return ScopedSwordHorn.aim(actor,target,skill);
        if(adapter instanceof ScopedCorpseRites)return ScopedCorpseRites.aim(actor,target,skill);
        if(adapter==ScopedNuclearCollapse.INPUT)return ScopedNuclearCollapse.aim(actor,target,skill);
        if(adapter==ScopedNuclearFlame.INPUT)return ScopedNuclearFlame.aim(actor,target,skill);
        if(adapter==ScopedStickyCharge.INPUT)return ScopedStickyCharge.aim(actor,target,skill);
        if(adapter==ScopedBlastStep.INPUT)return ScopedBlastStep.aim(actor,target,skill);
        if(adapter==ScopedSkyDash.INPUT)return ScopedSkyDash.aim(actor,target,skill);
        if(adapter==ScopedShadowBinding.INPUT)return ScopedShadowBinding.aim(actor,target,skill);
        if(adapter==ScopedMentalTaunt.INPUT)return ScopedMentalTaunt.aim(actor,target,skill);
        if(adapter==ScopedTuskNails.INPUT)return ScopedTuskNails.aim(actor,target,skill);
        if(adapter==ScopedSunCircle.INPUT)return ScopedSunCircle.aim(actor,target,skill);
        if(adapter==ScopedExterminateRay.INPUT)return ScopedExterminateRay.aim(actor,target,skill);
        if(adapter==ScopedBrilliantFlame.INPUT)return ScopedBrilliantFlame.aim(actor,target,skill);
        if(adapter==ScopedMeltdownerBeam.INPUT)return ScopedMeltdownerBeam.aim(actor,target,skill);
        if(adapter==ScopedChainReaction.INPUT)return ScopedChainReaction.aim(actor,target,skill);
        if(adapter==ScopedAnnihilationBloom.INPUT)return ScopedAnnihilationBloom.aim(actor,target,skill);
        if(adapter==ScopedTime.INPUT)return ScopedTime.aim(actor,target,skill);
        if(adapter instanceof ScopedSkySupport)return ScopedSkySupport.aim(actor,target,skill);
        if(adapter instanceof ScopedCoreIsolation)return adapter==ScopedCoreIsolation.adapter(skill)&&target==actor&&ScopedCoreIsolation.candidate(actor,skill);
        if(adapter==ScopedDarkChi.INPUT)return ScopedDarkChi.aim(actor,target,skill);
        if(adapter==ScopedDevour.INPUT)return ScopedDevour.aim(actor,target,skill);
        if(adapter==ScopedHaemalCrown.INPUT)return ScopedHaemalCrown.aim(actor,target,skill);
        if(adapter==ScopedCrimsonThorns.INPUT)return ScopedCrimsonThorns.aim(actor,target,skill);
        if(adapter==ScopedPiercingBlood.INPUT)return ScopedPiercingBlood.aim(actor,target,skill);
        if(adapter instanceof ScopedBloodTechniques)return ScopedBloodTechniques.aim(actor,target,skill);
        if(adapter instanceof ScopedLavaAssault)return ScopedLavaAssault.aim(actor,target,skill);
        if(NightmaresQueuedFields.experiment(adapter))return NightmaresQueuedFields.aim(actor,target,skill);
        if(adapter==ScopedPoisonSweeps.INPUT)return ScopedPoisonSweeps.aim(actor,target,skill);
        if(adapter==SchoolZones.INPUT)return SchoolZones.aim(actor,target,skill);
        if(adapter==ScopedMoldings.INPUT)return ScopedMoldings.aim(actor,target,skill);
        if(adapter==SlayerGravityCones.INPUT)return SlayerGravityCones.aim(actor,target,skill);
        if(adapter==SlayerSteps.INPUT)return SlayerSteps.aim(actor,target,skill);
        if(adapter==SlayerCoatings.INPUT)return SlayerCoatings.aim(actor,target,skill);
        if(adapter==ScopedGravityGodOrbit.INPUT)return ScopedGravityGodOrbit.aim(actor,target,skill);
        if(adapter==ScopedGravitySingularity.INPUT)return ScopedGravitySingularity.aim(actor,target,skill);
        if(adapter==ScopedDevilZeroth.INPUT)return ScopedDevilZeroth.aim(actor,target,skill);
        if(adapter==SlayerZones.INPUT)return SlayerZones.aim(actor,target,skill);
        if(adapter==ScopedArcaneBeams.INPUT)return ScopedArcaneBeams.aim(actor,target,skill);
        if(adapter==ScopedSkyCyclones.INPUT)return ScopedSkyCyclones.aim(actor,target,skill);
        if(adapter==ScopedSlayerStrikeMarks.INPUT)return ScopedSlayerStrikeMarks.aim(actor,target,skill);
        if(adapter==SlayerBursts.INPUT)return SlayerBursts.aim(actor,target,skill);
        if(adapter==SlayerLines.INPUT)return SlayerLines.aim(actor,target,skill);
        if(adapter==SlayerSlams.INPUT)return SlayerSlams.aim(actor,target,skill);
        if(adapter==SlayerRushes.INPUT)return SlayerRushes.aim(actor,target,skill);
        if(adapter==SlayerHolds.INPUT)return SlayerHolds.aim(actor,target,skill);
        if(adapter==DemonChannels.INPUT)return DemonChannels.aim(actor,target,skill);
        if(adapter==SpiritStagSolarWave.INPUT)return SpiritStagSolarWave.aim(actor,target,skill);
        if(adapter==ScopedDragonLightning.INPUT)return ScopedDragonLightning.aim(actor,target,skill);
        if(adapter instanceof ScopedSoulAttacks soul)return soul.aim(actor,target,skill);
        if(adapter instanceof ScopedProjection p)return p.aim(actor,target,skill);
        if(adapter instanceof ScopedBlasterPress blaster)return blaster.aim(actor,target,skill);
        if(adapter instanceof ScopedHuntPress hunt)return hunt.aim(actor,target,skill);
        if(adapter instanceof ScopedCreationRocks rock)return rock.aim(actor,target,skill);
        if(adapter instanceof ScopedElectricSpear spear)return spear.aim(actor,target,skill);
        if(adapter==ScopedDivineSaiga.INPUT)return ScopedDivineSaiga.aim(actor,target,skill);
        if(adapter instanceof ScopedAddonRadial r)return r.eligible(actor,target,skill);
        if(adapter instanceof ScopedNightmareRadial n)return n.eligible(actor,target,skill);
        if(adapter instanceof ScopedCommandment c)return c.eligible(actor,target,skill);
        if (GravitySelf.tracked(adapter)||StrengthPress.tracked(adapter)) return target == actor;
        if (GravityArea.tracked(adapter)) return true; // Stationary caster-centered native field: no aim input.
        if (adapter instanceof NativeRecoveryPulses) return true; // native area pulse, not an aim operation
        if (NightmaresSupport.channelHeal(adapter)) return target == actor || target == ownerEntity(actor);
        if (adapter.sneakToHealOwner()) {
            if (adapter.role() != AciApi.Role.HEAL || (target != actor && target != ownerEntity(actor))) return false;
            actor.setShiftKeyDown(target != actor);
        }
        if (target == actor && adapter.faceFoeForSelf()) {
            var foe = combatTarget(actor, boss(actor));
            if (!hostileTarget(actor, foe)) return false;
            aim(actor, foe);
        } else {
            aim(actor, target);
        }
        LivingEntity ray = adapter.select(actor, skill);
        if (target == actor) return (adapter.role() == AciApi.Role.HEAL || adapter.role() == AciApi.Role.BUFF) && ray == null;
        return ray == target;
    }

    private record CastInput(float yaw, float pitch, float head, boolean sneak) {
        CastInput(Mob actor) { this(actor.getYRot(), actor.getXRot(), actor.getYHeadRot(), actor.isShiftKeyDown()); }
        void restore(Mob actor, AciApi.Adapter adapter) {
            actor.setYRot(yaw);
            actor.setXRot(pitch);
            actor.setYHeadRot(head);
            if (adapter.sneakToHealOwner() && actor.isShiftKeyDown() != sneak) actor.setShiftKeyDown(sneak);
        }
    }

    private static boolean checkPreserveAim(Mob actor, LivingEntity target, ManasSkillInstance skill, AciApi.Adapter adapter) {
        var input = new CastInput(actor);
        try {
            return aimCheck(actor, target, skill, adapter);
        } finally {
            input.restore(actor, adapter);
        }
    }

    private static LivingEntity healingTarget(Mob actor, LivingEntity owner, ManasSkillInstance skill, AciApi.Adapter adapter, Coordination board, long now) {
        if(adapter instanceof NativeRecoveryPulses route)return route.pick(actor,skill);
        if (!adapter.selfOnly() && valid(actor, owner, AciApi.Role.HEAL)
                && owner.getHealth() / owner.getMaxHealth() < actor.getHealth() / actor.getMaxHealth()
                && (board == null || !board.healingReserved(owner.getUUID(), actor.getUUID(), now,
                    1 - owner.getHealth() / owner.getMaxHealth() > .65))
                && actor.hasLineOfSight(owner) && affordable(actor, owner, skill, adapter)
                && checkPreserveAim(actor, owner, skill, adapter)) return owner;
        return actor;
    }
    static DecisionBudget.Snapshot stats(ServerLevel level) {
        long now = level.getServer().getTickCount();
        return BUDGETS.computeIfAbsent(level, key -> new DecisionBudget(now)).snapshot(now);
    }

    private static boolean due(Mob actor, long now) {
        long cohort = actor.getId() * 0x9E3779B97F4A7C15L ^ (now / (Settings.interval * 4L)) * 0xD1B54A32D192ED03L;
        cohort ^= cohort >>> 32;
        return Math.floorMod(now % Settings.interval + Math.floorMod(cohort, Settings.interval), Settings.interval) == 0;
    }

    public static void tick(Mob e){if(ScopedBlastStep.prioritized(e)||ScopedCorpseRites.marked(e)||!(e.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;long now=level.getGameTime();if(!due(e,now)||SpellcraftPriority.blocks(e))return;
        if(SlayerModes.pending(e)){
            var running=STATES.get(e);
            if(running==null || running.cast==null || (running.cast.adapter!=SlayerArms.INPUT && running.cast.pairedCaster==null))SlayerModes.end(e);
        }
        long tick=level.getServer().getTickCount(), started=0;
        DecisionBudget budget=null;
        
        State s=null;try{boolean solarOnly=SpiritStagSolarWave.actor(e)||SpiritStagSolarBeam.actor(e);boolean allowed=Settings.enabled&&(solarOnly||eligibleEntity(e))&&mobile(e);boolean owns=ExtraToggles.owns(e);if(!allowed){if(owns){var st=SkillAPI.getSkillsFrom(e);if(st!=null)ExtraToggles.reconcile(e,st,false,false);}return;}boolean bossMob=boss(e), bridged=AddonEntities.get(e)!=null||RaphaelBodies.selected(e);LivingEntity enemy=combatTarget(e,bossMob);boolean fighting=hostileTarget(e,enemy);if(bossMob&&!fighting&&!owns)return;boolean needsHeal=e.getHealth()<e.getMaxHealth()*.75f;
            LivingEntity o=ownerEntity(e);needsHeal|=o!=null&&valid(e,o,AciApi.Role.HEAL)&&e.hasLineOfSight(o);
            if(!owns&&!fighting&&!needsHeal&&(!(Settings.progression||Settings.skillEvolution)||Math.floorMod(now+e.getId(),200)>=Settings.interval))return;
            var allowance=BUDGETS.computeIfAbsent(level,k->new DecisionBudget(tick));
            if(!allowance.take(tick,Settings.budget,Settings.decisionBudgetMicros))return;
            budget=allowance;started=System.nanoTime();
            var storage=SkillAPI.getSkillsFrom(e);if(storage==null)return;s=STATES.computeIfAbsent(e,k->new State());if(s.failed){if(owns)ExtraToggles.reconcile(e,storage,false,false);return;}if(now<s.next)return;
            if(s.cast!=null){if(storage.getHeldSkills().contains(s.cast.held))return;if(s.cast.adapter==ScopedSkyDash.INPUT)ScopedSkyDash.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedShadowBinding.INPUT)ScopedShadowBinding.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedMentalTaunt.INPUT)ScopedMentalTaunt.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedBrilliantFlame.INPUT)ScopedBrilliantFlame.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedExterminateRay.INPUT)ScopedExterminateRay.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedTuskNails.INPUT)ScopedTuskNails.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedChainExplosion.INPUT)ScopedChainExplosion.finish(e);if(s.cast.adapter==ScopedSwipe.INPUT)ScopedSwipe.finish(e);if(s.cast.adapter==ScopedPiercingBlood.INPUT)ScopedPiercingBlood.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedZinthosMeditation.INPUT)ScopedZinthosMeditation.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedHatefulShiver.INPUT)ScopedHatefulShiver.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedZombieBreath.INPUT)ScopedZombieBreath.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedAgniWave.INPUT)ScopedAgniWave.finish(e);if(s.cast.adapter==ScopedPatienceFortitude.INPUT)ScopedPatienceFortitude.finish(e);if(s.cast.adapter instanceof ScopedStarvedCorrosion)ScopedStarvedCorrosion.finish(e);if(s.cast.adapter==ScopedSteelAxoHaki.INPUT)ScopedSteelAxoHaki.finish(e);if(s.cast.adapter==ScopedWrathReactor.INPUT)ScopedWrathReactor.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedFrostBlizzard.INPUT)ScopedFrostBlizzard.finish(e);if(s.cast.adapter==ScopedMysticHarden.INPUT)ScopedMysticHarden.finish(e);if(s.cast.adapter==ScopedMysticConstantHealth.INPUT)ScopedMysticConstantHealth.finish(e);if(s.cast.adapter==ScopedNativeMegiddo.PREPARE)ScopedNativeMegiddo.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedLiquidizePillar.INPUT)ScopedLiquidizePillar.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedBenediction.INPUT)ScopedBenediction.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedFireChantBeam.CANNON)ScopedFireChantBeam.finish(e,s.cast.instance.get());if(s.cast.adapter instanceof ScopedArkTwin)ScopedArkTwin.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedMoonNightBlade.MOON)ScopedMoonNightBlade.finish(e,s.cast.instance.get());if(s.cast.adapter instanceof ScopedBattlewillMotion)ScopedBattlewillMotion.finish(e,s.cast.instance.get());if(s.cast.adapter instanceof ScopedBlackStorms)ScopedBlackStorms.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedExplosionField.INPUT)ScopedExplosionField.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedMarionette.INPUT)ScopedMarionette.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedMudHands.INPUT)ScopedMudHands.finish(e,s.cast.instance.get());if(s.cast.adapter instanceof ScopedEarthConstructs)ScopedEarthConstructs.finish(e,s.cast.instance.get());if(s.cast.adapter instanceof ScopedNativeAuraVolleys)ScopedNativeAuraVolleys.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedEscapeAnchor.INPUT)ScopedEscapeAnchor.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedFoxSpecialties.ANALYSIS)ScopedFoxSpecialties.finish(e,s.cast.instance.get());if(s.cast.adapter==ScopedFoxHellSniper.INPUT)ScopedFoxHellSniper.finishHold(e,s.cast.instance.get());if(s.cast.adapter==DemonChannels.INPUT)DemonChannels.finishGok(e,s.cast.instance.get());if(s.cast.adapter==ScopedNativeLightVolley.SOLAR)ScopedNativeLightVolley.finishPreparation(e,s.cast.instance.get());if(s.cast.adapter==ScopedBloodTechniques.DISCS||s.cast.adapter==ScopedBloodTechniques.METEOR)ScopedBloodTechniques.finishPreparation(e,s.cast.instance.get());if(s.cast.adapter.projectile()&&ScopedCutShots.isCannon(s.cast.instance.get()))ScopedCutShots.finishCharge(e,s.cast.instance.get());if(s.cast.adapter==SpiderCarapace.INPUT)SpiderCarapace.finish(e,s.cast.instance.get(),s.cast.held);finishComet(s.cast,e,s.cast.held);finishNightmarePhoton(s.cast,e,s.cast.held);if(s.cast.adapter==ScopedThousandCuts.INPUT)ScopedThousandCuts.finish(e,s.cast.instance.get(),s.cast.held.getDuration());if(s.cast.adapter instanceof ScopedHazyPetals)ScopedHazyPetals.finish(e,s.cast.instance.get());s.cast.finish();s.cast=null;}
            if(ScopedWrathReactor.atRisk(e))return; // Let stock NPC AI, not another ACI cast, consume native Rampage.
            if(!storage.getHeldSkills().isEmpty()||ScopedAspectualJails.busy(e)||ScopedFlameJails.busy(e)||ScopedBlizzardFields.busy(e)||ScopedWindTornado.busy(e)||ScopedChargeLances.busy(e)||ScopedNativeLightVolley.busy(e)||ScopedBloodTechniques.busy(e)||ScopedThunderOrb.busy(e)||ArcaneSenseToggles.carryingAnalyst(e)||DragonForceModes.carrying(e)||DemonChannels.busy(e)||ScopedFireWalls.busy(e)||SlayerHolds.busy(e)||SlayerLines.busy(e)||SlayerBursts.busy(e)||ScopedDevilZeroth.busy(e)||ScopedGravitySingularity.busy(e)||ScopedGravityGodOrbit.busy(e)||ScopedSwordHorn.busy(e)||GrimoireBursts.darkCrashBusy(e)||SlayerZones.busy(e)||SlayerGravityCones.busy(e)||SchoolControl.busy(e)||SchoolBursts.busy(e))return;s.next=now+Settings.interval;
            if(fighting&&!bossMob&&!bridged&&Settings.slayerMaintenance&&Settings.nightmaresMagic&&StockCastOwnership.pinnedPair()&&SlayerAppetiteMaintenance.act(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&Settings.environmentalAppetites&&Settings.nightmaresMagic&&StockCastOwnership.pinnedPair()&&EnvironmentalAppetites.act(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&ScopedPrideCopy.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&CoreRegenerationStances.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&CoreReverserPulse.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&NightmareDefenseStances.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&ScopedMysticDefenses.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&MysticismElementalToggles.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&TrAddonResistances.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&StarlightNativeStances.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&AddonStudyToggles.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&FoxStances.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&ScopedCorePaidDodge.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&ArcaneSenseToggles.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&AscensionMaintenance.start(e,enemy,storage))return;
            if(fighting&&!bossMob&&!bridged&&DragonForceModes.start(e,enemy,storage))return;
            if(owns&&(!fighting||!Settings.extraSkills||bossMob)){if(ExtraToggles.reconcile(e,storage,false,false))return;}
            if(fighting&&!bossMob&&!bridged&&!NightmaresOgres.matches(e)&&Settings.extraSkills&&!needsHeal&&ExtraToggles.reconcile(e,storage,true,true)){s.next=now+40;return;}
            if(!fighting&&!needsHeal){if(enemy!=null&&enemy.isAlive())return;if(!bossMob&&!bridged&&!addonMob(e)&&!ProgressionIntegrity.quarantined(e)&&(Settings.progression||Settings.skillEvolution)&&now>=s.nextEvolution){s.nextEvolution=now+200;if(Settings.skillEvolution&&SkillEvolution.attempt(e,storage)){if(Settings.debug)LOG.log(System.Logger.Level.INFO,"ACI registered skill evolution requested for "+e.getUUID());return;}
                if (Settings.progression) {
                    boolean changed = ModList.get().isLoaded("tensura_nef") && Progression.attempt(e);
                    // Ordinary registered race advancement has a dedicated scheduler independent of combat lanes.
                    if (changed && Settings.debug) LOG.log(System.Logger.Level.INFO,"Native progression accepted for "+e.getUUID());
                }
            }return;}
            if(fighting&&!Objects.equals(s.opponent,enemy.getUUID())){s.opponent=enemy.getUUID();s.memory.clear();s.lastBuff=Long.MIN_VALUE;}
            s.profile=profile(e,storage);
            double health=e.getMaxHealth()>0?e.getHealth()/e.getMaxHealth():0; if(s.lastSample!=Long.MIN_VALUE&&now>=s.lastSample&&now-s.lastSample<=100){s.recentLoss=Math.max(TacticalPolicy.healthLoss(s.previousHealth,health),s.recentLoss*.5);}else{s.recentLoss=0;}s.previousHealth=health;s.lastSample=now;
            boolean sleep=Settings.combos&&fighting&&hasComboEffect(enemy,"tensura:SLEEP");boolean control=Settings.combos&&fighting&&hasComboEffect(enemy,"tensura:MOVEMENT_INTERFERENCE");boolean recentBuff=s.lastBuff!=Long.MIN_VALUE&&now>=s.lastBuff&&now-s.lastBuff<=160;var board=Settings.coordination?COORDINATION.computeIfAbsent(level,k->new Coordination()):null;
            Planning<Choice> plan=Planning.enabled(Settings.parallelPlanning,s.profile,bossMob)?new Planning<>():null;Choice best=null;boolean approachCandidate=false;int scanned=0;
            // This exact entity opt-in authorizes one known lane. An arbitrary position
            // among hundreds of copied moves must not decide whether it can be inspected.
            var choices=solarOnly?java.util.stream.Stream.concat(storage.getSkill(SpiritStagSolarWave.ID).stream(),storage.getSkill(SpiritStagSolarBeam.ID).stream()).toList():RaphaelBodies.selected(e)?storage.getSkill(RaphaelBodies.LANCE).stream().toList():storage.getLearnedSkills();
            int skip=Settings.scanAll && choices.size()>256 ? s.skillCursor % choices.size() : 0;
            if(Settings.scanAll)s.skillCursor=choices.size()>256 && skip+256<choices.size()?skip+256:0;
            for(ManasSkillInstance i:choices){if(skip>0){skip--;continue;}if(++scanned>256)break;
                if (!LegacyLanes.couldMatch(i) && !VerifiedLanes.couldMatch(e,i) && !LearnedFamilies.candidate(e,i) && !AddonBindings.candidate(e,i)
                        && !DirectCoercion.elderCandidate(e,i)) continue;
                for(AciApi.Adapter a:AciApi.adapters(i)){if(i.getSkillId()==null||a==null||(solarOnly&&!solarLane(a))||(bossMob&&(!fighting||!BossPolicy.roleAllowed(a.role())))||(!fighting&&a.role()!=AciApi.Role.HEAL)||!ready(e,i,a))continue;int ct=a.castTicks(e,i);if(ct<0||ct>200&&(a!=ScopedNightmareRadial.TREMOUR||ct!=240)&&!ScopedCoreClouds.extendedWindup(a,ct)&&!ScopedExplosionField.extended(a,ct)&&!ScopedNuclearCollapse.extended(a,ct)&&!ScopedNuclearFlame.extended(a,ct)&&!(a==ScopedMysticConstantHealth.INPUT&&ct==300))continue;
                LivingEntity target=switch(a.role()){case HEAL -> healingTarget(e,o,i,a,board,now);case BUFF -> e;default -> enemy;};
                if(!valid(e,target,a.role()))continue; var skill=(TensuraSkill)i.getSkill();var x=TensuraStorages.getExistenceFrom(e);
                double mp=a.estimatedMagiculeCost(e,target,i,skill.getMagiculeCost(e,i,a.mode())),ap=a==ScopedFrostBlizzard.INPUT?ScopedFrostBlizzard.auraQuote():a==ScopedBattlewillHolds.RESERVE?0:a instanceof ScopedBlackStorms storm?storm.auraQuote():a instanceof ScopedNativeAuraVolleys volley?volley.auraQuote():skill.getAuraCost(e,i,a.mode()); if(!TacticalPolicy.affordable(mp,ap,x.getMagicule(),x.getAura()))continue; double pressure=Policy.resourcePressure(mp,ap,x.getMagicule(),x.getAura()); if(!bridged&&Settings.tacticalMovement&&fighting&&target==enemy&&(a.role()==AciApi.Role.DAMAGE||a.role()==AciApi.Role.CONTROL)&&a.eligible(e,target,i)){double range=a.range(e,i);if(Double.isFinite(range)&&range>=4&&range<=24&&e.distanceTo(enemy)>range)approachCandidate=true;} if(!checkPreserveAim(e,target,i,a))continue;
                double missing=a.role()==AciApi.Role.HEAL?1-target.getHealth()/target.getMaxHealth():0;
                String family=ResistanceLearning.family(i);boolean hostile=a.role()==AciApi.Role.DAMAGE||a.role()==AciApi.Role.CONTROL;
                double learned=hostile?memory(e,s,abilityKey(i.getSkillId(),a.mode())):0;
                double penalty=hostile&&family!=null?ResistanceLearning.assess(target,family,memory(e,s,"family/"+family),s.profile):0;
                double score=Policy.utility(a.priority(),ct,learned,missing,pressure,s.profile,missing>.65)-penalty+ComboPolicy.bonus(Settings.combos,s.profile,a.role(),control,sleep,recentBuff,fighting);if(!bossMob&&fighting)score+=TacticalPolicy.defenseBonus(Settings.defensiveReactions,a.role(),a.defensive(),health,s.recentLoss,s.profile);if(board!=null)score-=board.penalty(owner(e),target.getUUID(),a.role(),e.getUUID(),now,missing>.65);if(!bossMob)score+=s.specialty.bonus(Settings.specialization,a.role(),s.profile);String discoveryKey=null;
                if(Settings.discoverUnusedMagic&&!bossMob&&fighting&&health>=.5&&hostile
                        &&a instanceof StandardCast.Profile&&i.getMastery()==0&&learned==0) {
                    discoveryKey=abilityKey(i.getSkillId(),a.mode());
                    if(s.discovery.available(discoveryKey,now))score+=SpellDiscovery.BONUS;
                    else discoveryKey=null;
                }
                if(Double.isFinite(score)){NativeSlot slot=NativeSlot.choose(e,i,a.mode(),!bossMob||solarLane(a));if(slot==null||(a instanceof ScopedSoulAttacks||a instanceof ScopedProjection||a instanceof ScopedBlasterPress||a instanceof ScopedHuntPress||a instanceof ScopedCreationRocks||a instanceof ScopedElectricSpear||a==ScopedDivineSaiga.INPUT||a==ScopedBloodTechniques.CONVERGENCE||ScopedNativeSummons.owns(a)||a==ScopedChainExplosion.INPUT||a==ScopedSwipe.INPUT||a==ScopedWoeRest.INPUT||a==ScopedWoeHeavyHeart.INPUT||a==ScopedZinthosMeditation.INPUT||a==ScopedHatefulShiver.INPUT||a==ScopedZombieBreath.INPUT||a==ScopedAgniWave.INPUT||a==ScopedPatienceFortitude.INPUT||a==ScopedSteelAxoHaki.INPUT||a instanceof ScopedStarvedCorrosion||a==ScopedWrathReactor.INPUT||a==ScopedMurderer.INPUT||a==ScopedFrostBlizzard.INPUT||a==ScopedTrueDragonFreezingBreath.INPUT||a==ScopedWhiteFlame.INPUT||a==ScopedIronDragonSword.Input.INPUT||a instanceof ScopedCoreIsolation||a==ScopedDarkChi.INPUT||a instanceof ScopedNativeSevererBlade||a instanceof ScopedNativeMegiddo||a==ScopedLiquidizePillar.INPUT||a==ScopedRisingDragon.INPUT||a==ScopedSwallowReturn.INPUT||a==ScopedCrystalPillar.INPUT||a==ScopedHeavenDrop.INPUT||a==ScopedSwordHorn.INPUT||a instanceof ScopedCorpseRites||a==ScopedNuclearCollapse.INPUT||a==ScopedNuclearFlame.INPUT||a==ScopedStickyCharge.INPUT||a==ScopedSkyDash.INPUT||a==ScopedShadowBinding.INPUT||a==ScopedMentalTaunt.INPUT||a==ScopedBrilliantFlame.INPUT||a==ScopedTuskNails.INPUT||a==ScopedSunCircle.INPUT||a==ScopedExterminateRay.INPUT||a==ScopedMeltdownerBeam.INPUT||a==ScopedBlastStep.INPUT||a==ScopedChainReaction.INPUT||a==ScopedAnnihilationBloom.INPUT||a instanceof ScopedKillingArts||a==ScopedBenediction.INPUT||a==ScopedTriskelionPurification.INPUT||a==ScopedFireChantBeam.CANNON||a instanceof ScopedArkTwin||a instanceof ScopedMoonNightBlade||a instanceof ScopedBattlewillMotion||a instanceof ScopedBlackStorms||a==ScopedExplosionField.INPUT||a==ScopedMarionette.INPUT||a==ScopedMudHands.INPUT||a==ScopedMagmaSurge.INPUT||a==ScopedMolecularControl.INPUT||a instanceof ScopedSoulOffense||a instanceof ScopedEarthConstructs||a instanceof ScopedNativeAuraVolleys||a==ScopedEscapeAnchor.INPUT||a instanceof ScopedAddonBreaths||a==ScopedForestStampede.INPUT||a==ScopedCoreInstantMove.INPUT||a==ScopedFoxSpecialties.ISOLATION||a==ScopedHiddenVoid.INPUT||a instanceof ScopedFurnaceRecovery||a instanceof NightmareStatePress||a instanceof ScopedEarnedPress||a instanceof ScopedLilithRestoration||a instanceof ScopedLawCleanse||a instanceof ScopedAspectualJails||a instanceof ScopedFlameJails||a instanceof ScopedBlizzardFields||a instanceof ScopedChargeLances||a==ScopedWindTornado.INPUT||a==ScopedNativeLightVolley.SOLAR||a==ScopedPrismaticFracture.INPUT||a==ScopedNativeSelfStance.BUTCHER||a==ScopedMysticHarden.INPUT||a==ScopedMysticConstantHealth.INPUT||a==ScopedMysticCorroder.INPUT||a==ScopedPiercingBlood.INPUT||a==ScopedBloodTechniques.DISCS||a==ScopedBloodTechniques.METEOR||a==ScopedThunderOrb.INPUT||a==ScopedThunderCoat.INPUT||GrimoireBursts.tracked(a)&&(GrimoireBursts.exclusiveDarkCrash(i)||GrimoireBursts.exclusiveWhiteClaw(i))||a instanceof ScopedTimedControl||a instanceof ScopedOrpheusStrikes||a==ScopedThousandCuts.INPUT||a==ScopedNightmareCleaveBody.INPUT||a instanceof ScopedBattlewillStrikes||NightmaresQueuedFields.experiment(a)||a==WingedCatCover.INPUT||a==ScopedDragonLightning.INPUT||a==ScopedConstellationMark.INPUT||a==ScopedStarfallRush.INPUT||a instanceof ScopedVoidRoutes||a instanceof ScopedKyuremPulse||a instanceof ScopedAddonRadial||a instanceof ScopedNightmareRadial||a instanceof ScopedCommandment||a==ScopedWoodFields.INPUT||a==ScopedRequip.INPUT||a==FlameBreathChannel.FIREBREAK||a.projectile()&&(ScopedCutShots.echo(i)||ScopedCutShots.fusion(i))||a==ScopedSharedFlameBreath.INPUT||BlackLightningPress.isMysticAdapter(a)||a==OriginsHeldFields.INPUT||OriginsHeldFields.heroInput(a)||MysticismBreathRoutes.tracked(a)||a==GnomeEarthJail.INPUT||a instanceof ScopedInscribedBursts||a==ScopedPlantTrap.INPUT||a==ScopedSearchEnemy.INPUT||a==ScopedCoreClouds.ANTI_MAGIC||a==ScopedCoreClouds.ANTI_SHOCK||a==ScopedCometAzur.INPUT||a instanceof ScopedNightmareBodies||a==ScopedSkyCyclones.INPUT||a==ScopedArcaneBeams.INPUT||a==ScopedSlayerStrikeMarks.INPUT||a==SlayerSlams.INPUT&&SlayerSlams.nativeFission(i)||a instanceof ScopedSpiritUnion||a==ScopedSlothRest.INPUT||a==ScopedMysticCounter.INPUT||a==ScopedCaptivator.UNVEIL||a==ScopedMysticFixation.INPUT||ScopedCoreThunder.tracked(a)||a==ScopedFoxHellSniper.INPUT||a==ScopedKindness.INPUT||a==ScopedSoulPatience.INPUT||a instanceof ScopedCoreMusician||a instanceof ScopedNativeShields||a instanceof ScopedNativeBladeDashes||a instanceof ScopedHazyPetals||a instanceof NativeRecoveryPulses||a==DragonDashes.INPUT||a==DemonChannels.INPUT||a==SlayerHolds.INPUT||a==SlayerRushes.INPUT||a==SlayerSlams.INPUT||a==SlayerLines.INPUT||a==SlayerBursts.INPUT||a==ScopedDevilZeroth.INPUT||a==ScopedGravitySingularity.INPUT||a==ScopedGravityGodOrbit.INPUT||a==ScopedAscensionDisintegration.INPUT||a==ScopedDevour.INPUT||a==ScopedHaemalCrown.INPUT||a==ScopedCrimsonThorns.INPUT||a==ScopedCoreCube.INPUT||a instanceof ScopedDarknessPair||a==ScopedTempoField.INPUT||a==ScopedTimeAccelerate.INPUT||a instanceof ScopedGracePulses||a instanceof ScopedGraceZones||a==ScopedIceEagles.INPUT||a instanceof ScopedLegacyIceDragon||a instanceof ScopedCoreFlight||a instanceof ScopedLavaAssault||a==ScopedChargedFlight.INPUT||a==SlayerZones.INPUT||a==SlayerCoatings.INPUT||a==SlayerSteps.INPUT||a instanceof HybridForms||a instanceof ScopedDualDragonForms||a instanceof ScopedNightmareHybrids||a==SlayerGravityCones.INPUT||a==ScopedMoldings.INPUT||a==SchoolZones.INPUT||a==SchoolShots.INPUT||a==SchoolBursts.INPUT||a==SchoolControl.INPUT||SerpentWindBlade.lane(e,i))&&!slot.temporary())continue;var choice=new Choice(i,a,target,score,slot,discoveryKey);if(plan!=null)plan.offer(a.role(),choice,score);else if(best==null||score>best.score)best=choice;}
            }}
            if(plan!=null)best=plan.choose(health);
            if(best==null){if(Settings.tacticalMovement&&approachCandidate&&enemy==nativeTarget(e,bossMob)&&now>=s.nextMove&&TacticalPolicy.canApproach(Settings.tacticalMovement,o!=null&&o.isAlive()&&o.level()==level&&e.distanceTo(o)<=24&&enemy!=null&&o.distanceTo(enemy)<=24,bossMob,fighting,e.getNavigation().isDone(),approachCandidate,false,s.profile,health,enemy==null?0:e.distanceTo(enemy))){s.nextMove=now+100;e.getNavigation().moveTo(enemy,1.0);}return;}var i=best.skill;var a=best.adapter;var input=new CastInput(e);
            var prepared=a.projectile() && ProjectileSpells.prepares(i) ? new ProjectileSpells.Prepared(i) : null;
            try{if(!aimCheck(e,best.target,i,a)||!ready(e,i,a)||!affordable(e,best.target,i,a))return;float healthBefore=best.target.getHealth();if(!press(storage,e,best,best.slot,prepared,enemy))return;if(board!=null&&a.role()==AciApi.Role.CONTROL)board.reserve(owner(e),best.target.getUUID(),a.role(),e.getUUID(),now,Math.max(40,a.castTicks(e,i)+20));if(a.pressed()&&a.role()==AciApi.Role.BUFF&&i.onCoolDown(a.mode()))s.lastBuff=now;if(a.pressed()&&a.role()==AciApi.Role.HEAL&&Settings.debug&&s.logged.size()<64){var diagnostic=ResourceLocation.fromNamespaceAndPath("tensura_aci","press_result/"+i.getSkillId().getNamespace()+"/"+i.getSkillId().getPath()+"/"+a.mode());if(s.logged.add(diagnostic))LOG.log(System.Logger.Level.INFO,"ACI native heal press: "+i.getSkillId()+" mode="+a.mode()+" mob="+e.getUUID()+" hpBefore="+healthBefore+" hpAfter="+best.target.getHealth()+" cooldown="+i.getCoolDown(a.mode()));}for(TickingSkill h:storage.getHeldSkills()){if(h.getSkill()==i.getSkill()&&h.getMode()==a.mode()&&h.getKeyNumber()==best.slot.index()){Coordination.Reservation reservation=board!=null&&a.role()==AciApi.Role.HEAL&&!a.pressed()&&best.target==o
                        ?board.reserveHealing(o.getUUID(),e.getUUID(),now,NightmaresSupport.channelHeal(a)
                            ?NightmaresSupport.WATERS_PULSE_LIMIT+2:Math.max(40,a.castTicks(e,i)+20)):null;
                    if(best.discoveryKey()!=null){
                        s.discovery.attempt(best.discoveryKey(),now);
                        if(Settings.debug)LOG.log(System.Logger.Level.INFO,"ACI first-use magic trial: "+i.getSkillId()+" mode="+a.mode()+" mob="+e.getUUID());
                    }
                    s.cast=new Cast(h,new WeakReference<>(i),i.getSkillId(),a,new WeakReference<>(best.target),owner(e),new WeakReference<>(level),now,best.slot,reservation,prepared,SnakeEyeChannel.tracked(a)?new SnakeEyeChannel.Channel():null,FlameBreathChannel.tracked(a)?new FlameBreathChannel.Channel():null,a==GnomeStorm.INPUT?GnomeStorm.open(e,best.target,i):null,(a instanceof HybridForms||a instanceof ScopedDualDragonForms||a instanceof ScopedNightmareHybrids||a instanceof ScopedInscribedBursts||a==ScopedSearchEnemy.INPUT||a==ScopedCoreClouds.ANTI_SHOCK||a==ScopedDarknessPair.BLADE||a==NativeRestraint.COFFIN||a instanceof NativeRecoveryPulses&&best.target!=e)?new WeakReference<>(enemy):null,
                        SlayerModes.paired(a,i)?new WeakReference<>(e):null);
                    if(Settings.scopedAscensionSealer&&ScopedFields.SHADOW_BIND.equals(i.getSkillId()))
                        ScopedAscensionSealer.start(e,best.target,i,h);
                    ScopedCoreClouds.antiWindup(e,enemy,i,a);
                    if(a==SlayerArms.INPUT)SlayerModes.start(e,storage,i);
                    else if(s.cast.pairedCaster!=null)SlayerModes.start(e,storage,i,best.target);
                    s.next=now+40;if(Settings.debug&&s.logged.size()<64&&s.logged.add(ResourceLocation.fromNamespaceAndPath("tensura_aci","start/"+i.getSkillId().getNamespace()+"/"+i.getSkillId().getPath()+"/"+a.mode())))LOG.log(System.Logger.Level.INFO,(a.pressed()?"ACI native press requested: ":"ACI cast started: ")+i.getSkillId()+" mode="+a.mode()+" mob="+e.getUUID());break;}}}finally{if(prepared!=null&&(s.cast==null||s.cast.prepared()!=prepared))prepared.cancel();input.restore(e,a);}
        }catch(RuntimeException|LinkageError ex){if(s!=null)disable(e,s,ex);else {s=STATES.computeIfAbsent(e,k->new State());disable(e,s,ex);}}finally{if(budget!=null)budget.recordDecision(tick,System.nanoTime()-started);}
    }
    static void continueBlastStep(Mob a,LivingEntity t,ManasSkillInstance i){
        var s=STATES.get(a);var b=SkillAPI.getSkillsFrom(a);var rule=ScopedBlastStep.INPUT;
        if(s==null||s.failed||s.cast!=null||b==null||!b.getHeldSkills().isEmpty()||SpellcraftPriority.blocks(a)
            ||nativeInput!=null||!eligibleBaseDelayedAttack(a,t)||!stillTargets(a,t))return;
        var before=new CastInput(a);
        try{
            if(!aimCheck(a,t,i,rule)||!ready(a,i,rule)||!affordable(a,t,i,rule))return;
            var slot=NativeSlot.choose(a,i,0,true);if(slot!=null&&slot.temporary())
                press(b,a,new Choice(i,rule,t,0D,slot,null),slot,null,t);
        }catch(RuntimeException|LinkageError ex){disable(a,s,ex);}
        finally{before.restore(a,rule);}
    }
    static boolean solarBeamBusy(LivingEntity actor){var s=STATES.get(actor);return s!=null&&s.cast!=null&&s.cast.adapter==SpiritStagSolarBeam.INPUT;}
    static boolean solarWaveBusy(LivingEntity actor){var s=STATES.get(actor);return s!=null&&s.cast!=null&&s.cast.adapter==SpiritStagSolarWave.INPUT;}
    public static boolean rainBusy(LivingEntity actor){
        var s=STATES.get(actor);
        return s!=null&&s.cast!=null&&s.cast.adapter==AquaFrogRain.INPUT;
    }

    static boolean breathBusy(LivingEntity actor){
        var s=STATES.get(actor);
        return s!=null&&s.cast!=null&&s.cast.breath!=null&&!s.cast.breath.revoked;
    }
    static boolean ownsSharedFlameHold(LivingEntity actor,ManasSkillInstance i){
        if(!(actor instanceof Mob a))return false;
        var state=STATES.get(a);var cast=state==null?null:state.cast;
        return cast!=null&&cast.adapter==ScopedSharedFlameBreath.INPUT&&cast.instance.get()==i;
    }
    static boolean sealerShadowHeld(Mob a,Mob d,ManasSkillInstance i,TickingSkill h){
        var s=STATES.get(a);var c=s==null?null:s.cast;
        if(c==null||s.failed||c.held!=h||c.instance.get()!=i||c.target.get()!=d||c.level.get()!=a.level()
            ||c.adapter!=ScopedFields.adapter(i)||c.adapter.mode()!=0||!ScopedFields.SHADOW_BIND.equals(c.id)
            ||!c.slot.temporary()||h.getKeyNumber()!=c.slot.index()||c.adapter.castTicks(a,i)!=40
            ||!Objects.equals(c.owner,owner(a))||!c.adapter.eligible(a,d,i))return false;
        var ability=TensuraStorages.getAbilityFrom(a);
        if(ability==null||ability.getActivePreset()!=c.slot.preset())return false;
        var slots=ability.getAbilitySlots(c.slot.preset());
        return c.slot.index()>=0&&c.slot.index()<slots.size()&&slots.get(c.slot.index())==c.slot.original();
    }
    static boolean ownsAddonBreathHold(LivingEntity actor,ManasSkillInstance i){
        if(!(actor instanceof Mob a))return false;
        var state=STATES.get(a);var cast=state==null?null:state.cast;
        return cast!=null&&cast.adapter instanceof ScopedAddonBreaths&&cast.instance.get()==i;
    }
    static void revokeSharedFlameHold(Entity changed,Entity next){
        if(!Settings.scopedSharedFlameBreath&&!Settings.ascensionJesterBreath&&!Settings.foxVeldoraBreath||STATES.isEmpty())return;
        for(var entry:new java.util.ArrayList<>(STATES.entrySet())){
            var a=entry.getKey();var x=entry.getValue().cast;var t=x==null?null:x.target.get();
            if(a!=null&&t!=null&&(x.adapter==ScopedSharedFlameBreath.INPUT||x.adapter instanceof ScopedAddonBreaths)&&x.breath!=null
                &&(changed==a&&next!=t||changed==t&&next!=a))x.breath.stop(true);
        }
    }
    static boolean breathAuthority(FlameBreathChannel.Channel channel,FieldInput in){
        var actor=in.actor;var target=in.target;var skill=in.skill;
        if(!(actor.level() instanceof ServerLevel world)||!world.getServer().isSameThread()||channel.revoked
                ||world.getEntity(actor.getUUID())!=actor||world.getEntity(target.getUUID())!=target
                ||!eligibleBaseDelayedAttack(actor,target)||!stillTargets(actor,target)||!Objects.equals(in.owner,owner(actor))
                ||!FlameBreathChannel.eligible(actor,target,skill)||skill.shouldRemove()
                ||!skill.canInteractSkill(actor)||!skill.canActivateSkill(actor,FlameBreathChannel.mode(skill))||skill.onCoolDown(FlameBreathChannel.mode(skill)))return false;
        if(in.owner!=null&&!(world.getEntity(in.owner) instanceof LivingEntity o&&o.isAlive()&&!o.isRemoved()))return false;
        var state=STATES.get(actor);var store=SkillAPI.getSkillsFrom(actor);var slots=TensuraStorages.getAbilityFrom(actor);
        if(state==null||state.failed||state.cast==null||store==null||slots==null)return false;
        var cast=state.cast;
        if(cast.breath!=channel||!Objects.equals(cast.owner,in.owner)||cast.held.getMode()!=FlameBreathChannel.mode(skill)||cast.held.getKeyNumber()!=cast.slot.index()||cast.target.get()!=target||cast.instance.get()!=skill||cast.level.get()!=world
                ||slots.getActivePreset()!=cast.slot.preset()||!store.getHeldSkills().contains(cast.held)
                ||store.getSkill(skill.getSkillId()).orElse(null)!=skill||world.getGameTime()-cast.started>FlameBreathChannel.ticks(skill)+2)return false;
        var preset=slots.getAbilitySlots(cast.slot.preset());
        return cast.slot.index()<preset.size()&&preset.get(cast.slot.index())==
                (channel.scopedSlot==null?cast.slot.original():channel.scopedSlot);
    }

    private static void finishNightmarePhoton(Cast c,Mob a,TickingSkill h){
        if(c.adapter!=ScopedNightmareBodies.PHOTON)return;
        var i=c.instance.get();
        if(i==null||h!=c.held||!ScopedNightmareBodies.hasPhoton(a,i))return;
        boolean finished=false;
        try{
            if(a.isAlive()&&a.level()==c.level.get())finished=c.slot.perform(a,i,0,()->ScopedNightmareBodies.finishPhoton(a,i,c.slot.index(),h.getDuration(),
                ()->i.onRelease(a,h.getDuration(),c.slot.index(),0)));
        }catch(RuntimeException|LinkageError no){/* do not synthesize native cooldown or restart */}
        if(!finished&&a.isAlive())ScopedNightmareBodies.failedFinish(a);
        else ScopedNightmareBodies.abandon(a);
    }

    private static void finishComet(Cast c,Mob a,TickingSkill held){
        if(c.adapter!=ScopedCometAzur.INPUT)return;
        var i=c.instance.get();
        try{
            if(i!=null&&held==c.held&&a.isAlive()&&a.level()==c.level.get())c.slot.perform(a,i,0,
                ()->ScopedCometAzur.finish(a,i,c.slot.index(),held.getDuration(),()->i.onRelease(a,held.getDuration(),c.slot.index(),0)));
        }catch(RuntimeException|LinkageError refused){ /* no synthetic cooldown or refund */ }
        finally{ScopedCometAzur.abandon(a);}
    }

    private static void finishAddonBreath(Cast c,Mob a,SkillStorage book,TickingSkill held){
        if(c.adapter!=ScopedAddonBreaths.VELDORA||c.breath==null||c.breath.nativeMeter!=1||!a.isAlive())return;
        var i=c.instance.get();
        try{
            if(i!=null&&nativeInput==null&&c.slot.temporary()&&held==c.held&&a.level()==c.level.get()){
                var ownedBody=c.breath.body.get();int id=ownedBody==null?0:ownedBody.getId();
                c.slot.perform(a,i,0,()->{ScopedAddonBreaths.finish(a,book,i,held,c.slot.index(),id);return i.onCoolDown(0);});
                if(i.onCoolDown(0))return;
            }
        }catch(RuntimeException|LinkageError refused){/* fail closed without writing native cooldown */}
        ScopedAddonBreaths.quarantine(a);
    }
    private static void finishMysticismBreath(Cast c,Mob a,SkillStorage book,TickingSkill held){
        if(c.breath==null||c.breath.nativeMeter!=1||!MysticismBreathRoutes.needsFinish(c.adapter))return;
        var i=c.instance.get();boolean finished=false;
        try{
            if(nativeInput==null&&i!=null&&a.isAlive()&&a.level()==c.level.get()&&held==c.held){
                finished=c.slot.perform(a,i,3,()->MysticismBreathRoutes.finish(a,book,i,held,c.slot.index()));
            }
        }catch(RuntimeException|LinkageError unavailable){
            // No extra billing, synthetic cooldown, or external cast; disable only this optional route.
        }
        if(!finished&&a.isAlive())MysticismBreathRoutes.quarantine(a);
    }

    /** Called only for the exact held object started by ACI. Null delegates to original ManasCore tick. */
    public static Boolean held(TickingSkill h,SkillStorage storage,LivingEntity actor){if(!(actor instanceof Mob e)||!(e.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return null;
        if(ScopedConstellationMark.nativeSecond(h,storage,actor))return null;
        Boolean pride=ScopedPrideCopy.held(h,storage,e);if(pride!=null)return pride;
        Boolean stickyRemote=ScopedStickyCharge.secondHold(e,h,storage);if(stickyRemote!=null)return stickyRemote;
        State s=STATES.get(e);if(s==null||s.cast==null||s.cast.held!=h)return null;Cast c=s.cast;
        long tick=l.getServer().getTickCount(),started=System.nanoTime();
        var input=new CastInput(e);boolean stop=false;try{if(c.adapter.pressed()||StockCastOwnership.blocksAci(e)||SpellcraftPriority.blocks(e)){stop=true;return false;}var i=storage.getSkill(c.id).orElse(null);LivingEntity t=c.target.get();
            if(c.adapter==ScopedKindness.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()
                    ||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedKindness.hold(e,t,i,h,c.slot.index(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedZinthosMeditation.INPUT){
                stop=true;
                int m=ScopedZinthosMeditation.INPUT.mode();
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=m
                    ||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,m,()->ScopedZinthosMeditation.hold(e,t,i,h,c.slot.index(),
                    ()->i.onHeld(e,h.getDuration(),m),()->storage.handleSkillRelease(i,c.slot.index(),m,false)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedTuskNails.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()
                    ||h.getMode()!=1||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null||s.failed)return false;
                boolean keep=c.slot.perform(e,i,1,()->ScopedTuskNails.drive(e,t,i,h,()->i.onHeld(e,h.getDuration(),1)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedExterminateRay.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()
                    ||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null||s.failed)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedExterminateRay.drive(e,t,i,h,()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedHatefulShiver.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()
                    ||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedHatefulShiver.hold(e,t,i,h,c.slot.index(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedZombieBreath.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()
                    ||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedZombieBreath.hold(e,t,i,h,c.slot.index(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,false)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedAgniWave.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=3
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,3,()->ScopedAgniWave.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),3),()->storage.handleSkillRelease(i,c.slot.index(),3,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedPatienceFortitude.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedPatienceFortitude.hold(e,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedSteelAxoHaki.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedSteelAxoHaki.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedStarvedCorrosion){
                stop=true;int m=c.adapter.mode();
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=m
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||!valid(e,t,c.adapter.role()))return false;
                boolean keep=c.slot.perform(e,i,m,()->ScopedStarvedCorrosion.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),m),()->storage.handleSkillRelease(i,c.slot.index(),m,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedWrathReactor.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null||l.getGameTime()-c.started>106)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedWrathReactor.hold(e,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMurderer.INPUT){stop=true;return false;} // native held zero already ran in the atomic press
            if(c.adapter==ScopedFoxSpecialties.ANALYSIS){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedFoxSpecialties.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedPiercingBlood.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedPiercingBlood.held(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMysticHarden.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=1
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,1,()->ScopedMysticHarden.held(e,i,storage,h,h.getDuration()));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMysticConstantHealth.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null||l.getGameTime()-c.started>305L)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedMysticConstantHealth.held(e,i,storage,h,h.getDuration()));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedFrostBlizzard.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null||l.getGameTime()-c.started>25)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedFrostBlizzard.hold(e,t,i,storage,h,c.slot.index()));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedChargedFlight.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)
                    ||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedChargedFlight.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedThunderOrb.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedThunderOrb.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedChargeLances){
                stop=true;
                if(i==null||i!=c.instance.get()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedChargeLances.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedKyuremPulse r){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getDuration()!=0
                    ||h.getMode()!=r.mode()||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null||l.getGameTime()-c.started>2)return false;
                c.slot.perform(e,i,r.mode(),()->ScopedKyuremPulse.pulse(r,e,t,i,storage,h,c.slot.index()));
                return false; // mode effect was at authentic tick zero, not a release damage cast
            }
            if(c.adapter==ScopedBenediction.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedBenediction.drive(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedFireChantBeam.CANNON){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedFireChantBeam.drive(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedArkTwin){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedArkTwin.drive(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMoonNightBlade.MOON){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedMoonNightBlade.drive(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedBattlewillMotion.SPIRAL){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                aim(e,t);
                boolean keep=c.slot.perform(e,i,0,()->ScopedBattlewillMotion.drive(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedBlackStorms){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedBlackStorms.drive(e,t,i,c.slot.index(),h.getDuration(),
                   ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedBlizzardFields){
                stop=true;
                if(i==null||i!=c.instance.get()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedBlizzardFields.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedFlameJails route){
                stop=true;
                if(i==null||i!=c.instance.get()||t==null||!c.slot.temporary()||h.getMode()!=route.mode()||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,route.mode(),()->ScopedFlameJails.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),route.mode()),()->storage.handleSkillRelease(i,c.slot.index(),route.mode(),true)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedAspectualJails){
                stop=true;
                if(i==null||i!=c.instance.get()||t==null||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()||c.owner!=null)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedAspectualJails.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==GnomeStorm.INPUT){
                stop=true;
                if(c.storm==null||i==null||i!=c.instance.get()||t==null||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l!=c.level.get()
                    ||!Objects.equals(c.owner,owner(e))||!valid(e,t,c.adapter.role()))return false;
                aim(e,t);
                boolean keep=c.slot.perform(e,i,0,()->GnomeStorm.hold(c.storm,e,t,i,h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.breath!=null){
                stop=true;if(i==null||t==null||h.getDuration()>=FlameBreathChannel.ticks(i))return false;
                var context=new FieldInput(e,t,i,c.owner);
                if(!breathAuthority(c.breath,context))return false;
                aim(e,t);
                if(!aimCheck(e,t,i,c.adapter))return false;
                boolean keep=c.slot.perform(e,i,c.adapter.mode(),()->{
                    var slots=TensuraStorages.getAbilityFrom(e);
                    c.breath.scopedSlot=slots.getAbilitySlots(c.slot.preset()).get(c.slot.index());
                    try{return FlameBreathChannel.pulse(c.breath,context,h.getDuration(),()->i.onHeld(e,h.getDuration(),c.adapter.mode()));}
                    finally{c.breath.scopedSlot=null;}
                });
                stop=!keep;return keep;
            }
            if(c.gaze!=null){
                stop=true;
                if(s.failed||c.level.get()!=l||i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()
                    ||h.getMode()!=SnakeEyeChannel.MODE||h.getKeyNumber()!=c.slot.index()||!targetInLevel(e,t)
                    ||l.getGameTime()-c.started>SnakeEyeChannel.PULSES+2)return false;
                aim(e,t);var commit=new FieldInput(e,t,i,c.owner);
                boolean keep=c.slot.perform(e,i,SnakeEyeChannel.MODE,
                    ()->SnakeEyeChannel.pulse(c.gaze,commit,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),SnakeEyeChannel.MODE)));
                stop=!keep;
                return keep;
            }
            if(c.adapter==ScopedThousandCuts.INPUT){
                stop=true;
                if(s.failed||!castEntity(e,c.adapter)||!mobile(e)||c.level.get()!=l||!Objects.equals(c.owner,owner(e))
                    ||i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||!valid(e,t,c.adapter.role())
                    ||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||l.getGameTime()-c.started>9)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedThousandCuts.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->i.onRelease(e,h.getDuration(),c.slot.index(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedNightmareBodies body&&
                (body==ScopedNightmareBodies.PHOTON||h.getDuration()<body.castTicks(e,i))){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>25)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedNightmareBodies.hold(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedSwipe.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>65)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedSwipe.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedChainExplosion.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>145)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedChainExplosion.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(ScopedNativeSummons.owns(c.adapter)){
                stop=true;
                int nativeMode=c.adapter.mode();
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=nativeMode
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>ScopedNativeSummons.maxHoldTicks(c.adapter))return false;
                boolean keep=c.slot.perform(e,i,nativeMode,()->ScopedNativeSummons.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),nativeMode),()->storage.handleSkillRelease(i,c.slot.index(),nativeMode,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedHiddenVoid.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null||s.failed||h.getDuration()!=0||
                    !castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>2)return false;
                return c.slot.perform(e,i,0,()->ScopedHiddenVoid.pulse(e,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
            }
            if(c.adapter instanceof ScopedFurnaceRecovery furnace){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t!=e||!c.slot.temporary()||h.getMode()!=2
                    ||h.getKeyNumber()!=c.slot.index()||l!=c.level.get()||c.owner!=null||s.failed||
                    !castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>22)return false;
                boolean keep=c.slot.perform(e,i,2,()->furnace.pulse(e,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),2),()->storage.handleSkillRelease(i,c.slot.index(),2,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedWoeRest.INPUT){
                stop=true;
                if(i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||t==null||!c.slot.temporary()||h.getMode()!=0
                    ||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l!=c.level.get()||c.owner!=null
                    ||s.failed||!castEntity(e,c.adapter)||!mobile(e)||l.getGameTime()-c.started>22)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedWoeRest.hold(e,t,i,h,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedAnnihilationBloom.INPUT){
                stop=true;
                if(!Settings.enabled||s.failed||!castEntity(e,c.adapter)||!mobile(e)||c.level.get()!=l||!Objects.equals(c.owner,owner(e))
                    ||i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||!valid(e,t,c.adapter.role())||!c.slot.temporary()
                    ||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h)||l.getGameTime()-c.started>90)return false;
                if(h.getDuration()<=80){
                    boolean keep=c.slot.perform(e,i,0,()->ScopedAnnihilationBloom.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(h.getDuration()==81)release(storage,e,i,t,c.adapter,c.slot,c.prepared(),null);
                return false; // Threshold already debited; only exact normal native release, never require a second reserve.
            }
            if(c.adapter==ScopedCometAzur.INPUT){
                stop=true;
                if(s.failed||!castEntity(e,c.adapter)||!mobile(e)||c.level.get()!=l||!Objects.equals(c.owner,owner(e))
                    ||i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||!valid(e,t,c.adapter.role())
                    ||!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||!storage.getHeldSkills().contains(h)||l.getGameTime()-c.started>63)return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedCometAzur.held(e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(!Settings.enabled||s.failed||!castEntity(e,c.adapter)||!mobile(e)||c.level.get()!=e.level()||!Objects.equals(c.owner,owner(e))||i==null||i!=c.instance.get()||i.getSkill()!=h.getSkill()||!valid(e,t,c.adapter.role())||!ready(e,i,c.adapter)||!affordable(e,t,i,c.adapter)||!aimCheck(e,t,i,c.adapter)||e.level().getGameTime()-c.started>(c.adapter==ScopedNightmareRadial.TREMOUR?244:ScopedCoreClouds.extendedWindup(c.adapter,220)?224:(c.adapter==ScopedNuclearCollapse.INPUT||c.adapter==ScopedNuclearFlame.INPUT)?286:220)||(c.prepared()!=null&&!c.prepared().present(e))){stop=true;return false;}
            var defenseFoe=c.defenseFoe==null?null:c.defenseFoe.get();
            if((c.adapter instanceof HybridForms||c.adapter instanceof ScopedDualDragonForms||c.adapter instanceof ScopedNightmareHybrids||c.adapter instanceof ScopedInscribedBursts||c.adapter==ScopedSearchEnemy.INPUT||c.adapter==ScopedCoreClouds.ANTI_SHOCK||c.adapter==ScopedDarknessPair.BLADE)&&(defenseFoe==null||e.getTarget()!=defenseFoe)){stop=true;return false;}
            if(!ScopedCoreClouds.antiWindupCurrent(e,i,c.adapter)){stop=true;return false;}
            if(c.adapter==NativeRestraint.COFFIN&&(defenseFoe==null||GrimoireCoffin.threat(e)!=defenseFoe)){stop=true;return false;}
            int cast=c.adapter.castTicks(e,i);if(cast<0||cast>200&&(c.adapter!=ScopedNightmareRadial.TREMOUR||cast!=240)&&!ScopedCoreClouds.extendedWindup(c.adapter,cast)&&!ScopedExplosionField.extended(c.adapter,cast)&&!ScopedNuclearCollapse.extended(c.adapter,cast)&&!ScopedNuclearFlame.extended(c.adapter,cast)){stop=true;return false;}
            if(c.adapter instanceof ScopedInscribedBursts inscription){
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                    ||storage.getHeldSkills().size()!=1||!storage.getHeldSkills().contains(h)
                    ||!inscription.current(e,i,c.slot.index(),h.getDuration())){stop=true;return false;}
                if(h.getDuration()<cast){
                    stop=true;
                    boolean keep=c.slot.perform(e,i,0,()->i.onHeld(e,h.getDuration(),0));
                    stop=!keep;return keep;
                }
            }
            if(c.adapter==ScopedSkyDash.INPUT){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=ScopedSkyDash.drive(e,t,i,h,c.slot.index(),
                    ()->c.slot.perform(e,i,0,()->i.onHeld(e,h.getDuration(),0)),
                    ()->release(storage,e,i,t,c.adapter,c.slot,c.prepared(),null));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedShadowBinding.INPUT){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                if(h.getDuration()==21){release(storage,e,i,t,c.adapter,c.slot,c.prepared(),null);return false;}
                boolean keep=c.slot.perform(e,i,0,()->ScopedShadowBinding.windup(e,t,i,h,c.slot.index(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMentalTaunt.INPUT){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=ScopedMentalTaunt.drive(e,t,i,h,c.slot.index(),
                    ()->c.slot.perform(e,i,0,()->i.onHeld(e,h.getDuration(),0)),
                    ()->release(storage,e,i,t,c.adapter,c.slot,c.prepared(),null));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedBrilliantFlame.INPUT){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedBrilliantFlame.held(e,t,i,h,c.slot.index(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedChainReaction.INPUT&&h.getDuration()<=cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedChainReaction.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedStickyCharge.INPUT&&h.getDuration()<=cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedStickyCharge.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedExplosionField.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedExplosionField.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMarionette.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedMarionette.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedMudHands.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedMudHands.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedEarthConstructs earth){
                stop=true;int mode=earth.mode();
                if(!c.slot.temporary()||h.getMode()!=mode||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,mode,()->ScopedEarthConstructs.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),mode)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedNativeAuraVolleys volley&&(volley==ScopedNativeAuraVolleys.ELEPHANT||h.getDuration()<cast)){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedNativeAuraVolleys.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedSoulOffense.STEAL){
                stop=true;
                if(c.slot.temporary()&&h.getDuration()==0&&h.getMode()==0&&h.getKeyNumber()==c.slot.index()&&storage.getHeldSkills().contains(h))
                    c.slot.perform(e,i,0,()->{ScopedSoulOffense.pulse(e,t,i,c.slot.index(),0,()->i.onHeld(e,0,0));return true;});
                return false;
            }
            if (c.adapter == SpiritPulse.INPUT || c.adapter==MysticPulse.INPUT) {
                // Only duration zero is paid. Never continue into subsequent held ticks.
                stop=true;
                if (h.getDuration()==0 && h.getMode()==0 && h.getKeyNumber()==c.slot.index()
                        && l.getGameTime()-c.started<=2 && storage.getHeldSkills().contains(h)) {
                    var context=new FieldInput(e,t,i,c.owner);
                    c.slot.perform(e,i,0,()->c.adapter==MysticPulse.INPUT?MysticPulse.run(context,c.slot.index()):SpiritPulse.run(context,c.slot.index()));
                }
                return false;
            }
            if(c.adapter==ScopedConstellationMark.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedConstellationMark.chant(e,t,i,h,c.slot.index(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedStarfallRush.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedStarfallRush.chant(e,t,i,h,c.slot.index(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedFoxHellSniper.INPUT&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedFoxHellSniper.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(ScopedCoreThunder.tracked(c.adapter)&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedCoreThunder.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedHazyPetals r&&h.getDuration()<cast){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedHazyPetals.hold(r,e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==ScopedNativeShields.AURA){
                stop=true;
                if(c.slot.temporary()&&h.getMode()==0&&h.getDuration()==0&&h.getKeyNumber()==c.slot.index()&&storage.getHeldSkills().contains(h))
                    c.slot.perform(e,i,0,()->ScopedNativeShields.deploy(ScopedNativeShields.AURA,e,t,i,c.slot.index(),()->i.onHeld(e,0,0)));
                return false; // The separately creating native release variant is not admitted.
            }
            if(c.adapter instanceof ScopedCoreBeams beam){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=beam.mode()||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,beam.mode(),()->ScopedCoreBeams.hold(beam,e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),beam.mode())));
                stop=!keep;return keep;
            }
            if(c.adapter==SpiritStagSolarBeam.INPUT){
                stop=true;
                if(h.getDuration()>cast||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->SpiritStagSolarBeam.hold(e,t,i,h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter==OriginsHeldFields.INPUT){
                stop=true;
                if(c.slot.temporary()&&t instanceof Mob foe&&h.getDuration()==0&&h.getMode()==0&&h.getKeyNumber()==c.slot.index()
                    &&storage.getHeldSkills().contains(h)&&l.getGameTime()-c.started<=2) {
                    c.slot.perform(e,i,0,()->OriginsHeldFields.pulse(e,foe,i,h.getDuration(),
                        ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                }
                return false;
            }
            if(c.adapter==StagnatorPulse.INPUT){
                stop=true;
                if(t instanceof Mob foe&&h.getDuration()==0&&h.getMode()==0&&h.getKeyNumber()==c.slot.index()
                        &&storage.getHeldSkills().contains(h)) {
                    boolean keep=c.slot.perform(e,i,0,()->StagnatorPulse.pulse(e,foe,i,h.getDuration(),
                        ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                    stop=!keep;return keep;
                }
                return false;
            }
            if(c.adapter==AquaFrogRain.INPUT){
                stop=true;
                if(t instanceof Mob foe&&h.getDuration()<=cast&&h.getMode()==0&&h.getKeyNumber()==c.slot.index()
                        &&storage.getHeldSkills().contains(h)) {
                    boolean keep=c.slot.perform(e,i,0,()->AquaFrogRain.pulse(e,foe,i,h.getDuration(),
                        ()->i.onHeld(e,h.getDuration(),0),()->storage.handleSkillRelease(i,c.slot.index(),0,true)));
                    stop=!keep;return keep;
                }
                return false;
            }
            if(c.adapter instanceof NativeRecoveryPulses route){
                stop=true;
                if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                   ||!storage.getHeldSkills().contains(h)||l.getGameTime()-c.started>NativeRecoveryPulses.LIMIT+2
                   ||t!=e&&defenseFoe==null)return false;
                boolean keep=c.slot.perform(e,i,0,()->route.hold(e,t,defenseFoe,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof ScopedBattlewillHolds rule){
                stop=true;
                if(h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->ScopedBattlewillHolds.hold(rule,e,t,i,c.slot.index(),h.getDuration(),
                    ()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof NightmareBanishmentChannels b){
                stop=true;
                if(h.getMode()!=b.mode()||h.getKeyNumber()!=c.slot.index()||storage.getHeldSkills().size()!=1||
                    !storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,b.mode(),()->b.advance(e,t,i,h,()->i.onHeld(e,h.getDuration(),b.mode())));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof NightmareChargedReleases charged){
                stop=true;
                if(h.getKeyNumber()!=c.slot.index()||h.getMode()!=0||storage.getHeldSkills().size()!=1||
                    !storage.getHeldSkills().contains(h))return false;
                boolean keep=charged.advance(e,t,i,h,
                    ()->c.slot.perform(e,i,0,()->i.onHeld(e,h.getDuration(),0)),
                    ()->release(storage,e,i,t,c.adapter,c.slot,c.prepared(),defenseFoe));
                stop=!keep;return keep;
            }
            if(c.adapter instanceof NightmareThresholdChants chant){
                stop=true;
                if(h.getKeyNumber()!=c.slot.index() || h.getMode()!=0 || storage.getHeldSkills().size()!=1 ||
                    !storage.getHeldSkills().contains(h))return false;
                boolean keep=c.slot.perform(e,i,0,()->chant.advance(e,t,i,h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                stop=!keep;return keep;
            }
            boolean channel=NightmaresSupport.channelHeal(c.adapter);
            int limit=channel?NightmaresSupport.WATERS_PULSE_LIMIT:Math.max(1,cast);
            if(h.getDuration()<limit){
                if(c.adapter instanceof ScopedLavaAssault||NightmaresQueuedFields.acid(c.adapter)||c.adapter==ScopedChantedSteel.INPUT&&ScopedChantedSteel.logsKey(i)){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedAcidChant.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedSkyCyclones.INPUT&&ScopedSkyCyclones.dragon(i)){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedSkyCyclones.holdDragon(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if((c.adapter==SlayerCoatings.INPUT&&SlayerCoatings.hazard(i)||c.adapter==SlayerRushes.INPUT&&SlayerRushes.hazard(i)||c.adapter==ScopedSkyCyclones.INPUT||c.adapter==ScopedArcaneBeams.INPUT||c.adapter==ScopedSlayerStrikeMarks.INPUT||c.adapter==SlayerZones.INPUT||c.adapter==SlayerBursts.INPUT||c.adapter==ScopedGravitySingularity.INPUT||c.adapter==ScopedDevilZeroth.INPUT||c.adapter==ScopedGravityGodOrbit.INPUT||c.adapter==SlayerSlams.INPUT&&SlayerSlams.nativeFission(i))&&ScopedGoldDevilCharge.charged(i)){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedGoldDevilCharge.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(GrimoireBursts.tracked(c.adapter)&&GrimoireBursts.chargedDragonChant(i)){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->GrimoireBursts.holdFire(e,t,i,c.slot.index(),h.getDuration(),
                        ()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedRequip.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedRequip.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedNuclearFlame.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedNuclearFlame.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedNuclearCollapse.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedNuclearCollapse.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter instanceof ScopedCorpseRites){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedCorpseRites.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedSwordHorn.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedSwordHorn.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedCrystalPillar.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()
                        ||storage.getHeldSkills().stream().noneMatch(row->row==h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedCrystalPillar.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                if(c.adapter==ScopedHeavenDrop.INPUT){
                    stop=true;
                    if(!c.slot.temporary()||h.getMode()!=0||h.getKeyNumber()!=c.slot.index()||!storage.getHeldSkills().contains(h))return false;
                    boolean keep=c.slot.perform(e,i,0,()->ScopedHeavenDrop.hold(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)));
                    stop=!keep;return keep;
                }
                boolean keep=c.slot.perform(e,i,c.adapter.mode(),()->c.adapter==SpiderCarapace.INPUT?SpiderCarapace.hold(e,i,h):c.adapter.projectile()&&ScopedCutShots.isCannon(i)
                    ?ScopedCutShots.holdCharge(e,t,i,c.slot.index(),h.getDuration(),()->i.onHeld(e,h.getDuration(),0)):i.onHeld(e,h.getDuration(),c.adapter.mode()));
                stop=!keep;return keep;
            }
            if(channel){stop=true;return false;} // Channel pulses are native held effects, not a release cast.
            float before=t.getHealth();var targetExistence=TensuraStorages.getExistenceFrom(t);double spiritBefore=targetExistence==null?0:targetExistence.getSpiritualHealth();stop=true;
            if (Settings.scopedAscensionSealer&&ScopedFields.SHADOW_BIND.equals(c.id)) {
                if (!ScopedAscensionSealer.release(e,t,i,h,()->release(storage,e,i,t,c.adapter,c.slot,c.prepared(),defenseFoe)))return false;
            } else if (!release(storage,e,i,t,c.adapter,c.slot,c.prepared(),defenseFoe)) return false;
            if(c.prepared()!=null)c.prepared().confirmLaunch();
            if(SerpentLance.species(e,i))SerpentLance.spent(e);
            if(c.adapter.role()==AciApi.Role.BUFF&&i.onCoolDown(c.adapter.mode()))s.lastBuff=l.getGameTime();
            if(!(c.adapter instanceof ScopedNightmareBodies)&&c.adapter!=ScopedConstellationMark.INPUT&&c.adapter!=ScopedAscensionDisintegration.INPUT&&c.adapter!=ScopedNuclearCollapse.INPUT&&c.adapter!=ScopedNuclearFlame.INPUT&&c.adapter!=ScopedStickyCharge.INPUT&&c.adapter!=ScopedChainReaction.INPUT&&c.adapter!=ScopedFoxHellSniper.INPUT&&c.adapter!=ScopedSkyCyclones.INPUT&&c.adapter!=ScopedArcaneBeams.INPUT&&c.adapter!=ScopedSlayerStrikeMarks.INPUT&&c.adapter!=SlayerHolds.INPUT&&c.adapter!=DemonChannels.INPUT&&c.adapter!=SlayerChannels.INPUT&&c.adapter!=ScopedDevilZeroth.INPUT&&c.adapter!=ScopedGravitySingularity.INPUT&&c.adapter!=ScopedGravityGodOrbit.INPUT&&c.adapter!=ScopedCoreCube.INPUT&&c.adapter!=ScopedNativeLightVolley.SOLAR&&c.adapter!=ScopedBloodTechniques.DISCS&&c.adapter!=ScopedBloodTechniques.METEOR&&!(c.adapter instanceof ScopedGraceZones)&&c.adapter!=ScopedIceEagles.INPUT&&!(c.adapter instanceof ScopedLegacyIceDragon)&&!(c.adapter instanceof SlayerVolley)&&c.adapter!=ScopedWoodFields.INPUT&&c.adapter!=ScopedRequip.INPUT&&!c.adapter.projectile()&&!SlayerMarks.delayed(c.adapter)&&!ScopedFields.tracked(c.adapter)&&!NightmaresLances.delayed(c.adapter)&&!NightmaresHammers.delayed(c.adapter)&&!NightmaresFloors.delayed(c.adapter)&&!NightmaresCannons.delayed(c.adapter)&&!NightmaresGeysers.delayed(c.adapter)&&!NightmaresBows.delayed(c.adapter)&&!NightmaresSaucers.delayed(c.adapter)&&!NightmaresUnlimited.delayed(c.adapter)){
                if(c.adapter.role()==AciApi.Role.DAMAGE){var after=TensuraStorages.getExistenceFrom(t);double spiritAfter=after==null?spiritBefore:after.getSpiritualHealth();boolean effective=t.getHealth()<before||spiritAfter<spiritBefore||!t.isAlive();if(effective||i.onCoolDown(c.adapter.mode()))observe(e,s,i,c.adapter.mode(),t.getUUID(),effective);}
                else if(c.adapter.role()==AciApi.Role.CONTROL){Boolean result=c.adapter.observedControl(t);if(result!=null&&(result||i.onCoolDown(c.adapter.mode())))observe(e,s,i,c.adapter.mode(),t.getUUID(),result);}
            }
            if(Settings.debug&&s.logged.size()<64){ResourceLocation marker=ResourceLocation.fromNamespaceAndPath("tensura_aci","released/"+c.id.getNamespace()+"/"+c.id.getPath()+"/"+c.adapter.mode());if(s.logged.add(marker))LOG.log(System.Logger.Level.INFO,"ACI native release requested: "+c.id+" mode="+c.adapter.mode()+" mob="+e.getUUID()+" cooldown="+i.getCoolDown(c.adapter.mode()));}
            return false;
        }catch(RuntimeException|LinkageError ex){stop=true;disable(e,s,ex);return false;}finally{finishHeldTick(stop,c,e,s,h,storage,input,l,tick,started);}
    }

    // Keep javac from inlining this cleanup at every return from the native held-skill dispatcher.
    private static void finishHeldTick(boolean stop, Cast c, Mob e, State s, TickingSkill h,
                                       SkillStorage storage, CastInput input, ServerLevel l, long tick, long started) {
        if(stop){if(c.adapter==ScopedKindness.INPUT)ScopedKindness.end(h,false);if(c.adapter instanceof ScopedInscribedBursts)ScopedInscribedBursts.end(e,c.instance.get());if(c.adapter==ScopedSkyDash.INPUT)ScopedSkyDash.finish(e,c.instance.get());if(c.adapter==ScopedShadowBinding.INPUT)ScopedShadowBinding.finish(e,c.instance.get());if(c.adapter==ScopedMentalTaunt.INPUT)ScopedMentalTaunt.finish(e,c.instance.get());if(c.adapter==ScopedBrilliantFlame.INPUT)ScopedBrilliantFlame.finish(e,c.instance.get());if(c.adapter==ScopedExterminateRay.INPUT)ScopedExterminateRay.finish(e,c.instance.get());if(c.adapter==ScopedTuskNails.INPUT)ScopedTuskNails.finish(e,c.instance.get());if(c.adapter==ScopedStickyCharge.INPUT)ScopedStickyCharge.firstFinished(e,c.instance.get());if(c.adapter==ScopedAnnihilationBloom.INPUT)ScopedAnnihilationBloom.finish(e,c.instance.get());if(c.adapter==ScopedChainReaction.INPUT)ScopedChainReaction.finish(e,c.instance.get());if(c.adapter==ScopedNuclearFlame.INPUT)ScopedNuclearFlame.finish(e,c.instance.get());if(c.adapter==ScopedNuclearCollapse.INPUT)ScopedNuclearCollapse.finish(e,c.instance.get());if(c.adapter==ScopedSwipe.INPUT)ScopedSwipe.finish(e);if(ScopedNativeSummons.owns(c.adapter))ScopedNativeSummons.finish(e);if(c.adapter==ScopedHiddenVoid.INPUT)ScopedHiddenVoid.finish(e);if(c.adapter instanceof ScopedFurnaceRecovery)ScopedFurnaceRecovery.finish(e);if(c.adapter==ScopedWoeRest.INPUT)ScopedWoeRest.finish(e);if(c.adapter==ScopedPiercingBlood.INPUT)ScopedPiercingBlood.finish(e,c.instance.get());if(c.adapter==ScopedZinthosMeditation.INPUT)ScopedZinthosMeditation.finish(e,c.instance.get());if(c.adapter==ScopedHatefulShiver.INPUT)ScopedHatefulShiver.finish(e,c.instance.get());if(c.adapter==ScopedZombieBreath.INPUT)ScopedZombieBreath.finish(e,c.instance.get());if(c.adapter==ScopedAgniWave.INPUT)ScopedAgniWave.finish(e);if(c.adapter==ScopedPatienceFortitude.INPUT)ScopedPatienceFortitude.finish(e);if(c.adapter instanceof ScopedStarvedCorrosion)ScopedStarvedCorrosion.finish(e);if(c.adapter==ScopedSteelAxoHaki.INPUT)ScopedSteelAxoHaki.finish(e);if(c.adapter==ScopedWrathReactor.INPUT)ScopedWrathReactor.finish(e,c.instance.get());if(c.adapter==ScopedFrostBlizzard.INPUT)ScopedFrostBlizzard.finish(e);if(c.adapter==ScopedMysticHarden.INPUT)ScopedMysticHarden.finish(e);if(c.adapter==ScopedMysticConstantHealth.INPUT)ScopedMysticConstantHealth.finish(e);if(c.adapter==ScopedNativeMegiddo.PREPARE)ScopedNativeMegiddo.finish(e,c.instance.get());if(c.adapter==ScopedLiquidizePillar.INPUT)ScopedLiquidizePillar.finish(e,c.instance.get());if(c.adapter==ScopedBenediction.INPUT)ScopedBenediction.finish(e,c.instance.get());if(c.adapter==ScopedFireChantBeam.CANNON)ScopedFireChantBeam.finish(e,c.instance.get());if(c.adapter instanceof ScopedArkTwin)ScopedArkTwin.finish(e,c.instance.get());if(c.adapter==ScopedMoonNightBlade.MOON)ScopedMoonNightBlade.finish(e,c.instance.get());if(c.adapter instanceof ScopedBattlewillMotion)ScopedBattlewillMotion.finish(e,c.instance.get());if(c.adapter instanceof ScopedBlackStorms)ScopedBlackStorms.finish(e,c.instance.get());if(c.adapter==ScopedExplosionField.INPUT)ScopedExplosionField.finish(e,c.instance.get());if(c.adapter==ScopedMarionette.INPUT)ScopedMarionette.finish(e,c.instance.get());if(c.adapter==ScopedMudHands.INPUT)ScopedMudHands.finish(e,c.instance.get());if(c.adapter instanceof ScopedEarthConstructs)ScopedEarthConstructs.finish(e,c.instance.get());if(c.adapter instanceof ScopedNativeAuraVolleys)ScopedNativeAuraVolleys.finish(e,c.instance.get());if(c.adapter==ScopedEscapeAnchor.INPUT)ScopedEscapeAnchor.finish(e,c.instance.get());if(c.adapter==ScopedFoxSpecialties.ANALYSIS)ScopedFoxSpecialties.finish(e,c.instance.get());if(c.adapter==ScopedFoxHellSniper.INPUT)ScopedFoxHellSniper.finishHold(e,c.instance.get());if(c.adapter==ScopedChargedFlight.INPUT)ScopedChargedFlight.finish(e);if(c.adapter instanceof ScopedLavaAssault||NightmaresQueuedFields.acid(c.adapter)||c.adapter==ScopedChantedSteel.INPUT&&ScopedChantedSteel.logsKey(c.instance.get()))ScopedAcidChant.finish(e);if(c.adapter==DemonChannels.INPUT)DemonChannels.finishGok(e,c.instance.get());if(c.adapter==ScopedNativeLightVolley.SOLAR)ScopedNativeLightVolley.finishPreparation(e,c.instance.get());if(c.adapter==ScopedBloodTechniques.DISCS||c.adapter==ScopedBloodTechniques.METEOR)ScopedBloodTechniques.finishPreparation(e,c.instance.get());if(c.adapter==ScopedThunderOrb.INPUT)ScopedThunderOrb.abandon(e);if(c.adapter instanceof ScopedChargeLances)ScopedChargeLances.abandon(e);if(c.adapter instanceof ScopedBlizzardFields)ScopedBlizzardFields.abandon(e);if(c.adapter instanceof ScopedFlameJails)ScopedFlameJails.abandon(e);if(c.adapter instanceof ScopedAspectualJails)ScopedAspectualJails.abandon(e);if(GrimoireBursts.tracked(c.adapter))GrimoireBursts.finishFireHold(e,c.instance.get());if(c.adapter==SlayerCoatings.INPUT&&SlayerCoatings.hazard(c.instance.get())||c.adapter==ScopedSkyCyclones.INPUT||c.adapter==ScopedArcaneBeams.INPUT||c.adapter==ScopedSlayerStrikeMarks.INPUT||c.adapter==SlayerZones.INPUT||c.adapter==SlayerBursts.INPUT||c.adapter==SlayerRushes.INPUT||c.adapter==ScopedGravitySingularity.INPUT||c.adapter==ScopedDevilZeroth.INPUT||c.adapter==ScopedGravityGodOrbit.INPUT||c.adapter==SlayerSlams.INPUT&&SlayerSlams.nativeFission(c.instance.get()))ScopedGoldDevilCharge.finish(e,c.instance.get());ScopedCoreClouds.finishAntiWindup(e,c.adapter);if(c.adapter.projectile()&&ScopedCutShots.isCannon(c.instance.get()))ScopedCutShots.finishCharge(e,c.instance.get());if(c.adapter instanceof ScopedBattlewillHolds)ScopedBattlewillHolds.finish(e);if(c.adapter==SpiderCarapace.INPUT)SpiderCarapace.finish(e,c.instance.get(),h);finishAddonBreath(c,e,storage,h);finishMysticismBreath(c,e,storage,h);finishComet(c,e,h);finishNightmarePhoton(c,e,h);if(c.adapter==ScopedThousandCuts.INPUT)ScopedThousandCuts.finish(e,c.instance.get(),h.getDuration());if(c.adapter instanceof ScopedHazyPetals)ScopedHazyPetals.finish(e,c.instance.get());c.finish();s.cast=null;s.next=e.level().getGameTime()+40;}input.restore(e,c.adapter);BUDGETS.computeIfAbsent(l,k->new DecisionBudget(tick)).recordHold(tick,System.nanoTime()-started);
    }
    static void projectileOutcome(Mob e,LivingEntity target,ResourceLocation id,boolean effective){
        delayedOutcome(e,target,id,effective,"projectile");
    }
    static void fieldOutcome(Mob e,LivingEntity target,ResourceLocation id){
        delayedOutcome(e,target,id,true,"field");
    }
    static void snakeEyeOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill){
        var state=STATES.get(actor);
        if(state!=null&&!state.failed&&Settings.enabled)observe(actor,state,skill,SnakeEyeChannel.MODE,target.getUUID(),true);
    }
    static void blackLightningOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill,boolean effective){
        var storage=SkillAPI.getSkillsFrom(actor);
        var id=skill.getSkillId();
        if(storage!=null&&id!=null&&(BlackLightningPress.ID.equals(id)||MysticLightningRoutes.lane(skill)!=null||ScopedCoreThunder.matches(skill))&&storage.getSkill(id).orElse(null)==skill)
            delayedOutcome(actor,target,id,effective,"bolt");
    }
    static void gravityFieldOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill){
        var state=STATES.get(actor);
        var storage=SkillAPI.getSkillsFrom(actor);
        if(state!=null&&!state.failed&&Settings.enabled&&eligibleEntity(actor)&&storage!=null
            &&storage.getSkill(GravitySelf.ID).orElse(null)==skill)
            observe(actor,state,skill,GravityArea.MODE,target.getUUID(),true);
    }
    static void woodFieldOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill){
        if(ScopedWoodFields.adapter(skill)!=null)delayedOutcome(actor,target,skill.getSkillId(),true,"wood_field");
    }
    static void requipOutcome(Mob actor,LivingEntity target,ManasSkillInstance skill){
        if(ScopedRequip.adapter(skill)!=null)delayedOutcome(actor,target,skill.getSkillId(),true,"requip");
    }
    private static void delayedOutcome(Mob e,LivingEntity target,ResourceLocation id,boolean effective,String kind){
        if(!(e.level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        State s=STATES.get(e);if(s==null||s.failed||!Settings.enabled||!eligibleEntity(e))return;
        var storage=SkillAPI.getSkillsFrom(e);if(storage==null)return;
        var i=storage.getSkill(id).orElse(null);
        if(i==null||!observe(e,s,i,0,target.getUUID(),effective))return;
        if(Settings.debug&&s.logged.size()<64){var marker=ResourceLocation.fromNamespaceAndPath("tensura_aci","impact/"+id.getNamespace()+"/"+id.getPath());if(s.logged.add(marker))LOG.log(System.Logger.Level.INFO,"ACI "+kind+" impact: "+id+" mob="+e.getUUID()+" damageObserved="+effective);}
    }
    static void releaseOwnerHealOnLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !(event.getEntity() instanceof Mob actor)) return;
        ScopedExterminateRay.leave(actor);
        State state = STATES.get(actor);
        if (state != null && state.cast != null && state.cast.level.get() == level) {
            if(state.cast.adapter==ScopedFoxSpecialties.ANALYSIS)ScopedFoxSpecialties.finish(actor,state.cast.instance.get());
            state.cast.finish(true);
        }
    }

    static Map<String, Double> encounterMemory(Mob mob) {
        var state = STATES.get(mob);
        return state == null ? Map.of() : Map.copyOf(state.memory);
    }

    static void clearMemory(Mob mob) {
        var state = STATES.get(mob);
        if (state != null) state.memory.clear();
        CombatMemory.clear(mob);
    }

    static void setAdminDisabled(Mob mob, boolean disabled) {
        var data = mob.getPersistentData();
        if (disabled) data.putInt(ADMIN_DISABLED, 1);
        else data.remove(ADMIN_DISABLED);
    }

    static String status(Mob mob) {
        var state = STATES.get(mob);
        if (!Settings.enabled) return "disabled in server configuration";
        if (mob.getPersistentData().getBoolean(ADMIN_DISABLED)) return "disabled by an operator";
        if (!eligibleEntity(mob)) return "casting disabled for this entity type";
        if (state != null && state.failed) return "disabled after a runtime error";
        if (state != null && state.cast != null) {
            var cast = state.cast;
            return "casting " + cast.id + " mode " + cast.adapter.mode() + " for " + cast.held.getDuration() + " ticks";
        }
        var storage = SkillAPI.getSkillsFrom(mob);
        return "idle, profile " + profile(mob,storage).name().toLowerCase(Locale.ROOT)
            + ", encounter observations " + (state == null ? 0 : state.memory.size());
    }

    private static String abilityKey(ResourceLocation id,int mode){return id.toString()+"/mode/"+mode;}
    private static double memory(Mob e,State s,String key){Double value=s.memory.get(key);return value!=null?value:CombatMemory.read(e,s.opponent,key);}
    private static boolean observe(Mob e, State s, ManasSkillInstance i, int mode, UUID opponent, boolean effective) {
        if (!CombatMemory.record(e, s.opponent, s.memory, opponent, abilityKey(i.getSkillId(), mode), effective, s.profile)) return false;
        if (Settings.specialization && Objects.equals(s.opponent, opponent)) {
            for (var a : AciApi.adapters(i)) if (a.mode() == mode) {
                s.specialty.observe(a.role(), effective);
                break;
            }
        }
        String family = ResistanceLearning.family(i);
        if (Settings.resistanceLearning && family != null) {
            CombatMemory.record(e, s.opponent, s.memory, opponent, "family/" + family, effective, s.profile);
        }
        return true;
    }

    private static Policy.Profile profile(Mob e,SkillStorage storage){if(Settings.manasProfile){var rs=RaceAPI.getRaceFrom(e);if(rs!=null){var id=rs.getRace().map(r->java.util.Objects.toString(r.getRaceId(), "")).orElse("");if(TacticalPolicy.raceProfile(true,id,Policy.Profile.INSTINCTIVE)==Policy.Profile.MANAS)return Policy.Profile.MANAS;}}int n=0;boolean tactical=false;for(var i:storage.getLearnedSkills()){if(++n>256)break;if(i.getSkillId()==null)continue;String path=i.getSkillId().getPath();String ns=i.getSkillId().getNamespace();if(ns.equals("trnightmare")&&path.equals("raphael"))return Policy.Profile.ANALYTICAL;if(!ns.equals("tensura"))continue;if(path.equals("great_sage")||path.equals("raphael"))return Policy.Profile.ANALYTICAL;if(path.equals("sage")||path.equals("thought_acceleration"))tactical=true;}return tactical?Policy.Profile.TACTICAL:Policy.Profile.INSTINCTIVE;}
    private static void disable(Mob e,State s,Throwable ex){if(!s.failed){s.failed=true;LOG.log(System.Logger.Level.ERROR,"ACI disabled for mob "+e.getUUID(),ex);}}
}
