package dev.tensura.aci;

import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.skill.unique.WrathSkill;
import io.github.manasmods.tensura.config.entity.EffectConfig;
import io.github.manasmods.tensura.config.ability.AbilityConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.*;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native unmastered Wrath mode zero only; one real Breeder Reactor pulse, stock first Rampage and refresh. */
public enum ScopedWrathReactor implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:wrath");
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Hold {
        final WeakReference<Mob> t;
        final WeakReference<ManasSkillInstance> i;
        final TickingSkill nativeHold;
        final int slot;
        int tick=-1;long time=-1;
        Hold(Mob t,ManasSkillInstance i,TickingSkill nativeHold,int slot){
            this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);this.nativeHold=nativeHold;this.slot=slot;
        }
    }
    private static final class Input {
        final Mob a,t;final ManasSkillInstance i;final int slot,tick;
        boolean entered,pulse,wrote;
        int rolls;
        Input(Mob a,Mob t,ManasSkillInstance i,int slot,int tick){this.a=a;this.t=t;this.i=i;this.slot=slot;this.tick=tick;}
        boolean slot(){var slots=TensuraStorages.getAbilityFrom(a);return slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);}
    }
    private static final class Lease {
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
        final MobEffectInstance instance;
        final Map<AttributeInstance,AttributeModifier> attrs=new IdentityHashMap<>();
        AbilitySlot origin;
        boolean retired;
        Lease(Input f,MobEffectInstance e){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);instance=e;}
    }
    private static final class Write {
        final Lease lease;final Mob a;final boolean initial;final int duration;
        MobEffectInstance incoming;
        boolean entered,committing;
        Write(Lease lease,Mob a,boolean initial,int duration,MobEffectInstance e){
            this.lease=lease;this.a=a;this.initial=initial;this.duration=duration;incoming=e;
        }
    }
    public record Admission(MobEffectInstance previous,boolean replace){}
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Write> WRITING=new ThreadLocal<>();
    private static final ThreadLocal<Lease> MODS=new ThreadLocal<>(), RETIRE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Hold> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Lease> EFFECTS=new WeakHashMap<>();

    private static Holder<MobEffect> rampage(){return TensuraMobEffects.getReference(TensuraMobEffects.RAMPAGE);}
    private static boolean source(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==WrathSkill.class&&i.getModes()==2;
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedWrathReactor&&!Settings.legacyNativeAdapters&&Pin.OK;}
    public static boolean matches(ManasSkillInstance i){return source(i)&&enabled();}
    private static boolean config(){
        var c=WrathSkill.CONFIG;
        var effect=ConfigRegistry.getConfig(EffectConfig.class).Rampage;
        var mastery=ConfigRegistry.getConfig(AbilityConfig.class).Mastery;
        return effect.replenishEach==60&&effect.replenishDamage==600&&effect.replenishHurt==1200&&effect.mobAggroRadius==15D
            &&mastery.masteryHoldTick==60&&mastery.masteryPoint==1&&c.breederMultiplier==.02D&&c.breederUnderChance==3D&&c.breederAboveChance==6D&&c.breederDuration==600
            &&c.rampageArmor==5D&&c.rampageAttack==30D&&c.rampageAttackSpeed==.02D&&c.rampageSpeed==.01D&&c.rampageKnockbackResistance==.1D;
    }
    private static boolean encounter(Mob a,Mob t){
        if(t==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.isBaby()||t.isBaby()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||a.isInvulnerable()||t.isInvulnerable()||w.getDifficulty()==Difficulty.HARD
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.distanceToSqr(t)>100D||!a.hasLineOfSight(t)||w.getNearestPlayer(a,48D)!=null||w.getNearestPlayer(t,48D)!=null)return false;
        var zone=a.getBoundingBox().inflate(16D);
        return w.getWorldBorder().isWithinBounds(zone)&&w.hasChunksAt(BlockPos.containing(zone.minX,zone.minY,zone.minZ),
            BlockPos.containing(zone.maxX,zone.maxY,zone.maxZ))&&w.getEntitiesOfClass(LivingEntity.class,zone,x->x!=a&&x!=t&&x.isAlive()).isEmpty();
    }
    private static boolean residency(Mob a,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(a);
        return source(i)&&b!=null&&b.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isMastered(a)&&!i.isToggled();
    }
    private static boolean resources(Mob a){
        var store=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return store!=null&&Double.isFinite(max)&&max>=10&&Double.isFinite(store.getAura())
            &&Double.isFinite(store.getMagicule())&&store.getMagicule()>=0D&&store.getMagicule()<=max*.8D;
    }
    private static List<Holder<Attribute>> keys(){
        return List.of(Attributes.ARMOR,Attributes.ATTACK_DAMAGE,Attributes.ATTACK_SPEED,Attributes.MOVEMENT_SPEED,
            Attributes.KNOCKBACK_RESISTANCE,ManasCoreAttributes.SWIM_SPEED_MULTIPLIER,ManasCoreAttributes.LAVA_SPEED_MULTIPLIER);
    }
    private static boolean vacant(Mob a){
        if(a.getEffect(rampage())!=null||EFFECTS.containsKey(a)||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INSPIRATION)))return false;
        boolean attack=false,move=false;
        for(var h:keys()){
            var at=a.getAttribute(h);if(at==null)continue;
            if(at.getModifier(WrathSkill.WRATH)!=null)return false;
            if(h==Attributes.ATTACK_DAMAGE)attack=true;if(h==Attributes.MOVEMENT_SPEED)move=true;
        }
        return attack&&move;
    }
    private static boolean ready(Mob a,Mob t,ManasSkillInstance i){
        return enabled()&&config()&&encounter(a,t)&&residency(a,i)&&vacant(a)&&resources(a)
            &&!i.onCoolDown(0)&&i.canInteractSkill(a)&&i.canActivateSkill(a,0)
            &&((WrathSkill)i.getSkill()).getMagiculeCost(a,i,0)==0D&&((WrathSkill)i.getSkill()).getAuraCost(a,i,0)==0D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&ready(a,t,i)&&i.getMastery()<=((WrathSkill)i.getSkill()).getMaxMastery()-32D
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return 0;}
    @Override public boolean selfOnly(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 100;}
    @Override public double range(Mob a,ManasSkillInstance i){return 10D;}
    @Override public double priority(){return 70D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a==t&&candidate(a,i);}

    static boolean press(Mob a,ManasSkillInstance i,int slot,BooleanSupplier stock){
        if(ACTIVE.get()!=null||HOLDS.containsKey(a)||!(a.getTarget() instanceof Mob t)||!candidate(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty()||!stock.getAsBoolean())return false;
        var list=book.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,slot)&&h.getDuration()==0).toList();
        if(list.size()!=1||book.getHeldSkills().size()!=1||!ready(a,t,i))return false;
        HOLDS.put(a,new Hold(t,i,list.getFirst(),slot));return true;
    }
    static boolean hold(Mob a,ManasSkillInstance i,int slot,int tick,BooleanSupplier stock){
        var h=HOLDS.get(a);var t=h==null?null:h.t.get();
        if(ACTIVE.get()!=null||h==null||h.i.get()!=i||h.slot!=slot||h.tick+1!=tick||tick>100
            ||h.nativeHold.getDuration()!=tick||h.time>=a.level().getGameTime()||!ready(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book.getHeldSkills().size()!=1||!book.getHeldSkills().contains(h.nativeHold))return false;
        var f=new Input(a,t,i,slot,tick);if(!f.slot())return false;
        ACTIVE.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            if(tick<100&&keep&&f.entered&&!f.pulse){h.tick=tick;h.time=a.level().getGameTime();return true;}
            if(tick==100&&f.pulse)NEXT.put(a,a.level().getGameTime()+160L);
            return false; // Provider has no separate Wrath mode-zero release effect.
        }finally{ACTIVE.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var h=HOLDS.get(a);if(h!=null&&(i==null||h.i.get()==i))HOLDS.remove(a,h);
    }
    public static boolean nativeHold(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a)return !(a instanceof Mob mob&&m==0&&HOLDS.get(mob)!=null&&HOLDS.get(mob).i.get()==i)&&stock.getAsBoolean();
        if(f.i!=i||m!=0||f.tick!=n||f.entered||!f.slot()||!ready(f.a,f.t,i))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void nativePulse(LivingEntity a,ManasSkillInstance i,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(!f.entered||f.i!=i||f.tick!=100||f.pulse||!f.slot()||!ready(f.a,f.t,i))return;
        f.pulse=true;stock.run();
    }
    public static void gain(IExistence store,double proposed,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(!f.pulse||f.wrote||!f.slot()||!ready(f.a,f.t,f.i)||store!=TensuraStorages.getExistenceFrom(f.a))return;
        double mp=store.getMagicule(),ap=store.getAura(),expected=mp+EnergyHelper.getMaxMagicule(f.a)*.02D;
        if(proposed!=expected||!Double.isFinite(proposed)||proposed<=mp)return;
        stock.run();f.wrote=TensuraStorages.getExistenceFrom(f.a)==store&&store.getMagicule()==expected&&store.getAura()==ap;
    }
    public static void rollObserved(){
        var f=ACTIVE.get();if(f!=null)f.rolls++;
    }
    private static boolean sameOrigin(Lease l,Mob a,MobEffectInstance e){
        return e instanceof TensuraMobEffectInstance meta&&meta.tensura$getSource()!=null&&a.getUUID().equals(meta.tensura$getSource())
            &&meta.tensura$getSourceAbility()!=null&&meta.tensura$getSourceAbility()==l.origin
            &&e.getEffect().is(rampage())&&e.isAmbient()&&!e.isVisible()&&e.showIcon()&&e.getAmplifier()==0;
    }
    private static boolean valid(Lease l){
        var a=l.a.get();var t=l.t.get();var i=l.i.get();
        return !l.retired&&a!=null&&t!=null&&enabled()&&config()&&residency(a,i)&&encounter(a,t);
    }
    private static Lease owned(LivingEntity a,MobEffectInstance e){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return null;
        var l=EFFECTS.get(m);
        return l!=null&&e==l.instance&&sameOrigin(l,m,e)?l:null;
    }
    private static Lease current(LivingEntity a){return a instanceof Mob m&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&EFFECTS.containsKey(m)?owned(a,a.getEffect(rampage())):null;}
    public static boolean initial(LivingEntity a,MobEffectInstance e,Entity sender,ManasSkill skill,int m,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.pulse||!f.wrote||f.rolls!=1||m!=0||sender!=a||skill!=f.i.getSkill()||e.getDuration()!=600||e.getAmplifier()!=0
            ||!e.getEffect().is(rampage())||!f.slot()||!enabled()||!config()||!encounter(f.a,f.t)||!residency(f.a,f.i)
             ||!vacant(f.a)||WRITING.get()!=null)return false;
        var l=new Lease(f,e);var w=new Write(l,f.a,true,600,e);
        WRITING.set(w);
        try{
            boolean okay=stock.getAsBoolean();
            return okay&&w.committing&&current(a)==l&&expectedAll(l,f.a);
        }finally{
            WRITING.remove();
            if(EFFECTS.get(f.a)==l&&(!w.committing||current(a)!=l||!expectedAll(l,f.a))){
                if(current(a)==l)retire(f.a,l);else{clear(l);EFFECTS.remove(f.a,l);}
            }
        }
    }
    public static boolean renew(LivingEntity a,LivingEntity counterpart,DamageSource damage,boolean incoming,
                                Holder<MobEffect> kind,int duration,int amp,boolean ambient,boolean visible,boolean icon,
                                UUID uuid,AbilitySlot origin,BooleanSupplier stock){
        var l=current(a);if(l==null)return stock.getAsBoolean();
        var t=l.t.get();
        if(l.retired||!valid(l)||t==null||counterpart!=t||damage==null||!damage.is(DamageTypes.MOB_ATTACK)
            ||damage.getEntity()!=(incoming?t:a)||damage.getDirectEntity()!=damage.getEntity()
            ||!kind.is(rampage())||amp!=0||!ambient||visible||!icon||!a.getUUID().equals(uuid)||origin!=l.origin||WRITING.get()!=null)return false;
        int old=l.instance.getDuration();int expected=incoming?Math.max(old+60,1200):Math.min(old+60,600);
        if(duration!=expected||duration<=old||duration>1259)return false;
        var w=new Write(l,l.a.get(),false,duration,null);WRITING.set(w);
        try{return stock.getAsBoolean();}finally{
            WRITING.remove(); if(current(a)==l&&!expectedAll(l,w.a))retire(w.a,l);
        }
    }
    public static boolean captureRefresh(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var w=WRITING.get();
        if(w==null||w.a!=a||w.initial||w.incoming!=null||!e.getEffect().is(rampage()))return stock.getAsBoolean();
        if(!sameOrigin(w.lease,w.a,e)||e.getDuration()!=w.duration||current(a)!=w.lease)return false;
        w.incoming=e;return stock.getAsBoolean();
    }
    public static boolean head(LivingEntity a,MobEffectInstance e,Entity actor){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!e.getEffect().is(rampage()))return true;
        var x=WRITING.get();if(x==null||x.a!=a||x.incoming!=e)return true;
        if(x.entered||!valid(x.lease)||e.getDuration()!=x.duration)return false;
        if(x.initial){
            if(!(e instanceof TensuraMobEffectInstance meta))return false;
            var slot=meta.tensura$getSourceAbility();var f=ACTIVE.get();
            if(actor!=a||f==null||!f.slot()||!f.wrote||slot==null||slot.getSkill()!=f.i.getSkill()||slot.getMode()!=0
                ||a.getEffect(rampage())!=null||EFFECTS.containsKey(m))return false;
            x.lease.origin=slot;
        }else if(actor!=null||current(a)!=x.lease)return false; // stock UUID overload only looks up online Players
        x.entered=sameOrigin(x.lease,m,e);return x.entered;
    }
    public static Admission previous(LivingEntity a,MobEffectInstance e,Object old){
        if(!(a instanceof Mob)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!e.getEffect().is(rampage()))return null;
        var x=WRITING.get();var prior=(MobEffectInstance)old;
        boolean own=x!=null&&x.a==a&&x.incoming==e;
        return own||owned(a,prior)!=null?new Admission(prior,!own):null;
    }
    public static boolean commit(LivingEntity a,MobEffectInstance e,Admission p,boolean put){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!e.getEffect().is(rampage()))return true;
        var x=WRITING.get();
        if(x!=null&&x.a==a&&x.incoming==e){
            var expected=x.initial?null:x.lease.instance;
            if(p==null||p.replace||!x.entered||x.committing||p.previous!=expected||put!=x.initial
                ||a.getEffect(rampage())!=expected||!valid(x.lease)||!sameOrigin(x.lease,m,e)||e.getDuration()!=x.duration)return false;
            if(x.initial)EFFECTS.put(m,x.lease);x.committing=true;return true;
        }
        if(x!=null&&x.a==a&&x.committing)return false;
        if(p==null)return current(a)==null;
        var old=owned(a,p.previous);
        return put&&p.replace&&old!=null&&current(a)==old&&retire(m,old)&&a.getEffect(rampage())==null;
    }
    public static boolean forced(LivingEntity a,MobEffectInstance e){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!e.getEffect().is(rampage()))return true;
        var x=WRITING.get();if(x!=null&&x.a==a&&(x.committing||x.incoming==e))return false;
        var l=current(a);return l==null||retire(m,l)&&a.getEffect(rampage())==null;
    }
    public static boolean removeStatus(LivingEntity a,Holder<MobEffect> k){
        var l=RETIRE.get();return l==null||l.a.get()!=a||!k.is(rampage())||current(a)==l;
    }
    private static boolean nativeModifier(Holder<Attribute> h,AttributeModifier m){
        if(m==null||!m.id().equals(WrathSkill.WRATH)||m.operation()!=AttributeModifier.Operation.ADD_VALUE)return false;
        double expected=h.equals(Attributes.ARMOR)?5D:h.equals(Attributes.ATTACK_DAMAGE)?30D:
            h.equals(Attributes.ATTACK_SPEED)?.02D:h.equals(Attributes.KNOCKBACK_RESISTANCE)?.1D:
            h.equals(Attributes.MOVEMENT_SPEED)||h.equals(ManasCoreAttributes.SWIM_SPEED_MULTIPLIER)
                ||h.equals(ManasCoreAttributes.LAVA_SPEED_MULTIPLIER)?.01D:Double.NaN;
        return m.amount()==expected;
    }
    private static boolean expectedAll(Lease l,Mob a){
        int found=0;
        for(var h:keys()){
            var at=a.getAttribute(h);if(at==null)continue;
            var exact=l.attrs.get(at);
            if(!nativeModifier(h,exact)||at.getModifier(WrathSkill.WRATH)!=exact)return false;
            found++;
        }
        return found>=2&&l.attrs.size()==found;
    }
    private static void clear(Lease l){
        for(var e:l.attrs.entrySet())if(e.getKey().getModifier(WrathSkill.WRATH)==e.getValue())e.getKey().removeModifier(WrathSkill.WRATH);
        l.attrs.clear();
    }
    private static boolean retire(Mob a,Lease l){
        if(current(a)!=l||RETIRE.get()!=null)return false;
        l.retired=true;
        RETIRE.set(l);
        try{return a.removeEffect(rampage())&&a.getEffect(rampage())==null;}
        finally{RETIRE.remove();clear(l);if(current(a)!=l)EFFECTS.remove(a,l);}
    }
    public static void startModifiers(LivingEntity a,int amp,Runnable stock){
        var l=current(a);if(l==null){stock.run();return;}
        var w=WRITING.get();
        if(w==null||w.lease!=l||!w.committing||!valid(l)||amp!=0||MODS.get()!=null)return;
        MODS.set(l);try{stock.run();}finally{MODS.remove();}
    }
    private static Lease applicable(MobEffect effect,AttributeMap map){
        var l=MODS.get();var a=l==null?null:l.a.get();
        return a!=null&&effect==rampage().value()&&a.getAttributes()==map&&current(a)==l?l:null;
    }
    public static boolean prepModifier(MobEffect effect,AttributeMap map,AttributeInstance a,ResourceLocation id,BooleanSupplier stock){
        var l=applicable(effect,map);
        if(l==null||!id.equals(WrathSkill.WRATH))return stock.getAsBoolean();
        var our=l.attrs.get(a);
        return our!=null&&a.getModifier(id)==our&&stock.getAsBoolean();
    }
    public static void addModifier(MobEffect effect,AttributeMap map,AttributeInstance a,AttributeModifier created,Runnable stock){
        var l=applicable(effect,map);
        if(l==null||!created.id().equals(WrathSkill.WRATH)){stock.run();return;}
        if(a.getModifier(created.id())!=null||!valid(l)||!nativeModifier(a.getAttribute(),created))return;
        try{a.addTransientModifier(created);}finally{if(a.getModifier(created.id())==created)l.attrs.put(a,created);}
    }
    public static void removeModifiers(LivingEntity a,MobEffectInstance e,Runnable stock,boolean removed){
        var l=owned(a,e);if(l==null){stock.run();return;}
        clear(l);
        if(removed&&a instanceof Mob m)EFFECTS.remove(m,l);
    }
    public static boolean saveStatus(LivingEntity a,MobEffectInstance e){return owned(a,e)==null;}
    public static boolean naturalEffectTick(LivingEntity a,int amp,BooleanSupplier stock){
        var l=current(a);return l==null?stock.getAsBoolean():valid(l)&&amp==0&&stock.getAsBoolean();
    }
    public static boolean nativeTarget(Mob a,LivingEntity candidate,int amp,BooleanSupplier stock){
        var l=current(a);
        return l==null?stock.getAsBoolean():valid(l)&&amp==0&&candidate==l.t.get()&&stock.getAsBoolean();
    }
    public static void lateMelee(Mob a,Entity victim){
        var l=current(a);if(l!=null&&(victim!=l.t.get()||!valid(l)))retire(a,l);
    }
    public static void lateHurt(LivingEntity a,DamageSource d){
        if(!(a instanceof Mob m))return;
        var l=current(a);if(l!=null&&(d==null||d.getEntity()!=l.t.get()||d.getDirectEntity()!=d.getEntity()||!d.is(DamageTypes.MOB_ATTACK)||!valid(l)))retire(m,l);
    }
    public static void lateTravel(LivingEntity a){
        if(!(a instanceof Mob m))return;
        var l=current(a);if(l!=null&&!valid(l))retire(m,l);
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var l=EFFECTS.get(a);
        if(l==null)return;
        if(current(a)!=l){clear(l);EFFECTS.remove(a,l);}
        else if(!valid(l)||!expectedAll(l,a))retire(a,l);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity() instanceof Mob a)||!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        finish(a,null);NEXT.remove(a);
        var l=EFFECTS.get(a);
        if(l!=null){if(current(a)==l)retire(a,l);else clear(l);EFFECTS.remove(a,l);}
    }
    static void stopped(ServerStoppedEvent e){
        EFFECTS.forEach((a,l)->clear(l));
        EFFECTS.clear();HOLDS.clear();NEXT.clear();
    }
    static boolean atRisk(Mob a){return current(a)!=null;}
}
