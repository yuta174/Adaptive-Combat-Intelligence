package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DemonDominateMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DominateMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native finite mode 0 Dominate / Demon Dominate. Never artificial taming or permanent control. */
public enum ScopedNativeDominance implements AciApi.Adapter {
    INPUT;
    private enum Form {
        DOM("dominate",DominateMagic.class,10000,6,10000,5000),
        DEMON("demon_dominate",DemonDominateMagic.class,100000,10,200000,100000);
        final ResourceLocation id;final Class<?> type;final double cost,reach,ep,resisted;
        Form(String path,Class<?> type,double cost,double reach,double ep,double resisted){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",path);this.type=type;
            this.cost=cost;this.reach=reach;this.ep=ep;this.resisted=resisted;
        }
    }
    private static final int CAST=100,DURATION=12000;
    private static final String TARGET="TargetID";
    private static final class Profile {
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    // The native spell owns the finite effect and removes its temporary owner on effect expiry. This
    // transaction owns only one cast and its targeting tag, never the subsequent native custody record.
    private static final Map<Mob,Hold> HOLDS=new WeakHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final ThreadLocal<Frame> INPUT_SCOPE=new ThreadLocal<>();
    private record Hold(WeakReference<Mob> a,WeakReference<Mob> t,WeakReference<ManasSkillInstance> i,Form form,int key,long born){}
    private static final class Frame{
        final Hold hold;final boolean release;
        boolean pressed,entered,paid,paying,owned,installed;MobEffectInstance effect;
        Frame(Hold h,boolean r){hold=h;release=r;}
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedNativeDominance
        &&!Settings.legacyNativeAdapters&&Profile.PIN&&StockCastOwnership.pinnedPair();}
    private static Form shape(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||i.getSkillId()==null)return null;
        for(var f:Form.values())if(f.id.equals(i.getSkillId())&&i.getSkill().getClass()==f.type)return f;
        return null;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){return enabled()&&shape(i)!=null?INPUT:null;}
    private static boolean config(Form f){
        var root=ConfigRegistry.getConfig(AspectualMagicConfig.class);if(root==null)return false;
        if(f==Form.DOM){var c=root.Dominate;return c!=null&&c.castTime==CAST&&c.magiculeCost==f.cost&&c.range==f.reach
            &&c.epRequirement==f.ep&&c.resistedRequirement==f.resisted&&c.controlDuration==DURATION;}
        var c=root.DemonDominate;return c!=null&&c.castTime==CAST&&c.magiculeCost==f.cost&&c.range==f.reach
            &&c.epRequirement==f.ep&&c.resistedRequirement==f.resisted&&c.controlDuration==DURATION;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Form f){
        if(!enabled()||shape(i)!=f||!config(f)||a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||NativeOrigins.changing(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()||a.distanceToSqr(t)>f.reach*f.reach||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||RaceUtils.isSpiritual(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()
            ||i.isToggled()||i.isMastered(a)||i.getMastery()<0||!i.canInteractSkill(a)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(f.id).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Form f){
        var m=(Magic)i.getSkill();var e=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return m.getCastingTime(i,a)==CAST&&m.getMagiculeCost(a,i,0)==f.cost&&m.getAuraCost(a,i,0)==0
            &&e!=null&&Double.isFinite(max)&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=f.cost+Math.max(1,max*.1);
    }
    private static Holder<MobEffect> control(){return TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL);}
    private static boolean noControl(Mob foe){
        return !foe.hasEffect(control());
    }
    private static boolean ray(Mob a,Mob t,Form f){return ObjectSelectionHelper.getTargetingEntity(a,f.reach,false,false)==t;}
    private static boolean recent(Hold h){
        var a=h.a.get();var t=h.t.get();var i=h.i.get();
        return a!=null&&a.level().getGameTime()-h.born<=CAST+8&&live(a,t,i,h.form);
    }
    private static boolean targetTag(Hold h){
        var i=h.i.get();var t=h.t.get();var tag=i==null?null:i.getTag();
        return tag!=null&&t!=null&&tag.getInt(TARGET)==t.getId();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=shape(i);
        if(f==null||!(a.getTarget() instanceof Mob t)||!live(a,t,i,f)||!budget(a,i,f)||!noControl(t))return false;
        var h=HOLDS.get(a);
        return h==null?(i.getTag()==null||i.getTag().getInt(TARGET)==0)&&a.level().getGameTime()>=RETRY.getOrDefault(a,0L)
            :h.i.get()==i&&h.t.get()==t&&targetTag(h);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,foe,shape(i));
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public double range(Mob a,ManasSkillInstance i){var f=shape(i);return f==null?0:f.reach;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double priority(){return 72;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(INPUT_SCOPE.get()!=null||HOLDS.containsKey(a)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var h=new Hold(new WeakReference<>(a),new WeakReference<>(foe),new WeakReference<>(i),shape(i),key,a.level().getGameTime());
        var f=new Frame(h,false);INPUT_SCOPE.set(f);boolean okay=false;
        try{
            okay=original.getAsBoolean()&&f.pressed&&targetTag(h)&&recent(h);
            if(okay)HOLDS.put(a,h);return okay;
        }finally{INPUT_SCOPE.remove();if(!okay)clear(a,h);}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        var h=HOLDS.get(a);
        if(h==null||h.key!=key||h.t.get()!=t||h.i.get()!=i||INPUT_SCOPE.get()!=null||!aim(a,t,i))return false;
        var f=new Frame(h,true);INPUT_SCOPE.set(f);boolean okay=false;
        try{
            original.run();
            var data=TensuraStorages.getExistenceFrom(t);
            okay=f.paid&&f.owned&&f.installed&&t.getEffect(control())==f.effect
                &&data!=null&&a.getUUID().equals(data.getTemporaryOwner())&&data.getPermanentOwner()==null;
            return okay;
        }catch(Declined refused){return false;}
        finally{
            INPUT_SCOPE.remove();
            if(!okay&&f.effect!=null&&t.getEffect(control())==f.effect)t.removeEffect(control());
            clear(a,h);if(f.paid)RETRY.put(a,a.level().getGameTime()+160);
        }
    }
    private static boolean slot(Hold h){
        var a=h.a.get();var i=h.i.get();var slots=a==null?null:TensuraStorages.getAbilityFrom(a);
        return slots!=null&&i!=null&&slots.isAbilityInActivePreset(h.key,i.getSkill(),0);
    }
    public static void pressEntry(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable original){
        var f=INPUT_SCOPE.get();
        if(f==null||f.hold.a.get()!=a){original.run();return;}
        var h=f.hold;
        if(f.release||f.pressed||h.i.get()!=i||h.key!=key||mode!=0||!recent(h)||!slot(h)||!ray(h.a.get(),h.t.get(),h.form))return;
        f.pressed=true;original.run();
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int ticks,int mode,BooleanSupplier original){
        var h=a instanceof Mob mob?HOLDS.get(mob):null;
        if(h==null||h.i.get()!=i)return original.getAsBoolean();
        return mode==0&&ticks>=0&&ticks<=CAST&&recent(h)&&targetTag(h)&&noControl(h.t.get())
            &&ray(h.a.get(),h.t.get(),h.form)&&original.getAsBoolean();
    }
    public static void nativeRelease(LivingEntity a,ManasSkillInstance i,int key,int ticks,int mode,Runnable original){
        var h=a instanceof Mob mob?HOLDS.get(mob):null;
        if(h==null||h.i.get()!=i){original.run();return;}
        var f=INPUT_SCOPE.get();
        if(f!=null&&f.release&&f.hold==h&&!f.entered&&h.key==key&&ticks>=CAST&&mode==0
            &&recent(h)&&targetTag(h)&&slot(h)){f.entered=true;original.run();}
    }
    private static Frame active(LivingEntity a){
        var f=INPUT_SCOPE.get();return f!=null&&f.release&&f.hold.a.get()==a?f:null;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=active(a);if(f==null)return original.getAsBoolean();
        var h=f.hold;
        if(!f.entered||f.paying||f.paid||h.i.get()!=i||mode!=0||!recent(h)||!targetTag(h)||!slot(h)
            ||!noControl(h.t.get())||!ray(h.a.get(),h.t.get(),h.form)||!budget(h.a.get(),i,h.form))return true;
        f.paying=true;try{boolean blocked=original.getAsBoolean();f.paid=!blocked;return blocked;}finally{f.paying=false;}
    }
    public static boolean install(LivingEntity t,MobEffectInstance effect,Entity a,ManasSkill skill,int mode,BooleanSupplier original){
        var f=a instanceof LivingEntity living?active(living):null;
        if(f==null)return original.getAsBoolean();
        var h=f.hold;
        if(!f.paid||f.effect!=null||h.t.get()!=t||h.i.get()==null||h.i.get().getSkill()!=skill||mode!=0
            ||HOLDS.get(h.a.get())!=h||!targetTag(h)||!recent(h)||!slot(h)||!noControl(h.t.get())||!effect.is(control())||effect.getDuration()!=DURATION||effect.getAmplifier()!=0)
            return false;
        f.effect=effect;
        boolean applied=original.getAsBoolean();
        f.installed=applied&&t.getEffect(control())==effect&&a.getUUID().equals(((TensuraMobEffectInstance)(Object)effect).tensura$getSource());
        return f.installed;
    }
    public static void custody(IExistence data,UUID owner,Runnable original,LivingEntity caster,LivingEntity t,ManasSkillInstance i,int mode,int duration){
        var f=active(caster);if(f==null){original.run();return;}
        var h=f.hold;
        if(data!=TensuraStorages.getExistenceFrom(t)||!caster.getUUID().equals(owner)||t!=h.t.get()||i!=h.i.get()
            ||mode!=0||duration!=DURATION||!f.installed||t.getEffect(control())!=f.effect||f.owned
            ||HOLDS.get(h.a.get())!=h||!targetTag(h)||!recent(h)||!slot(h)||data.getPermanentOwner()!=null||data.getTemporaryOwner()!=null)throw new Declined();
        original.run();f.owned=owner.equals(data.getTemporaryOwner());if(!f.owned)throw new Declined();
    }
    private static void clear(Mob a,Hold h){
        HOLDS.remove(a,h);
        var i=h.i.get();
        if(i!=null&&targetTag(h)){i.getOrCreateTag().remove(TARGET);i.markDirty();}
    }
    static void pre(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var h=HOLDS.get(a);if(h!=null&&(!recent(h)||!targetTag(h)))clear(a,h);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var pair:new ArrayList<>(HOLDS.entrySet())){
            var a=pair.getKey();var h=pair.getValue();var t=h.t.get();var f=INPUT_SCOPE.get();
            if(f!=null&&f.hold==h&&f.owned)continue; // Native effect intentionally removes its victim's hostile target.
            if(a!=null&&(a==e.getEntity()&&t!=e.getNewAboutToBeSetTarget()||t==e.getEntity()&&a!=e.getNewAboutToBeSetTarget()))clear(a,h);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var pair:new ArrayList<>(HOLDS.entrySet()))if(pair.getKey()!=null
            &&(pair.getKey()==e.getEntity()||pair.getValue().t.get()==e.getEntity()))clear(pair.getKey(),pair.getValue());
    }
}
