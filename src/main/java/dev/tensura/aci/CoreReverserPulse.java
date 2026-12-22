package dev.tensura.aci;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.WitherSkeleton;

/** One native Reverser toggle callback for an already visible ordinary debuff; no ongoing immunity. */
public final class CoreReverserPulse {
    public static final String SKILL="io.github.manasmods.tensura.ability.skill.unique.ReverserSkill";
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:reverser");
    private static final String TOKEN="TensuraAciOneShotReverserV1";
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame {
        final Mob a,t;final SkillStorage book;final ManasSkillInstance i;
        final MobEffectInstance input;final Holder<MobEffect> type;
        final int duration,amp;
        boolean expectedSetter,bitOwned,entered,listed,adding,accepted,removed,revoked;
        MobEffectInstance output,staged;boolean borrowed;
        Frame(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,MobEffectInstance m){
            this.a=a;this.t=t;book=b;this.i=i;input=m;type=m.getEffect();duration=m.getDuration();amp=m.getAmplifier();
        }
        boolean live(){
            return !revoked&&CoreReverserPulse.live(a,t,book,i)&&a.getEffect(type)==input&&i.isToggled()&&bitOwned;
        }
    }
    private static boolean trusted(){return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    private static boolean supported(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Hook&&SKILL.equals(i.getSkill().getClass().getName());
    }
    private static boolean live(Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.coreReverserPulse&&!Settings.legacyNativeAdapters&&trusted()
            &&a.getClass()==GoblinEntity.class&&(t.getClass()==Witch.class||t.getClass()==WitherSkeleton.class)
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.getTarget()==t&&t.getTarget()==a
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&t.isPickable()&&!t.isInvulnerable()
            &&a.distanceToSqr(t)<=144D&&a.hasLineOfSight(t)&&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null
            &&a.getHealth()>0&&a.getHealth()<a.getMaxHealth()*.80F&&!SkillUtils.shouldCancelHealing(a)&&!StockCastOwnership.blocksAci(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!DragonForceModes.carrying(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!a.isUsingItem()&&!a.isSleeping()
            &&supported(i)&&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty()
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&i.isMastered(a)&&i.canInteractSkill(a)&&i.canBeToggled(a);
    }
    private static MobEffectInstance candidate(Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!live(a,t,b,i)||i.isToggled()||i.getOrCreateTag().contains(TOKEN)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||a.hasEffect(MobEffects.REGENERATION))return null;
        var type=t.getClass()==Witch.class?MobEffects.POISON:MobEffects.WITHER;
        var effect=a.getEffect(type);
        return effect!=null&&!type.is(TensuraTags.MobEffects.SKILL_DEBUFF)&&effect.getDuration()>=30&&effect.getDuration()<=1200
            &&effect.getAmplifier()>=0&&effect.getAmplifier()<=2
            &&(((TensuraMobEffectInstance)(Object)effect).tensura$getSource()==null||Objects.equals(((TensuraMobEffectInstance)(Object)effect).tensura$getSource(),t.getUUID()))?effect:null;
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!Settings.coreReverserPulse||a.getClass()!=GoblinEntity.class||b==null||!(target instanceof Mob t)
            ||ACTIVE.get()!=null||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var i=b.getSkill(ID).orElse(null);var original=candidate(a,t,b,i);
        if(original==null)return false;
        var f=new Frame(a,t,b,i,original);ACTIVE.set(f);
        try{
            boolean sent=ExtraToggles.change(a,b,i,true,()->{
                if(candidate(a,t,b,i)!=original||f.revoked)return false;
                f.expectedSetter=true;i.getOrCreateTag().putUUID(TOKEN,a.getUUID());return true;
            });
            if(f.entered)NEXT.put(a,a.level().getGameTime()+80);
            return sent&&f.accepted&&f.removed&&f.output!=null;
        }finally{
            try{
                if(f.accepted&&!f.removed&&!f.borrowed&&a.getEffect(MobEffects.REGENERATION)==f.output)a.removeEffect(MobEffects.REGENERATION);
                if(f.bitOwned&&supported(i)&&b.getSkill(ID).orElse(null)==i&&i.isToggled()){
                    f.expectedSetter=true;i.setToggled(false);i.onToggleOff(a);b.checkAndMarkDirty(i);
                }
                if(i.getOrCreateTag().hasUUID(TOKEN)&&a.getUUID().equals(i.getOrCreateTag().getUUID(TOKEN))){
                    i.getOrCreateTag().remove(TOKEN);i.markDirty();
                }
            }finally{ACTIVE.remove();}
        }
    }
    public static void setter(ManasSkillInstance i){
        var f=ACTIVE.get();if(f==null||f.i!=i)return;
        if(f.expectedSetter){f.expectedSetter=false;f.bitOwned=true;return;}
        f.revoked=true;f.bitOwned=false; // external setter wins, including an equal-valued refresh
    }
    private static Frame frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean enter(LivingEntity a){
        var f=frame(a);return f==null||!f.entered&&f.live()&&(f.entered=true);
    }
    public static boolean suppressIncoming(LivingEntity a,ManasSkillInstance i){
        var f=frame(a);return f!=null&&f.i==i&&f.bitOwned;
    }
    public static List<MobEffectInstance> scan(LivingEntity a,Collection<MobEffectInstance> supplied,Function<Collection<MobEffectInstance>,List<MobEffectInstance>> nativeCopy){
        var f=frame(a);if(f==null)return nativeCopy.apply(supplied);
        if(f.listed||!f.entered||!f.live()||!supplied.stream().anyMatch(m->m==f.input))return List.of();
        f.listed=true;return nativeCopy.apply(List.of(f.input));
    }
    public static boolean install(LivingEntity a,MobEffectInstance converted,BooleanSupplier nativeAdd){
        var f=frame(a);if(f==null)return nativeAdd.getAsBoolean();
        if(!f.listed||f.adding||f.accepted||!f.live()||a.hasEffect(MobEffects.REGENERATION)||!converted.is(MobEffects.REGENERATION)
            ||converted.getAmplifier()!=f.amp||converted.getDuration()!=f.duration||converted.isAmbient()!=f.input.isAmbient()
            ||converted.isVisible()!=f.input.isVisible()||converted.showIcon()!=f.input.showIcon()
            ||!Objects.equals(((TensuraMobEffectInstance)(Object)converted).tensura$getSource(),((TensuraMobEffectInstance)(Object)f.input).tensura$getSource())
            ||!Objects.equals(((TensuraMobEffectInstance)(Object)converted).tensura$getSourceAbility(),((TensuraMobEffectInstance)(Object)f.input).tensura$getSourceAbility()))return false;
        var ep=TensuraStorages.getExistenceFrom(a);if(ep==null)return false;
        double mp=ep.getMagicule(),ap=ep.getAura();f.adding=true;f.staged=converted;
        try{
            boolean changed=nativeAdd.getAsBoolean();
            f.accepted=changed&&a.getEffect(MobEffects.REGENERATION)==converted&&ep==TensuraStorages.getExistenceFrom(a)
                &&mp==ep.getMagicule()&&ap==ep.getAura();
            if(f.accepted)f.output=converted;
            return f.accepted;
        }finally{f.adding=false;}
    }
    public static boolean blockMerge(MobEffectInstance current,MobEffectInstance incoming){
        var f=ACTIVE.get();if(f==null||f.staged==null)return false;
        if(current==f.staged&&incoming!=f.staged){f.borrowed=true;return false;}
        return f.adding&&incoming==f.staged&&current!=f.staged;
    }
    public static boolean remove(LivingEntity a,Holder<MobEffect> negative,BooleanSupplier nativeRemoval){
        var f=frame(a);if(f==null)return nativeRemoval.getAsBoolean();
        if(f.removed||!f.accepted||!f.type.equals(negative)||a.getEffect(MobEffects.REGENERATION)!=f.output||!f.live())return false;
        f.removed=nativeRemoval.getAsBoolean()&&a.getEffect(negative)!=f.input;
        return f.removed;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(f!=null&&!e.isCanceled()&&(a==f.a&&next!=f.t||a==f.t&&next!=f.a))f.revoked=true;
    }
    static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(e.getEntity().getClass()!=GoblinEntity.class||!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread()||!trusted())return;
        var a=(Mob)e.getEntity();var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!supported(i)||!i.getOrCreateTag().hasUUID(TOKEN)||!a.getUUID().equals(i.getOrCreateTag().getUUID(TOKEN)))return;
        i.getOrCreateTag().remove(TOKEN);
        if(i.isToggled()){i.setToggled(false);i.onToggleOff(a);book.checkAndMarkDirty(i);}
        else i.markDirty();
    }
    private CoreReverserPulse(){}
}
