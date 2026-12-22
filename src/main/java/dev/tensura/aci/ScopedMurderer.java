package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.skill.unique.MurdererSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact learned unmastered Murderer: native first held tick and native five-tick Presence Concealment. */
public final class ScopedMurderer implements AciApi.Adapter {
    static final ScopedMurderer INPUT=new ScopedMurderer();
    public interface Bound {}
    public static final String TYPE="io.github.manasmods.tensura.ability.skill.unique.MurdererSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:murderer");
    private static final String OWNED="aci_murderer_concealment", MIXED="aci_murderer_concealment_mixed";
    private static final class Pack {static final boolean MATCH=OfflinePackProjectileProfile.matches();}
    private static final WeakHashMap<Mob,Lease> LEASES=new WeakHashMap<>();
    private static final ThreadLocal<Lease> INPUT_SCOPE=new ThreadLocal<>(), EFFECT_TICK=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class Lease {
        final WeakReference<Mob> actor,foe;
        final WeakReference<ManasSkillInstance> skill;
        final WeakReference<SkillStorage> storage;
        final WeakReference<AttributeInstance> attack;
        final WeakReference<ServerLevel> world;
        final long started;
        final int key;
        WeakReference<TickingSkill> held=new WeakReference<>(null);
        WeakReference<MobEffectInstance> effect=new WeakReference<>(null);
        AttributeModifier attribute;
        boolean store,pressed,pulsing,heldEntered,billing,paid,adding,clearing,cleared,revoked,mixed;
        Lease(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,int key){
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);storage=new WeakReference<>(b);
            attack=new WeakReference<>(a.getAttribute(Attributes.ATTACK_DAMAGE));world=new WeakReference<>((ServerLevel)a.level());
            started=a.level().getGameTime();this.key=key;
        }
        boolean owner(Mob a,ManasSkillInstance i){
            return a!=null&&i!=null&&actor.get()==a&&skill.get()==i&&storage.get()!=null
                &&SkillAPI.getSkillsFrom(a)==storage.get()&&storage.get().getSkill(ID).orElse(null)==i;
        }
        boolean slot(Mob a,ManasSkillInstance i){
            var slots=TensuraStorages.getAbilityFrom(a);
            return slots!=null&&owner(a,i)&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean ownsAttack(){
            var stat=attack.get();return stat!=null&&attribute!=null&&stat.getModifier(ID)==attribute;
        }
        void releaseAttack(){
            var stat=attack.get();if(stat!=null&&ownsAttack())stat.removeModifier(ID);
        }
    }
    private static Holder<MobEffect> concealment(){return TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT);}
    private static TensuraMobEffectInstance info(MobEffectInstance effect){return (TensuraMobEffectInstance)(Object)effect;}
    private static boolean marked(LivingEntity a,MobEffectInstance effect){
        if(effect==null)return false;
        var tag=info(effect).tensura$getTag();
        return tag!=null&&tag.hasUUID(OWNED)&&tag.getUUID(OWNED).equals(a.getUUID());
    }
    private static boolean mixed(MobEffectInstance effect){
        var tag=info(effect).tensura$getTag();return tag!=null&&tag.getBoolean(MIXED);
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedMurderer&&!Settings.legacyNativeAdapters
            &&StockCastOwnership.pinnedPair()&&Pack.MATCH&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill().getClass()==MurdererSkill.class&&i.getSkill() instanceof Bound;
    }
    private static boolean genuine(Mob a,ManasSkillInstance i){
        if(!matches(i)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.getMastery()<0
            ||i.isMastered(a)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||i.getTag()!=null&&i.getTag().getBoolean("Concealing"))return false;
        var spell=(MurdererSkill)i.getSkill();
        var cfg=dev.tensura.aci.mixin.ScopedMurdererConfig.aci$config();
        var book=SkillAPI.getSkillsFrom(a);
        return cfg!=null&&cfg.magiculeCost==50&&cfg.damageBoost==50&&cfg.concealmentLevel==3
            &&spell.getMagiculeCost(a,i,0)==50&&spell.getAuraCost(a,i,0)==0
            &&book!=null&&i.getOwningStorage()==book&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean scene(Mob a,Mob t){
        if(a==null||t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isShiftKeyDown()||a.isSleeping()
            ||a.isUsingItem()||a.isInvisible()&&a.getEffect(concealment())==null||t.isInvulnerable()
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||StockCastOwnership.blocksAci(a)||Combat.operatorDisabled(a)||NativeOrigins.changing(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null)return false;
        var area=a.getBoundingBox().inflate(40);
        return w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),BlockPos.containing(area.maxX,area.maxY,area.maxZ))
            &&w.getEntitiesOfClass(Mob.class,area,e->e!=a&&e!=t).isEmpty();
    }
    private static boolean enough(Mob a){
        var data=TensuraStorages.getExistenceFrom(a);
        return data!=null&&Double.isFinite(data.getMagicule())&&Double.isFinite(data.getAura())
            &&data.getMagicule()>=50&&data.getAura()>=0&&!a.hasInfiniteMaterials();
    }
    private static boolean receptor(Mob a,Mob t,boolean installed){
        double sense=t.getAttributeValue(TensuraAttributes.PRESENCE_SENSE);
        double cloak=a.getAttributeValue(TensuraAttributes.PRESENCE_CONCEALMENT);
        var trait=a.getAttribute(TensuraAttributes.PRESENCE_CONCEALMENT);
        var step=a.getAttribute(Attributes.STEP_HEIGHT);
        var status=ResourceLocation.parse("tensura:concealment");
        if(trait==null||step==null||!Double.isFinite(sense)||!Double.isFinite(cloak))return false;
        if(!installed)return cloak<1&&sense>=0&&sense<=cloak+3
            &&trait.getModifier(status)==null&&step.getModifier(status)==null;
        var cm=trait.getModifier(status);var sm=step.getModifier(status);
        return cm!=null&&sm!=null&&cm.operation()==AttributeModifier.Operation.ADD_VALUE
            &&sm.operation()==AttributeModifier.Operation.ADD_VALUE&&cm.amount()==3&&sm.amount()==3&&sense<=cloak;
    }
    static boolean candidate(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||!scene(a,t)||!genuine(a,i)||!enough(a)||!receptor(a,t,false)
            ||a.hasEffect(concealment()))return false;
        var lease=LEASES.get(a);
        // Combat.validateNativeInput rechecks ready inside stock startHoldSkill, prior to the native no-op press.
        if(lease!=null&&(INPUT_SCOPE.get()!=lease||!lease.store||lease.pressed||!lease.owner(a,i)))return false;
        var stat=a.getAttribute(Attributes.ATTACK_DAMAGE);return stat!=null&&stat.getModifier(ID)==null;
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public double priority(){return 79;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return candidate(a,t,i);}
    private static boolean live(Lease f,Mob a,ManasSkillInstance i){
        return f!=null&&!f.revoked&&f.world.get()==a.level()&&f.owner(a,i)&&genuine(a,i)&&scene(a,f.foe.get());
    }
    private static Lease input(LivingEntity a){
        var f=INPUT_SCOPE.get();return f!=null&&f.actor.get()==a?f:null;
    }
    static boolean start(Mob a,LivingEntity to,SkillStorage b,ManasSkillInstance i,int key,BooleanSupplier nativeStart){
        if(INPUT_SCOPE.get()!=null||!(to instanceof Mob t)||!candidate(a,t,i)||b!=SkillAPI.getSkillsFrom(a)||!b.getHeldSkills().isEmpty())return false;
        var f=new Lease(a,t,b,i,key);
        if(!f.slot(a,i))return false;
        LEASES.put(a,f);INPUT_SCOPE.set(f);
        boolean ok=false;
        try{
            if(!nativeStart.getAsBoolean()||!f.pressed||!f.ownsAttack()||!f.slot(a,i)||!live(f,a,i)||b.getHeldSkills().size()!=1)return false;
            var h=b.getHeldSkills().getFirst();
            if(h.getDuration()!=0||!h.matches(i.getSkill(),0,key))return false;
            f.held=new WeakReference<>(h);
            f.pulsing=true;
            boolean stock=i.onHeld(a,0,0);
            ok=stock&&f.paid&&f.effect.get()!=null&&a.getEffect(concealment())==f.effect.get()&&marked(a,f.effect.get())&&!mixed(f.effect.get())
                &&!f.revoked&&f.ownsAttack()&&f.slot(a,i);
            return ok;
        }catch(Decline denied){return false;}
        finally{
            INPUT_SCOPE.remove();
            if(!ok){
                f.revoked=true;f.releaseAttack();
                var h=f.held.get();
                if(h==null&&f.store&&f.pressed&&b.getHeldSkills().size()==1){
                    var possible=b.getHeldSkills().getFirst();if(possible.matches(i.getSkill(),0,key))h=possible;
                }
                if(h!=null){var exact=h;b.getHeldSkills().removeIf(row->row==exact);}
                if(f.effect.get()==null)LEASES.remove(a,f);
            }
        }
    }
    public static boolean nativeStore(LivingEntity actor,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=input(actor);if(f==null)return stock.getAsBoolean();
        var a=f.actor.get();
        if(f.store||a==null||key!=f.key||mode!=0||!f.slot(a,i)||!live(f,a,i))return false;
        f.store=true;return stock.getAsBoolean();
    }
    public static void nativePress(LivingEntity actor,ManasSkillInstance i,int key,int mode){
        var f=input(actor);if(f==null)return;
        var a=f.actor.get();
        if(!f.store||f.pressed||a==null||key!=f.key||mode!=0||!f.slot(a,i)||!live(f,a,i)||!enough(a))throw new Decline();
        f.pressed=true; // stock unmastered press is a no-op
    }
    public static boolean removeBeforeAdd(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,
                                          ResourceLocation id,BooleanSupplier original){
        var f=input(a);if(f==null)return original.getAsBoolean();
        if(i!=f.skill.get()||mode!=0||!f.pressed||f.attack.get()!=stat||!ID.equals(id)||stat.getModifier(id)!=null)throw new Decline();
        return false; // never replace another source; exact native destination is empty
    }
    public static void addAttribute(LivingEntity a,ManasSkillInstance i,int mode,AttributeInstance stat,
                                    AttributeModifier modifier,Runnable original){
        var f=input(a);if(f==null){original.run();return;}
        var mob=f.actor.get();
        if(mob==null||!f.pressed||f.attribute!=null||mode!=0||stat!=f.attack.get()||!f.slot(mob,i)||!live(f,mob,i)
            ||!ID.equals(modifier.id())||modifier.operation()!=AttributeModifier.Operation.ADD_VALUE||modifier.amount()!=50
            ||stat.getModifier(ID)!=null)throw new Decline();
        f.attribute=modifier;original.run();
    }
    public static void cleanHeld(TickingSkill held,LivingEntity a,Runnable nativeCleanup){
        if(a instanceof Mob mob){
            var f=LEASES.get(mob);
            if(f!=null&&f.held.get()==held){
                // Skip a native ID-only removal only when the modifier is now foreign.
                if(f.ownsAttack())nativeCleanup.run();
                return;
            }
        }
        nativeCleanup.run();
    }
    public static boolean permitHeld(LivingEntity actor,ManasSkillInstance i,int ticks,int mode){
        var f=input(actor);if(f==null)return true;
        var a=f.actor.get();
        if(a==null||!f.pulsing||f.heldEntered||ticks!=0||mode!=0||!f.slot(a,i)||!live(f,a,i))return false;
        f.heldEntered=true;return true;
    }
    public static boolean charge(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=input(actor);if(f==null)return stock.getAsBoolean();
        var a=f.actor.get();
        if(a==null||!f.pulsing||!f.heldEntered||f.billing||f.paid||mode!=0||!f.ownsAttack()||!f.slot(a,i)||!live(f,a,i)||!enough(a))return true;
        var data=TensuraStorages.getExistenceFrom(a);double mp=data.getMagicule(),ap=data.getAura();
        f.billing=true;
        try{
            boolean failed=stock.getAsBoolean();
            f.paid=!failed&&data==TensuraStorages.getExistenceFrom(a)&&mp-data.getMagicule()==50&&ap==data.getAura();
            return !f.paid;
        }finally{f.billing=false;}
    }
    public static boolean install(LivingEntity actor,MobEffectInstance effect,BooleanSupplier stock){
        var f=input(actor);if(f==null)return stock.getAsBoolean();
        var a=f.actor.get();var i=f.skill.get();
        if(a==null||!f.pulsing||!f.paid||f.adding||f.effect.get()!=null||!f.ownsAttack()||!f.slot(a,i)||!live(f,a,i)
            ||a.hasEffect(concealment())||!receptor(a,f.foe.get(),false)||!effect.is(concealment())
            ||effect.getDuration()!=5||effect.getAmplifier()!=2)return false;
        f.adding=true;info(effect).tensura$getOrCreateTag().putUUID(OWNED,a.getUUID());
        boolean ok;
        try{ok=stock.getAsBoolean();}
        finally{f.adding=false;}
        if(a.getEffect(concealment())==effect){f.effect=new WeakReference<>(effect);}
        if(!ok||f.effect.get()!=effect||!receptor(a,f.foe.get(),true))f.revoked=true;
        return !f.revoked;
    }
    public static boolean merging(MobEffectInstance current,MobEffectInstance incoming,BooleanSupplier stock){
        var before=info(current).tensura$getTag();
        var incomingTag=info(incoming).tensura$getTag();
        if((before==null||!before.hasUUID(OWNED))&&(incomingTag==null||!incomingTag.hasUUID(OWNED)))return stock.getAsBoolean();
        if(!current.is(concealment()))return stock.getAsBoolean();
        // A foreign effect installed by an add-effect callback cannot be merged into by a delayed ACI install.
        if(incomingTag!=null&&incomingTag.hasUUID(OWNED)&&incoming!=current)return false;
        if(before==null||!before.hasUUID(OWNED)||incoming==current)return stock.getAsBoolean();
        int amp=current.getAmplifier(),ticks=current.getDuration();
        boolean out=stock.getAsBoolean();
        var after=info(current).tensura$getTag();
        if(after==null||!after.hasUUID(OWNED)||!after.getUUID(OWNED).equals(before.getUUID(OWNED)))return out;
        var tag=after.copy();
        if(out&&(current.getAmplifier()!=amp||current.getDuration()!=ticks)){
            // The actual effective layer is now foreign. Do not remove it or scope its native behavior.
            tag.remove(OWNED);tag.remove(MIXED);
        }else{
            // Native update can set a weaker, hidden effect without returning true. Do not delete that layer.
            tag.putBoolean(MIXED,true);
        }
        info(current).tensura$setTag(tag);
        return out;
    }
    public static boolean tickEffect(LivingEntity actor,int amp,BooleanSupplier stock){
        if(!(actor instanceof Mob a))return stock.getAsBoolean();
        var effect=a.getEffect(concealment());
        if(!marked(a,effect))return stock.getAsBoolean();
        if(amp!=2||effect.getAmplifier()!=2||effect.getDuration()>5)return stock.getAsBoolean(); // promoted foreign layer
        var f=LEASES.get(a);
        if(f==null||effect!=f.effect.get()||mixed(effect)||f.mixed||f.cleared||f.clearing
            ||!f.paid||!live(f,a,f.skill.get())||a.level().getGameTime()>f.started+5
            ||!receptor(a,f.foe.get(),true)||EFFECT_TICK.get()!=null)return true;
        EFFECT_TICK.set(f);
        try{return stock.getAsBoolean();}
        finally{EFFECT_TICK.remove();}
    }
    public static void clear(LivingEntity concealed,Mob watcher,double radius,Runnable nativeClear){
        var f=EFFECT_TICK.get();
        if(f==null||f.actor.get()!=concealed){nativeClear.run();return;}
        var a=f.actor.get();
        if(a==null||f.foe.get()!=watcher||radius!=40||f.cleared||f.clearing||!live(f,a,f.skill.get())
            ||a.getEffect(concealment())!=f.effect.get()||!receptor(a,watcher,true)||watcher.getTarget()!=a)return;
        f.clearing=true;
        try{
            nativeClear.run();
            f.cleared=watcher.getTarget()!=a;
            if(f.cleared){f.releaseAttack();Combat.directControlOutcome(a,watcher,f.skill.get(),true);}
        }finally{f.clearing=false;}
    }
    static void pre(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof GoblinEntity a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=LEASES.get(a);
        var active=a.getEffect(concealment());
        boolean marked=marked(a,active);
        if(marked&&(active.getAmplifier()!=2||active.getDuration()>5)){
            // Old marker carried by a now-promoted genuine hidden layer.
            var tag=info(active).tensura$getTag();tag.remove(OWNED);tag.remove(MIXED);marked=false;
        }
        if(f!=null){
            f.mixed=marked&&mixed(active);
            if(!marked||f.mixed||active!=f.effect.get()||f.cleared||!live(f,a,f.skill.get())){
                f.revoked=true;f.releaseAttack();
            }
            var b=f.storage.get();var h=f.held.get();
            if(b==null||h==null||b.getHeldSkills().stream().noneMatch(row->row==h))f.releaseAttack();
        }
        if(marked&&!mixed(active)&&(f==null||f.revoked&&!f.cleared)
            &&a.getEffect(concealment())==active)a.removeEffect(concealment());
        if(f!=null&&(a.getEffect(concealment())==null||a.getEffect(concealment())!=f.effect.get())){
            var b=f.storage.get();var h=f.held.get();
            if(b==null||h==null||b.getHeldSkills().stream().noneMatch(row->row==h))LEASES.remove(a,f);
        }
    }
    static void leave(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new java.util.ArrayList<>(LEASES.values()))
            if(f.actor.get()==event.getEntity()||f.foe.get()==event.getEntity()){f.revoked=true;f.releaseAttack();}
    }
    private ScopedMurderer(){}
}
