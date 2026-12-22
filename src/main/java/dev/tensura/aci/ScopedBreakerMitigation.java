package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/** One real stock breaker toggle around an original live paid Dimension Cutter impact. */
public final class ScopedBreakerMitigation {
    public static final String BREAKER="com.github.hvnbael.trnightmare.ability.skill.unique.BreakerSkill";
    public static final String ABADDON="com.github.hvnbael.trnightmare.ability.skill.ultimate.AbaddonSkill";
    private enum Kind {
        SPACE("trnightmare:breaker",BREAKER,"breaker.space_breaker_active",2,.9F,.8F),
        REALITY("trnightmare:abaddon",ABADDON,"abaddon.reality_breaker_active",6,.7F,.5F);
        final ResourceLocation id; final String impl,key; final int modes; final float novice,master;
        Kind(String id,String impl,String key,int modes,float novice,float master){
            this.id=ResourceLocation.parse(id);this.impl=impl;this.key=key;this.modes=modes;this.novice=novice;this.master=master;
        }
        boolean enabled(){return this==SPACE?Settings.scopedBreakerMitigation:Settings.scopedAbaddonMitigation;}
    }
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ResourceLocation LEADER=ResourceLocation.parse("minecraft:leader_zombie_bonus");
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Boolean> PROPOSING=new ThreadLocal<>();
    private static final WeakHashMap<Entity,Boolean> SEEN=new WeakHashMap<>();
    private static final class Frame {
        final Kind k;final Zombie who;final ManasSkillInstance i;final DamageSource source;final Entity shot;
        final Changeable<Float> amount;final float before,expected;final CompoundTag originalTag;final Tag priorMarker;
        CompoundTag ownedTag;int phase;boolean ownFlagWrite,foreign,onWritten,offWritten,scalarWritten;
        Frame(Kind k,Zombie who,ManasSkillInstance i,DamageSource source,Changeable<Float> amount){
            this.k=k;this.who=who;this.i=i;this.source=source;this.amount=amount;shot=source.getDirectEntity();
            before=amount.get();expected=before*(i.isMastered(who)?k.master:k.novice);
            originalTag=i.getTag();priorMarker=originalTag==null?null:originalTag.get(k.key);
        }
    }
    private ScopedBreakerMitigation(){}
    private static boolean active(ManasSkillInstance i,Kind k){
        return i!=null&&(i.isToggled()||i.getTag()!=null&&i.getTag().getBoolean(k.key));
    }
    private static boolean learned(Zombie a,ManasSkillInstance i,Kind k){
        if(i==null||i.getModes()!=k.modes||!k.id.equals(i.getSkillId())||!k.impl.equals(i.getSkill().getClass().getName())||
            i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||!Double.isFinite(i.getMastery())||i.getMastery()<0||
            !i.canInteractSkill(a)||!i.canBeToggled(a))return false;
        var skills=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        return skills!=null&&skills.getSkill(k.id).orElse(null)==i&&slots!=null&&skills.getHeldSkills().isEmpty()
            &&!slots.isAbilityInActivePreset(i.getSkill()); // keep AbaddonHelper's separate slotted debit outside the route
    }
    private static boolean durable(Zombie who,float amount){
        var hp=who.getAttribute(Attributes.MAX_HEALTH);var m=hp==null?null:hp.getModifier(LEADER);
        return m!=null&&m.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL&&m.amount()>=1D&&m.amount()<4D
            &&Float.isFinite(who.getHealth())&&Float.isFinite(amount)&&amount>0F&&who.getHealth()>amount;
    }
    private static boolean still(Frame f){
        return !f.foreign&&learned(f.who,f.i,f.k)&&durable(f.who,f.before)
            &&ScopedCutShots.exactDimensionContact(f.who,f.source)&&f.shot==f.source.getDirectEntity();
    }
    private static Kind selection(Zombie z){
        var s=SkillAPI.getSkillsFrom(z);if(s==null)return null;
        var space=s.getSkill(Kind.SPACE.id).orElse(null);var reality=s.getSkill(Kind.REALITY.id).orElse(null);
        if(active(space,Kind.SPACE)||active(reality,Kind.REALITY))return null;
        if(Kind.REALITY.enabled()&&learned(z,reality,Kind.REALITY))return Kind.REALITY;
        return Kind.SPACE.enabled()&&learned(z,space,Kind.SPACE)?Kind.SPACE:null;
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity who,DamageSource source,Changeable<Float> amount,BooleanSupplier stock){
        if(ACTIVE.get()!=null||PROPOSING.get()!=null||!Settings.enabled||!Settings.verifiedDefaults||
            Settings.legacyNativeAdapters||!(Settings.scopedBreakerMitigation||Settings.scopedAbaddonMitigation)||!Pins.EXACT||
            who.getClass()!=Zombie.class||source==null||source.getDirectEntity()==null||!TensuraDamageHelper.isSpatialDamage(source)||
            !ScopedCutShots.exactDimensionContact(who,source))return stock.getAsBoolean();
        Float initial=amount==null?null:amount.get();if(initial==null)return stock.getAsBoolean();
        var z=(Zombie)who;var k=selection(z);
        if(k==null||!k.id.equals(i.getSkillId())||!learned(z,i,k)||!durable(z,initial)||
            SEEN.putIfAbsent(source.getDirectEntity(),Boolean.TRUE)!=null)return stock.getAsBoolean();
        var choice=Changeable.of(i);
        PROPOSING.set(Boolean.TRUE);
        try{
            if(SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choice,z).isFalse()||choice.get()!=i||
                selection(z)!=k||!ScopedCutShots.exactDimensionContact(z,source)||amount.get()==null||!durable(z,amount.get()))
                return stock.getAsBoolean();
        }finally{PROPOSING.remove();}
        var f=new Frame(k,z,i,source,amount);
        ACTIVE.set(f);
        try{
            f.phase=1;setFlag(f,true);i.onToggleOn(z);f.phase=2;
            return stock.getAsBoolean();
        }finally{
            try{
                if(!f.foreign){
                    f.phase=3;
                    setFlag(f,false);
                    if(f.onWritten)i.onToggleOff(z);
                    if(f.offWritten&&f.ownedTag==i.getTag()){
                        if(f.priorMarker==null)f.ownedTag.remove(k.key);else f.ownedTag.put(k.key,f.priorMarker);
                        if(f.originalTag==null&&f.ownedTag.isEmpty())i.setTag(null);
                    }
                }
            }finally{ACTIVE.remove();}
        }
    }
    private static void setFlag(Frame f,boolean on){
        f.ownFlagWrite=true;try{f.i.setToggled(on);}finally{f.ownFlagWrite=false;}
    }
    public static void observeFlag(ManasSkillInstance i){
        var f=ACTIVE.get();if(f!=null&&f.i==i&&!f.ownFlagWrite)f.foreign=true;
    }
    public static void ownedMarker(ManasSkillInstance i,LivingEntity a,CompoundTag tag,String key,boolean value,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.who!=a||!f.k.key.equals(key)){stock.run();return;}
        if(f.phase==1&&value&&!f.onWritten&&i.getTag()==tag&&still(f)){
            f.ownedTag=tag;stock.run();f.onWritten=tag.getBoolean(key);return;
        }
        if(f.phase==3&&!value&&f.onWritten&&!f.offWritten&&f.ownedTag==tag&&i.getTag()==tag){
            stock.run();f.offWritten=!tag.getBoolean(key);return;
        }
        // A different caller now owns the stock state. Preserve it instead of rolling it back.
        if(f.phase!=1){f.foreign=true;stock.run();}
    }
    public static boolean ownedBreakerOff(ManasSkillInstance i,LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.i==i&&f.who==a&&f.k==Kind.SPACE&&f.phase==3&&!f.foreign;
    }
    public static boolean ownOnlyNativeScalar(ManasSkillInstance i,LivingEntity a,DamageSource source,Changeable<?> amount,Object value){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.who!=a||f.foreign)return true;
        if(f.phase!=2||!f.onWritten||f.scalarWritten||!f.i.isToggled()||f.ownedTag!=i.getTag()||
            f.source!=source||f.amount!=amount||!(value instanceof Float next)||next!=f.expected||
            next>=f.before||next<=0F||f.amount.get()==null||f.amount.get()!=f.before||!still(f))return false;
        f.scalarWritten=true;return true;
    }
    public static boolean outgoingFlag(ManasSkillInstance i,boolean observed){
        var f=ACTIVE.get();return f!=null&&f.i==i&&!f.foreign?false:observed;
    }
    public static void projectSave(ManasSkillInstance i,CompoundTag output){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.foreign)return;
        output.putBoolean("Toggled",false);
        if(output.contains("tag",Tag.TAG_COMPOUND)){
            var saved=output.getCompound("tag");
            if(f.priorMarker==null)saved.remove(f.k.key);else saved.put(f.k.key,f.priorMarker.copy());
            if(f.originalTag==null&&saved.isEmpty())output.remove("tag");
        }
    }
}
