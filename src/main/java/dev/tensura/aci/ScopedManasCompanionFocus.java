package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.skill.ultimate.ManasCompanionSkill;
import com.github.hvnbael.trnightmare.feature.ego.helper.ManasSkillEligibilityHelper;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;

/** Lend a real empty slot to the learned *linked Ultimate* only while Nightmare reads its slot.
 * The slot is gone before any hit, death, save, area effect, or secondary companion can execute.
 * No extra callbacks, synthetic ego, active skill cast, forged mode or fabricated learn state. */
public final class ScopedManasCompanionFocus {
    public enum Event { TICK, HIT, TAKEN, DEATH }
    private record Frame(Mob owner,Mob foe,ManasSkillInstance companion){}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.skill.ultimate.";
    private static String type(String id,Event e){
        return switch(id){
            case "greedy_manas" -> e==Event.TICK?"GreedyManasSkill":null;
            case "joyful_manas" -> e==Event.TICK?"JoyfulManasSkill":null;
            case "wise_manas" -> e==Event.TICK?"WiseManasSkill":null;
            case "gluttony_manas" -> e==Event.TICK?"GluttonyManasSkill":null;
            case "wrath_manas" -> e==Event.HIT?"WrathManasSkill":null;
            case "nun_manas" -> e==Event.HIT?"NunManasSkill":null;
            case "envy_manas" -> e==Event.TAKEN?"EnvyManasSkill":null;
            case "justice_manas" -> e==Event.TAKEN?"JusticeManasSkill":null;
            case "lust_manas" -> e==Event.TAKEN?"LustManasSkill":null;
            case "sloth_manas" -> e==Event.TAKEN?"SlothManasSkill":null;
            case "hopeful_manas" -> e==Event.DEATH?"HopefulManasSkill":null;
            default -> null;
        };
    }
    private static boolean genuine(Mob a,ManasSkillInstance i){
        var skills=SkillAPI.getSkillsFrom(a);
        return i!=null&&skills!=null&&i.getSkillId()!=null&&!i.isTemporarySkill()&&!i.shouldRemove()
            &&!i.isSubInstance()&&i.getParentSkill()==null&&i.getOwningStorage()==skills
            &&skills.getSkill(i.getSkillId()).orElse(null)==i;
    }
    public static boolean around(Event e,ManasSkillInstance i,LivingEntity actor,LivingEntity hit,DamageSource damage,BooleanSupplier stock){
        Frame parent=ACTIVE.get();
        if(parent!=null){ // A nested event cannot inherit its caller's temporary focus.
            ACTIVE.remove();try{return stock.getAsBoolean();}finally{ACTIVE.set(parent);}
        }
        if(!Settings.scopedManasCompanionFocus||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!(a.getTarget() instanceof Mob t)||i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace()))return stock.getAsBoolean();
        var id=i.getSkillId().getPath();var cls=type(id,e);
        if(cls==null||i.getSkill()==null||!(PREFIX+cls).equals(i.getSkill().getClass().getName())
            ||!genuine(a,i)||ScopedNightmareSlotReactions.occupied())return stock.getAsBoolean();
        if(e!=Event.TICK){
            var source=e==Event.HIT?a:t;
            if(damage==null||damage.getEntity()!=source||e==Event.HIT&&hit!=t)return stock.getAsBoolean();
            var direct=damage.getDirectEntity();
            if(direct!=source&&(!(direct instanceof Projectile p)||p.getOwner()!=source))return stock.getAsBoolean();
        }
        if(e==Event.DEATH){
            // isAlive() becomes false at zero health; don't apply ordinary living-duel checks to a real death callback.
            if(a.isRemoved()||a.isNoAi()||a.getHealth()>0||a==t||t.level()!=w||t.isNoAi()||!t.isAlive()||t.getTarget()!=a
                ||a.isAlliedTo(t)||t.isAlliedTo(a)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
                ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
                ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||StockCastOwnership.blocksAci(a))return stock.getAsBoolean();
        }else if(!ScopedNightmareSlotReactions.ordinary(a,t))return stock.getAsBoolean();
        var learned=SkillAPI.getSkillsFrom(a);
        if(!learned.getHeldSkills().isEmpty())return stock.getAsBoolean();
        ACTIVE.set(new Frame(a,t,i));try{return stock.getAsBoolean();}finally{ACTIVE.remove();}
    }
    public static boolean read(ManasCompanionSkill provider,ResourceLocation ego,TensuraSkill skill,LivingEntity actor,ManasSkillInstance base,BooleanSupplier nativeRead){
        var f=ACTIVE.get();
        if(f==null||f.owner!=actor||f.companion.getSkill()!=provider||base==null||skill!=base.getSkill()
            ||!genuine(f.owner,base)||!genuine(f.owner,f.companion)||base.isToggled()||provider.baseInstance(actor)!=base
            ||com.github.hvnbael.trnightmare.feature.ego.api.EgoAPI.getFrom(actor)==null
            ||!ManasSkillEligibilityHelper.isEligible(actor,ego,base.getSkillId())||!base.canInteractSkill(actor))return nativeRead.getAsBoolean();
        var book=TensuraStorages.getAbilityFrom(actor);
        if(book==null||book.isAbilityInActivePreset(base.getSkill()))return nativeRead.getAsBoolean();
        // Reuse the first provider-slottable mode; no unrelated or occupied slot may be displaced.
        // The original gate asks for any mode, not for a particular mode or an active cast.
        for(int mode=0;mode<base.getModes();mode++){
            var slot=NativeSlot.choose(f.owner,base,mode,true);
            if(slot==null||!slot.temporary())continue;
            String path=f.companion.getSkillId().getPath();
            int radius=path.equals("gluttony_manas")?12:path.equals("joyful_manas")?32:0;
            if(radius>0&&!actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(radius),
                x->x!=actor&&x!=f.foe&&x.isAlive()).isEmpty())break;
            boolean[] ran={false},result={false};
            slot.perform(f.owner,base,mode,()->{ran[0]=true;result[0]=nativeRead.getAsBoolean();return true;});
            if(ran[0])return result[0];
            break;
        }
        return nativeRead.getAsBoolean();
    }
    private ScopedManasCompanionFocus(){}
}
