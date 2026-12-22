package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ability.IAbility;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;

/** Native Cook, only an unmastered Chaotic Fate on the existing exact stock melee touch. */
public final class ScopedCookTouch {
    public static final String CLASS="io.github.manasmods.tensura.ability.skill.unique.CookSkill";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:cook");
    private static final String ARM="ChaoticFateActivated",LEARNED="cook.chaotic_fate";
    private static final ThreadLocal<Frame> CALL=new ThreadLocal<>();
    private ScopedCookTouch(){}

    private static final class Frame {
        final Mob a,t; final ServerLevel w; final DamageSource raw;
        SkillStorage book; ManasSkillInstance i; Changeable<Float> box; NativeSlot slot;
        CompoundTag tag; Tag beforeArm,ourArm;
        IExistence energy; double mp,ap;
        AttributeInstance stat; AttributeModifier mod; Map<ResourceLocation,AttributeModifier> permanent;
        TickingSkill record; IAbility abilities; List<AbilitySlot> slots; AbilitySlot borrowed; int startDepth;
        float proposed,oldHp,finalHp;
        boolean slotForeign,pressing,pressSelected,pressBody,touch,entered,installing,declined,tagForeign,writing,received,committed;
        Runnable mastery,cooldown,sound;
        Frame(Mob a,Mob t,ServerLevel w,DamageSource raw){this.a=a;this.t=t;this.w=w;this.raw=raw;}
    }
    static boolean enabled(){
        return Settings.scopedCookTouch&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matches();
    }
    private static boolean scene(Frame f){
        return enabled()&&f.w.getServer().isSameThread()&&f.a.level()==f.w&&f.t.level()==f.w
            &&f.w.getEntity(f.a.getUUID())==f.a&&f.w.getEntity(f.t.getUUID())==f.t&&f.a.getTarget()==f.t&&f.t.getTarget()==f.a
            &&f.a.isAlive()&&f.t.isAlive()&&!f.a.isRemoved()&&!f.t.isRemoved()&&!f.a.isShiftKeyDown()&&!f.a.isSleeping()
            &&f.a.getActiveEffects().isEmpty()&&f.t.getActiveEffects().isEmpty()&&f.t.getAbsorptionAmount()==0F
            &&!f.a.isPassenger()&&!f.a.isVehicle()&&!f.t.isPassenger()&&!f.t.isVehicle()
            &&!StockCastOwnership.blocksAci(f.a)&&!StockCastOwnership.blocksAci(f.t)&&!SpellcraftPriority.blocks(f.a)
            &&!NativeOrigins.changing(f.a)&&!NativeOrigins.changing(f.t)&&!Combat.operatorDisabled(f.a)
            &&NativeOwnership.confirmedUnowned(f.a)&&NativeOwnership.confirmedUnowned(f.t)&&NativeOwnership.singleOwnerLane(f.a,f.t,null)
            &&f.w.getNearestPlayer(f.a,64)==null&&f.w.getNearestPlayer(f.t,64)==null&&f.a.distanceToSqr(f.t)<=16D&&f.a.hasLineOfSight(f.t);
    }
    private static boolean held(Frame f){
        return f.book!=null&&f.book==SkillAPI.getSkillsFrom(f.a)&&f.book.getOwner()==f.a&&f.book.getSkill(ID).orElse(null)==f.i
            &&f.tag!=null&&!f.i.isSubInstance()&&!f.i.isTemporarySkill()&&!f.i.shouldRemove()&&!f.i.isToggled()&&f.i.getTag()==f.tag
            &&!f.tag.getBoolean("Handled")&&!f.tagForeign&&!f.i.onCoolDown(0)&&f.energy!=null
            &&f.energy==TensuraStorages.getExistenceFrom(f.a)&&f.energy.getMagicule()==f.mp&&f.energy.getAura()==f.ap;
    }
    private static boolean exactSlot(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);
        if(b==null||b!=f.abilities||f.slot==null||f.slotForeign||b.getActivePreset()!=f.slot.preset())return false;
        var slots=b.getAbilitySlots(f.slot.preset());int key=f.slot.index();
        if(slots==null||slots!=f.slots||key<0||key>=slots.size()||!f.slot.original().isEmpty())return false;
        if(f.borrowed==null)return slots.get(key)==f.slot.original()&&!b.isAbilityInActivePreset(f.i.getSkill());
        return slots.get(key)==f.borrowed&&f.borrowed.getSkill()==f.i.getSkill()&&f.borrowed.getMode()==0
            &&b.isAbilityInActivePreset(key,f.i.getSkill(),0);
    }
    private static boolean sameRaw(Frame f){
        Float n=f.box==null?null:f.box.get();
        return n!=null&&Float.isFinite(n)&&n.floatValue()==f.proposed;
    }
    private static boolean viable(Frame f){
        return f.stat==f.t.getAttribute(Attributes.MAX_HEALTH)&&f.stat.getModifiers().isEmpty()
            &&f.stat.getBaseValue()==20D&&f.stat.getValue()==20D&&f.t.getMaxHealth()==20F
            &&Float.isFinite(f.proposed)&&f.proposed>0F&&f.proposed<=6F&&sameRaw(f)
            &&Float.isFinite(f.oldHp)&&f.oldHp==f.t.getHealth()&&f.oldHp<=20F-f.proposed&&f.oldHp>=f.proposed+4F;
    }
    private static boolean learned(Frame f){
        if(f.i==null||!(f.i.getSkill() instanceof TensuraSkill k)||!(k instanceof Woven)||!CLASS.equals(k.getClass().getName())
            ||!ID.equals(f.i.getSkillId())||f.i.getModes()!=1||f.i.getMastery()<0D||!Double.isFinite(f.i.getMastery())
            ||f.i.isMastered(f.a)||f.tag==null||f.tag.getBoolean("Handled")||f.tag.getBoolean(ARM))return false;
        var root=(UniqueSkillConfig)ConfigRegistry.getConfig(UniqueSkillConfig.class);var cfg=root==null?null:root.Cook;
        double learn=k.getLearningPointRequirement(f.i,f.a,0),master=f.a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return cfg!=null&&cfg.hpReducedMultiplier==1D&&Double.isFinite(learn)&&learn>0D&&Double.isFinite(f.tag.getDouble(LEARNED))
            &&f.tag.getDouble(LEARNED)>=learn&&Double.isFinite(master)&&master>=0D&&f.i.getMastery()+master<f.i.getMaxMastery()
            &&k.getMagiculeCost(f.a,f.i,0)==0D&&k.getAuraCost(f.a,f.i,0)==0D
            &&f.i.canInteractSkill(f.a)&&f.i.canActivateSkill(f.a,0);
    }
    static boolean envelope(Mob a,Mob t,ServerLevel w,DamageSource raw,BooleanSupplier stock){
        if(!enabled()||CALL.get()!=null)return stock.getAsBoolean();
        var f=new Frame(a,t,w,raw);CALL.set(f);
        try {
            boolean result=stock.getAsBoolean();
            if(result&&f.received&&f.mastery!=null&&f.cooldown!=null&&f.sound!=null&&f.permanent!=null&&!f.declined
                &&scene(f)&&held(f)&&f.t.getHealth()==f.finalHp&&f.finalHp>1F&&f.stat==f.t.getAttribute(Attributes.MAX_HEALTH)
                &&f.stat.getModifier(ID)==f.mod&&f.stat.getValue()==20D-(double)f.proposed&&f.permanent.get(ID)==null){
                // Same native modifier object. Its stat effect was already visible to damage calculation.
                // Persist only a real surviving hit, never a canceled touch or foreign replaced stat.
                f.permanent.put(ID,f.mod);
                f.committed=f.permanent.get(ID)==f.mod;
                if(f.committed){
                    f.mastery.run();
                    if(held(f)){
                        f.cooldown.run();
                        if(f.book==SkillAPI.getSkillsFrom(f.a)&&f.book.getSkill(ID).orElse(null)==f.i
                          &&f.i.getCoolDown(0)==1&&f.t.getHealth()>1F&&f.stat.getModifier(ID)==f.mod)f.sound.run();
                    }
                }
            }
            return result;
        }finally{
            try{
                if(!f.committed&&f.stat!=null&&f.mod!=null&&f.stat.getModifier(ID)==f.mod
                    &&(f.permanent==null||f.permanent.get(ID)==null))f.stat.removeModifier(f.mod);
                closeArm(f);
            }finally{CALL.remove();}
        }
    }
    static boolean learnedTouch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,Changeable<Float> box,BooleanSupplier stock){
        var f=CALL.get();
        if(f==null||f.i!=null||i==null||!ID.equals(i.getSkillId())||f.a!=a||f.t!=t||f.raw!=raw||box==null
            ||!ScopedAscensionContact.originalTouch(a,t,raw,box)||!scene(f))return stock.getAsBoolean();
        var book=SkillAPI.getSkillsFrom(a);var prey=SkillAPI.getSkillsFrom(t);Float n=box.get();
        if(n==null||!Float.isFinite(n)||n<=0F||prey==null||!prey.getLearnedSkills().isEmpty()||book==null||book.getOwner()!=a
            ||book.getLearnedSkills().size()!=1||book.getSkill(ID).orElse(null)!=i||!book.getHeldSkills().isEmpty())return stock.getAsBoolean();
        for(EquipmentSlot slot:EquipmentSlot.values())if(!a.getItemBySlot(slot).isEmpty()||!t.getItemBySlot(slot).isEmpty())return stock.getAsBoolean();
        f.book=book;f.i=i;f.box=box;f.proposed=n;f.stat=t.getAttribute(Attributes.MAX_HEALTH);f.oldHp=t.getHealth();f.tag=i.getTag();
        f.energy=TensuraStorages.getExistenceFrom(f.a);
        if(f.energy==null||!Double.isFinite(f.mp=f.energy.getMagicule())||!Double.isFinite(f.ap=f.energy.getAura())
            ||f.stat==null||!held(f)||!learned(f)||!viable(f))return stock.getAsBoolean();
        f.beforeArm=f.tag.get(ARM);
        f.slot=NativeSlot.choose(f.a,i,0,true);
        if(f.slot==null||!f.slot.temporary()||f.slot.original().getSkill()!=null)return stock.getAsBoolean();
        f.abilities=TensuraStorages.getAbilityFrom(f.a);
        if(f.abilities==null)return stock.getAsBoolean();
        f.slots=f.abilities.getAbilitySlots(f.slot.preset());
        if(!exactSlot(f))return stock.getAsBoolean();
        // Native AbilityHandler requires the real slot for the press only; never persist our borrowed entry.
        int key=f.slot.index();
        f.borrowed=new AbilitySlot(i.getSkill(),0);
        boolean started=false;
        f.pressing=true;
        try{
            f.slots.set(key,f.borrowed);
            if(exactSlot(f))started=f.book.startHoldSkill(i,key,0);
        }finally{
            f.pressing=false;
            if(f.record!=null)f.book.getHeldSkills().removeIf(h->h==f.record);
            if(!f.slotForeign&&key<f.slots.size()&&f.slots.get(key)==f.borrowed&&f.borrowed.getSkill()==i.getSkill()
                &&f.borrowed.getMode()==0)f.slots.set(key,f.slot.original());
            f.borrowed=null;
        }
        if(f.tagForeign||f.ourArm==null)return stock.getAsBoolean();
        if(!started||f.record==null||!f.tag.getBoolean(ARM)||f.declined||!held(f)||!scene(f)||!viable(f)||!exactSlot(f)
            ||!f.book.getHeldSkills().isEmpty())return true;
        return stock.getAsBoolean();
    }
    public static boolean start(SkillStorage book,ManasSkillInstance offered,int key,int mode,BooleanSupplier stock){
        var f=CALL.get();
        if(f==null||f.book!=book||!f.pressing||offered!=f.i||key!=f.slot.index()||mode!=0)return stock.getAsBoolean();
        int previous=f.startDepth++;
        if(previous>0)f.declined=true;
        try{return stock.getAsBoolean();}finally{f.startDepth--;}
    }
    public static CompoundTag serializeSlot(AbilitySlot slot,Supplier<CompoundTag> stock){
        var f=CALL.get();
        if(f!=null&&slot==f.borrowed&&!f.slotForeign)return f.slot.original().serialize();
        return stock.get();
    }
    public static void foreignSlot(AbilitySlot slot){
        var f=CALL.get();
        if(f!=null&&slot==f.borrowed){f.slotForeign=true;f.declined=true;}
    }
    public static boolean allowBarrierPassive(ManasSkillInstance i){
        var f=CALL.get();
        return f==null||f.i!=i||f.borrowed==null||f.slotForeign;
    }
    public static Object selected(SkillStorage book,ManasSkillInstance offered,int key,int mode,Object value){
        var f=CALL.get();
        if(f==null||f.book!=book||!f.pressing||f.startDepth!=1||offered!=f.i||key!=f.slot.index()||mode!=0)return value;
        f.pressSelected=!f.declined&&value==f.i&&held(f)&&learned(f)&&viable(f)&&scene(f)&&exactSlot(f)&&f.book.getHeldSkills().isEmpty();
        return f.pressSelected?value:null;
    }
    public static void nativeRecord(SkillStorage book,LivingEntity a,ManasSkill nativeSkill,int mode,int key,Runnable stock){
        var f=CALL.get();
        if(f==null||f.book!=book||!f.pressing||f.startDepth!=1||f.a!=a||nativeSkill!=f.i.getSkill()||mode!=0||key!=f.slot.index()
            ||f.ourArm==null||f.tagForeign){stock.run();return;}
        if(!book.getHeldSkills().isEmpty()||!held(f)||!scene(f)||!viable(f)||!exactSlot(f)){f.declined=true;return;}
        stock.run();
        if(book.getHeldSkills().size()==1&&book.getHeldSkills().getFirst().matches(nativeSkill,mode,key))f.record=book.getHeldSkills().getFirst();
        else f.declined=true;
    }
    public static void press(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=CALL.get();
        if(f==null||f.i!=i){stock.run();return;}
        if(!f.pressing||!f.pressSelected||f.pressBody||f.a!=a||key!=f.slot.index()||mode!=0){
            f.tagForeign=true;f.declined=true;stock.run();return;
        }
        f.pressSelected=false;
        if(!held(f)||!learned(f)||!scene(f)||!viable(f)||!exactSlot(f)){f.declined=true;return;}
        f.pressBody=true;
        try{stock.run();}finally{f.pressBody=false;}
    }
    public static void stockArm(CompoundTag tag,String key,boolean value,ManasSkillInstance i,LivingEntity a,boolean press,Runnable stock){
        var f=CALL.get();
        if(f==null||f.i!=i||(press?!f.pressBody:!f.touch)||f.tagForeign){stock.run();return;}
        if(f.a!=a||f.tag!=tag||!ARM.equals(key)||!held(f)||!scene(f)||!exactSlot(f)){f.declined=true;return;}
        if(press? !f.pressBody||!value||f.ourArm!=null||tag.get(key)!=f.beforeArm||!viable(f)
                : !f.touch||value||f.permanent==null||tag.get(key)!=f.ourArm){f.declined=true;return;}
        f.writing=true;
        try{stock.run();if(press)f.ourArm=tag.get(key);}finally{f.writing=false;}
    }
    public static void tagWrite(CompoundTag tag,String key){
        var f=CALL.get();
        if(f!=null&&f.tag==tag&&ARM.equals(key)&&!f.writing){f.tagForeign=true;f.declined=true;}
    }
    public static void replaceTag(ManasSkillInstance i){
        var f=CALL.get();
        if(f!=null&&f.i==i){f.tagForeign=true;f.declined=true;}
    }
    public static CompoundTag savedTag(ManasSkillInstance i,CompoundTag source,CompoundTag copy){
        var f=CALL.get();
        if(f!=null&&f.i==i&&f.tag==source&&!f.tagForeign&&f.ourArm!=null&&source.get(ARM)==f.ourArm) {
            if(f.beforeArm==null)copy.remove(ARM);else copy.put(ARM,f.beforeArm);
        }
        return copy;
    }
    private static void closeArm(Frame f){
        if(f.tagForeign||f.i==null||f.i.getTag()!=f.tag||f.ourArm==null||f.tag.get(ARM)!=f.ourArm)return;
        f.writing=true;
        try{if(f.beforeArm==null)f.tag.remove(ARM);else f.tag.put(ARM,f.beforeArm);}
        finally{f.writing=false;}
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,Changeable<Float> box,BooleanSupplier stock){
        var f=CALL.get();
        if(f==null||f.i!=i||f.ourArm==null||f.tagForeign)return stock.getAsBoolean();
        if(f.declined||f.entered||f.a!=a||f.t!=t||f.raw!=raw||f.box!=box||!held(f)||!viable(f)||!scene(f)||!exactSlot(f)
            ||!ScopedAscensionContact.originalTouch(a,t,raw,box))return true;
        f.entered=true;f.touch=true;
        try{return stock.getAsBoolean();}
        finally{f.touch=false;closeArm(f);}
    }
    public static boolean noForeignRemoval(AttributeInstance attribute,AttributeModifier mod,ManasSkillInstance i){
        var f=CALL.get();
        return f==null||f.i!=i||!f.touch||attribute==f.stat&&ID.equals(mod.id())&&attribute.getModifier(ID)==null;
    }
    public static void attribute(AttributeInstance a,AttributeModifier mod,ManasSkillInstance i,Runnable stock){
        var f=CALL.get();
        if(f==null||f.i!=i||!f.touch){stock.run();return;}
        if(f.mod!=null||f.declined||a!=f.stat||!ID.equals(mod.id())||mod.operation()!=AttributeModifier.Operation.ADD_VALUE
            ||mod.amount()!=-(double)f.proposed||!held(f)||!viable(f)||!scene(f)||!exactSlot(f)
            ||!ScopedAscensionContact.originalTouch(f.a,f.t,f.raw,f.box)){f.declined=true;return;}
        f.mod=mod;f.installing=true;
        try{stock.run();}finally{f.installing=false;}
        if(f.permanent==null||a.getModifier(ID)!=mod||a.getValue()!=20D-(double)f.proposed||f.t.getHealth()!=f.oldHp)f.declined=true;
    }
    @SuppressWarnings("unchecked")
    public static Object nativePermanentMap(AttributeInstance a,Map<?,?> map,Object key,Object value,Supplier<Object> stock){
        var f=CALL.get();
        if(f==null||!f.installing||a!=f.stat||f.mod!=value||!ID.equals(key))return stock.get();
        if(f.permanent==null&&a.getModifier(ID)==f.mod&&map.get(ID)==null){
            f.permanent=(Map<ResourceLocation,AttributeModifier>)map;
        }else f.declined=true;
        return null; // real stat applies now, the exact native permanent map is written only upon real hurt
    }
    public static void aftermath(ManasSkillInstance i,int stage,boolean correct,Runnable stock){
        var f=CALL.get();
        if(f==null||f.i!=i||!f.touch){stock.run();return;}
        if(!correct||f.declined||f.permanent==null||!held(f)||!scene(f)||f.stat.getModifier(ID)!=f.mod){f.declined=true;return;}
        if(stage==0&&f.mastery==null)f.mastery=stock;
        else if(stage==1&&f.mastery!=null&&f.cooldown==null)f.cooldown=stock;
        else if(stage==2&&f.cooldown!=null&&f.sound==null)f.sound=stock;
        else f.declined=true;
    }
    public static void healthWrite(LivingEntity target,DamageSource raw,float next,Runnable stock){
        var f=CALL.get();
        boolean owns=f!=null&&f.t==target&&f.raw==raw&&f.permanent!=null&&!f.declined&&!f.received
            &&f.stat.getModifier(ID)==f.mod&&f.mastery!=null&&f.cooldown!=null&&f.sound!=null
            &&target.getHealth()==f.oldHp&&Float.isFinite(next)&&next>1F&&next<f.oldHp&&f.oldHp-next<=f.proposed+0.0001F
            &&scene(f)&&held(f);
        stock.run(); // never replace, reroute or suppress an ordinary host damage write
        if(owns&&target.isAlive()&&target.getHealth()==next&&f.stat.getModifier(ID)==f.mod&&f.permanent.get(ID)==null){
            f.received=true;f.finalHp=next;
        }
    }
}
