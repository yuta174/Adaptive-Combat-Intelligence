package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** One scoped synchronous native press, authentic tick zero, then real stored release. */
public final class ScopedHeroHakiInput {
    public interface BoundStorage {}
    public interface BoundInstance {java.util.List<Integer> aci$heroCooldowns();}
    public interface BoundSkill {}
    private static final ThreadLocal<Session> LIVE=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class Session{
        final Mob a,t;final SkillStorage storage;final ManasSkillInstance i;final int key,mode;
        final AttributeInstance speed;final ResourceLocation modifier;
        boolean pressed,releasing;
        TickingSkill held;AttributeModifier owned;
        Session(Mob a,Mob t,SkillStorage storage,ManasSkillInstance i,int key,int mode){
            this.a=a;this.t=t;this.storage=storage;this.i=i;this.key=key;this.mode=mode;
            speed=a.getAttribute(Attributes.MOVEMENT_SPEED);
            modifier=mode==0?i.getSkillId():ResourceLocation.parse("trnightmare:true_hero_haki");
        }
        boolean slot(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),mode)
                &&SkillAPI.getSkillsFrom(a)==storage&&storage.getSkill(i.getSkillId()).orElse(null)==i;
        }
        boolean authority(){
            return slot()&&OriginsHeldFields.extendedCandidate(a,t,i)&&OriginsHeldFields.input(i).mode()==mode;
        }
        boolean hasSpeed(){return owned!=null&&speed!=null&&speed.getModifier(modifier)==owned;}
    }
    static boolean dispatch(Mob a,LivingEntity target,SkillStorage book,ManasSkillInstance i,int key,int mode,BooleanSupplier nativePress){
        if(LIVE.get()!=null||!(target instanceof Mob t)||!((Object)book instanceof BoundStorage)||!(i.getSkill() instanceof BoundSkill)
            ||!book.getHeldSkills().isEmpty()||!OriginsHeldFields.expanded(i))return false;
        var f=new Session(a,t,book,i,key,mode);
        if(f.speed==null||f.speed.getModifier(f.modifier)!=null||!f.authority())return false;
        // Do not let a stale serialized native slot lose the provider's cooldown. No list is fabricated.
        if(!(i instanceof BoundInstance tracked)||tracked.aci$heroCooldowns().size()<=mode)return false;
        LIVE.set(f);
        try{
            if(!nativePress.getAsBoolean()||!f.pressed||!f.hasSpeed()||!f.authority()||book.getHeldSkills().size()!=1)return false;
            var h=book.getHeldSkills().getFirst();
            if(!h.matches(i.getSkill(),mode,key)||h.getDuration()!=0)return false;
            f.held=h;
            boolean committed=OriginsHeldFields.pulse(a,t,i,h.getDuration(),()->{
                if(!f.hasSpeed()||!f.authority())return false;
                return i.onHeld(a,0,mode);
            },()->{
                f.releasing=true;
                try{book.handleSkillRelease(i,key,mode,true);}finally{f.releasing=false;}
            });
            return committed;
        }catch(Decline veto){return false;}
        finally{
            if(f.held!=null)book.getHeldSkills().remove(f.held);
            else if(f.pressed)book.getHeldSkills().removeIf(h->h.matches(i.getSkill(),mode,key));
            if(f.hasSpeed())f.speed.removeModifier(f.modifier);
            LIVE.remove();
        }
    }
    public static void calledPress(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=LIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.pressed||f.i!=i||f.key!=key||f.mode!=mode||!f.authority())throw new Decline();
        f.pressed=true;stock.run();
    }
    public static void calledRelease(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var f=LIVE.get();if(f==null||f.a!=a){stock.run();return;}
        // Real native callback; don't force a cooldown on cancelled or altered releases.
        if(!f.releasing||f.i!=i||f.key!=key||f.mode!=mode||tick!=0||!f.slot()||!f.hasSpeed())throw new Decline();
        stock.run();
    }
    public static void add(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,AttributeModifier m,Runnable stock){
        var f=LIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.i!=i||f.mode!=mode||f.owned!=null||m==null||f.speed!=stat||!f.pressed||!f.authority()
            ||!f.modifier.equals(m.id())||m.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ||!Double.isFinite(m.amount())||Math.abs(m.amount()+.95D)>1e-9||stat.getModifier(f.modifier)!=null)throw new Decline();
        f.owned=m;stock.run();
    }
    public static boolean remove(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,ResourceLocation id,
            boolean duringAdd,BooleanSupplier stock){
        var f=LIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||f.mode!=mode||f.speed!=stat||!f.modifier.equals(id))throw new Decline();
        if(duringAdd){
            if(!f.authority()||stat.getModifier(id)!=null)throw new Decline();
            return false;
        }
        return f.hasSpeed()&&stock.getAsBoolean();
    }
    private ScopedHeroHakiInput(){}
}
