package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;

/** One opportunity within the real Manas tick. No manual skill tick, toggle or press. */
public final class ScopedStatusQuo {
    private enum Form {
        STASIS("stasis","StasisSkill",2), CADENCE("cadence","CadenceSkill",6),
        GABRIEL("gabriel","GabrielSkill",9);
        final ResourceLocation id;
        final String type;
        final int modes;
        Form(String path,String name,int modes){
            id=ResourceLocation.parse("trnightmare:"+path);
            type="com.github.hvnbael.trnightmare.ability.skill."+(path.equals("gabriel")?"ultimate.":"unique.")+name;
            this.modes=modes;
        }
    }
    private static final ResourceLocation COOK=ResourceLocation.parse("tensura:cook");
    private static final ThreadLocal<Pass> RUN=new ThreadLocal<>();
    private static final class Pass {
        final GoblinEntity actor;
        final Zombie target;
        final SkillStorage book;
        final ServerLevel level;
        final long tick;
        final Form form;
        final ManasSkillInstance instance;
        final NativeSlot slot;
        final AttributeModifier wound;
        final float severance;
        boolean attempted,accepted,spent;
        Pass(GoblinEntity a,Zombie t,SkillStorage b,ServerLevel w,Form f,ManasSkillInstance i,NativeSlot s,
             AttributeModifier cut,float loss){
            actor=a; target=t; book=b; level=w; tick=w.getGameTime(); form=f; instance=i; slot=s;
            wound=cut; severance=loss;
        }
        boolean current(){
            if(!enabled()||level.getGameTime()!=tick||actor.getTarget()!=target)return false;
            var next=prepare(actor,book,level);
            return next!=null&&next.form==form&&next.instance==instance&&next.target==target
                &&next.severance==severance&&next.wound==wound&&next.slot.index()==slot.index()
                &&next.slot.original()==slot.original()&&next.slot.preset()==slot.preset();
        }
    }
    private static boolean enabled(){
        return Settings.scopedStatusQuo&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches();
    }
    private static Pass prepare(GoblinEntity a,SkillStorage b,ServerLevel w){
        if(a.level()!=w||!(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class
            ||t.getTarget()!=a||!w.getServer().isSameThread()||t.level()!=w||SkillAPI.getSkillsFrom(a)!=b)return null;
        Form f=null;
        ManasSkillInstance i=null;
        for(var variant:Form.values()){
            var learned=b.getSkill(variant.id).orElse(null);
            if(learned==null)continue;
            if(i!=null)return null; // Never stack a precursor and its successor.
            f=variant;
            i=learned;
        }
        if(i==null)return null;
        if(!f.id.equals(i.getSkillId())||!(i.getSkill() instanceof TensuraSkill k)||!f.type.equals(k.getClass().getName())
            ||i.getModes()!=f.modes||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!b.getHeldSkills().isEmpty()
            ||b.getLearnedSkills().size()>128||b.getLearnedSkills().stream().anyMatch(x->x.isToggled()))return null;
        var health=a.getAttribute(Attributes.MAX_HEALTH);
        var fx=TensuraStorages.getEffectFrom(a);
        if(health==null||fx==null)return null;
        var cut=health.getModifier(COOK);
        float loss=fx.getSeveranceAmount();
        if(!Float.isFinite(loss)||loss<0||loss==0&&cut==null
            ||cut!=null&&(cut.operation()!=AttributeModifier.Operation.ADD_VALUE||!Double.isFinite(cut.amount())||cut.amount()>=0))return null;
        if(w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInvulnerable()||t.isInvulnerable()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)
            ||a.isAlliedTo(t)||t.isAlliedTo(a)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||NativeOrigins.changing(a)
            ||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||!a.getActiveEffects().isEmpty()||a.getPersistentData().contains("trnightmare_stasis_mp_floor")
            ||a.getPersistentData().contains("trnightmare_stasis_aura_floor")
            ||i.getTag()!=null&&(i.getTag().contains("trn_stasis_air_wall")||i.getTag().contains("trn_cadence_air_wall")))return null;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||slots.isAbilityInActivePreset(k)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||k.getMagiculeCost(a,i,0)!=0||k.getAuraCost(a,i,0)!=0)return null;
        for(int m=0;m<f.modes;m++)if(i.onCoolDown(m))return null;
        var s=NativeSlot.choose(a,i,0,true);
        return s!=null&&s.temporary()?new Pass(a,t,b,w,f,i,s,cut,loss):null;
    }
    public static void cycle(LivingEntity e,Skills skills,Runnable original){
        if(!Settings.scopedStatusQuo||!(e instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel w)||!(skills instanceof SkillStorage b)||RUN.get()!=null||!enabled()){
            original.run();return;
        }
        var pass=prepare(a,b,w);
        if(pass==null){original.run();return;}
        RUN.set(pass);
        try{original.run();}finally{RUN.remove();}
    }
    public static boolean canTick(ManasSkillInstance i,LivingEntity e,BooleanSupplier original){
        var p=RUN.get();
        if(p==null||p.actor!=e||p.instance!=i)return original.getAsBoolean();
        if(p.attempted)return false;
        p.attempted=true;
        if(!p.current()){RUN.remove();return original.getAsBoolean();}
        // Return the genuine eligibility result and let Manas run its own PRE_TICK veto.
        p.accepted=p.slot.perform(p.actor,i,0,original);
        return p.accepted;
    }
    public static void pulse(ManasSkillInstance i,LivingEntity e,Runnable original){
        var p=RUN.get();
        if(p==null||p.actor!=e||p.instance!=i){original.run();return;}
        if(!p.accepted||p.spent)return;
        p.spent=true;
        if(p.current())p.slot.perform(p.actor,i,0,()->{original.run();return true;});
    }
    private ScopedStatusQuo(){}
}
