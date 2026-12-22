package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.dark.DarknessMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDarknessMagicConfig;
import dev.tensura.aci.mixin.ScopedDarknessPairAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.item.TensuraToolItems;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Genuine Realm and naturally armed Cloaked Blade on the original isolated pair. */
public enum ScopedDarknessPair implements AciApi.Adapter {
    REALM("collapsing_darkness_slashing_realm","SlashingRealmMagic",60,70000,200,90,7),
    BLADE("dark_cloaked_blade","DarkCloakedBladeMagic",20,12000,400,30,4);
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.dark.",
        BASE=PREFIX+"AbstractDarknessMagic", REALM_CLASS=PREFIX+"SlashingRealmMagic",
        BLADE_CLASS=PREFIX+"DarkCloakedBladeMagic", REALM_ROW=REALM_CLASS+"$Realm",
        BLADE_ROW=BLADE_CLASS+"$Blade", BLADE_BONUS=BLADE_CLASS+"$Bonus";
    private final ResourceLocation id;
    private final String impl;
    private final int cast,life,cd;
    private final double mp,range;
    ScopedDarknessPair(String id,String impl,int cast,double mp,int life,int cd,double range){
        this.id=ResourceLocation.parse("trnightmare:"+id);this.impl="com.github.hvnbael.trnightmare.ability.magic.dark."+impl;
        this.cast=cast;this.mp=mp;this.life=life;this.cd=cd;this.range=range;
    }
    private static final class Pin {
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface Woven {}
    public interface NativeRow {
        LivingEntity aci$darkOwner(); ManasSkillInstance aci$darkSkill(); int aci$darkMode();
        long aci$darkTime(); DamageSource aci$darkSource();
    }
    public interface NativeBonus {
        LivingEntity aci$darkVictim(); DamageSource aci$darkBonusSource(); float aci$darkAmount();
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final Map<Object,F> ROWS=new IdentityHashMap<>();
    private static final Map<Object,Melee> BONUSES=new IdentityHashMap<>();
    private static final ThreadLocal<F> START=new ThreadLocal<>(), REALM_TICK=new ThreadLocal<>(), CLEAN_BLADE=new ThreadLocal<>();
    private static final ThreadLocal<Melee> MELEE=new ThreadLocal<>(), REACTION=new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>(), INNER=new ThreadLocal<>();
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final class F {
        final ScopedDarknessPair lane;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final long born; final ItemStack weapon;
        boolean tried,paid,entered,armed,revoked;
        Object row; DamageSource source;
        F(ScopedDarknessPair lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
            weapon=lane==BLADE?a.getMainHandItem():ItemStack.EMPTY;
        }
    }
    private static final class Melee {
        final F f; final DamageSource source; final long created;
        boolean accepted,used;float expected;Object bonus;
        Melee(F f,DamageSource d){this.f=f;source=d;created=f.w.getGameTime();}
    }
    private record Hit(F f,float amount){}
    private record Split(F f,DamageSource dark,DamageSource magic,float darkDmg,float magicDmg){}
    static ScopedDarknessPair adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.scopedDarknessPair
            ||Settings.legacyNativeAdapters||!Pin.OK||i==null||i.getModes()!=1||!(i.getSkill() instanceof Magic)||!(i.getSkill() instanceof Woven))return null;
        for(var lane:values())if(lane.id.equals(i.getSkillId())&&lane.impl.equals(i.getSkill().getClass().getName()))return lane;
        return null;
    }
    private Map<UUID,?> rows(){return this==REALM?ScopedDarknessPairAccess.Realm.aci$darkRealms():ScopedDarknessPairAccess.Blade.aci$darkBlades();}
    private boolean config(Mob a,ManasSkillInstance i,boolean opening){
        var c=NightmareDarknessMagicConfig.get();if(c==null)return false;var m=(Magic)i.getSkill();
        if(opening&&m.getCastingTime(i,a)!=cast||m.getMagiculeCost(a,i,0)!=mp||m.getAuraCost(a,i,0)!=0||!m.canLearnSkill(i,a))return false;
        if(this==REALM){var p=c.SlashingRealm;return p!=null&&p.castTicks==cast&&p.magiculeCost==mp&&p.cooldown==cd
            &&p.durationTicks==life&&p.radius==8D&&p.height==4D&&p.damage==50F&&p.cutIntervalTicks==10
            &&p.barrierBypass==1F&&p.cutsSpells;}
        var p=c.DarkCloakedBlade;return p!=null&&p.castTicks==cast&&p.magiculeCost==mp&&p.cooldown==cd
            &&p.durationSeconds==20&&p.bonusDamageFraction==.3D&&p.barrierBypass==1F&&p.cutsShields;
    }
    private static boolean genuineWeapon(ItemStack e){
        return !e.isEmpty()&&(e.is(TensuraToolItems.GOBLIN_CLUB.get())||e.is(TensuraToolItems.STONE_SHORT_SWORD.get()));
    }
    private static Vec3 center(Mob a){return a.position().add(0,a.getBbHeight()*.5D,0);}
    private static AABB realmBox(Mob a){var p=center(a);return new AABB(p,p).inflate(10,6,10);}
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean inRealm(Mob a,LivingEntity t){
        var p=center(a);var q=t.getBoundingBox().getCenter();double r=8+t.getBbWidth()*.5D,dx=q.x-p.x,dz=q.z-p.z;
        return dx*dx+dz*dz<=r*r&&Math.abs(q.y-p.y)<=4+t.getBbWidth();
    }
    private static boolean learned(F f){
        var b=SkillAPI.getSkillsFrom(f.a);return b!=null&&b.getSkill(f.lane.id).orElse(null)==f.i&&!f.i.shouldRemove();
    }
    private static boolean pair(ScopedDarknessPair l,Mob a,Mob t,ManasSkillInstance i,boolean opening){
        if(l==null||adapter(i)!=l||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isInvulnerable()||t.isInvulnerable()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isSleeping()||a.isInLiquid()||t.isInLiquid()
            ||!a.canAttack(t)||!t.canAttack(a)||!DarknessMagic.enemy(a,t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!l.config(a,i,opening)
            ||l==BLADE&&!genuineWeapon(a.getMainHandItem()))return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(l.id).orElse(null)==i
            &&loaded(w,l==REALM?realmBox(a):a.getBoundingBox().inflate(5,3,5))
            &&(!opening||a.onGround()&&t.onGround()&&!a.isShiftKeyDown()&&!a.isUsingItem()
                &&a.distanceToSqr(t)<=l.range*l.range&&a.hasLineOfSight(t)&&(l!=REALM||inRealm(a,t)));
    }
    private boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=null
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D&&Double.isFinite(max)&&max>0
            &&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=mp+Math.max(1D,max*.1D);
    }
    private static boolean ready(ScopedDarknessPair l,Mob a,Mob t,ManasSkillInstance i){
        return pair(l,a,t,i,true)&&!l.rows().containsKey(a.getUUID())&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&l.funds(a);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&ready(adapter(i),a,t,i);}
    public AciApi.Role role(){return this==REALM?AciApi.Role.DAMAGE:AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public double priority(){return this==REALM?82:66;}
    public double range(Mob a,ManasSkillInstance i){return range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return this==BLADE?a:a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==select(a,i)&&adapter(i)==this&&candidate(a,i);}
    private static boolean slot(F f){
        var s=TensuraStorages.getAbilityFrom(f.a);return !f.revoked&&s!=null
            &&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean opening(F f){
        return slot(f)&&pair(f.lane,f.a,f.t,f.i,true)&&(f.lane!=BLADE||f.a.getMainHandItem()==f.weapon);
    }
    private static boolean active(F f){
        return f!=null&&f.armed&&!f.revoked&&f.w.getGameTime()<f.born+f.lane.life&&f.a.level()==f.w
            &&f.lane.rows().get(f.a.getUUID())==f.row&&pair(f.lane,f.a,f.t,f.i,false)
            &&(f.lane!=BLADE||f.a.getMainHandItem()==f.weapon);
    }
    private static boolean ownedSource(F f,DamageSource d,boolean dark){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a
            &&d.is(dark?TensuraDamageTypes.DARKNESS_ELEMENTAL:TensuraDamageTypes.MAGIC_GENERIC)
            &&d instanceof TensuraDamageSource ts&&ts.tensura$getAbilityInstance()==f.i&&ts.tensura$getAbilityMode()==0;
    }
    static boolean release(ScopedDarknessPair lane,Mob a,LivingEntity t,LivingEntity proposed,ManasSkillInstance i,int key,Runnable original){
        if(START.get()!=null||!(proposed instanceof Mob foe)||foe!=a.getTarget()||!lane.eligible(a,t,i))return false;
        var f=new F(lane,a,foe,i,key);if(!opening(f))return false;START.set(f);
        try{
            original.run();
            f.armed=f.row!=null&&f.paid&&slot(f)&&pair(f.lane,a,foe,i,false)&&lane.rows().get(a.getUUID())==f.row&&!i.onCoolDown(0);
            return f.armed;
        }catch(Declined ignored){return false;}
        finally{if(!f.armed)f.revoked=true;START.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=START.get();if(f==null||f.a!=a)return original.getAsBoolean();
        if(f.tried||f.i!=i||mode!=0||!opening(f)||!ready(f.lane,f.a,f.t,f.i))return true;
        var e=TensuraStorages.getExistenceFrom(a);double m=e.getMagicule(),p=e.getAura();f.tried=true;
        f.paid=!original.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-e.getMagicule()-f.lane.mp)<1e-6&&p==e.getAura();
        return !f.paid||!opening(f);
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable original){
        var f=START.get();if(f==null||f.a!=a){original.run();return;}
        if(!f.paid||f.entered||f.i!=i||mode!=0||!opening(f))throw new Declined();
        f.entered=true;original.run();
    }
    public static boolean mastery(LivingEntity a,ManasSkillInstance i){
        var f=START.get();return f==null||f.a!=a||f.i==i&&f.row!=null&&f.paid&&opening(f);
    }
    public static Object admit(ScopedDarknessPair lane,Map<?,?> map,Object uuid,Object e,LivingEntity a,Supplier<Object> original){
        var f=START.get();
        if(f==null||f.a!=a){var old=ROWS.get(map.get(uuid));if(old!=null)old.revoked=true;return original.get();}
        if(f.lane!=lane||!f.entered||!f.paid||f.row!=null||!opening(f)||map!=lane.rows()
            ||!a.getUUID().equals(uuid)||map.containsKey(uuid)||!(e instanceof NativeRow n)
            ||!(lane==REALM?REALM_ROW:BLADE_ROW).equals(e.getClass().getName())
            ||n.aci$darkOwner()!=a||n.aci$darkSkill()!=f.i||n.aci$darkMode()!=0
            ||n.aci$darkTime()!=(lane==REALM?f.born:f.born+lane.life)||!ownedSource(f,n.aci$darkSource(),true))
            throw new Declined();
        Object old=original.get();if(old!=null||map.get(uuid)!=e)throw new Declined();
        f.row=e;f.source=n.aci$darkSource();ROWS.put(e,f);return null;
    }
    public static void realmTick(Object row,Runnable original){
        var old=REALM_TICK.get();var f=ROWS.get(row);
        if(f!=null&&!active(f)){f.revoked=true;return;}
        if(f==null)REALM_TICK.remove();else REALM_TICK.set(f);
        try{original.run();}finally{if(old==null)REALM_TICK.remove();else REALM_TICK.set(old);}
    }
    public static <E extends Entity> List<E> realmQuery(ServerLevel w,Class<E> type,AABB b,Predicate<? super E> p,Function<Predicate<? super E>,List<E>> original){
        var f=REALM_TICK.get();if(f==null)return original.apply(p);
        if(!active(f)||w!=f.w||!type.equals(LivingEntity.class)||!realmBox(f.a).equals(b))return List.of();
        return original.apply(e->e==f.t&&p.test(e));
    }
    public static boolean realmDamage(LivingEntity t,DamageSource d,float n,BooleanSupplier original){
        var f=REALM_TICK.get();return f==null?original.getAsBoolean():n==50F&&inRealm(f.a,t)&&damage(f,t,d,n,original);
    }
    public static boolean nativeMelee(LivingEntity a,Entity t,DamageSource d,float amount,BooleanSupplier original){
        if(!(a instanceof Mob owner)||owner.getClass()!=GoblinEntity.class||!Settings.scopedDarknessPair
            ||!Pin.OK||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK))return original.getAsBoolean();
        var f=ROWS.get(BLADE.rows().get(a.getUUID()));
        if(!active(f)||f.a!=a||f.t!=t||!Float.isFinite(amount)||amount<=0F||MELEE.get()!=null)return original.getAsBoolean();
        var h=new Melee(f,d);MELEE.set(h);
        try{h.accepted=original.getAsBoolean();return h.accepted;}
        finally{if(!h.accepted||!active(f))h.accepted=false;MELEE.remove();}
    }
    public static void reaction(LivingIncomingDamageEvent event,Runnable original){
        if(ROWS.isEmpty()||!(event.getSource().getEntity() instanceof GoblinEntity a)){stockReaction(original);return;}
        var f=ROWS.get(BLADE.rows().get(a.getUUID()));
        if(f==null){stockReaction(original);return;}
        var h=MELEE.get();
        if(h==null||h.f!=f||h.used||REACTION.get()!=null||event.isCanceled()||event.getEntity()!=f.t
            ||event.getSource()!=h.source||!active(f)||!Float.isFinite(event.getAmount())||event.getAmount()<=0)return;
        h.used=true;h.expected=(float)(event.getAmount()*.3D);REACTION.set(h);
        try{original.run();}finally{REACTION.remove();}
    }
    private static void stockReaction(Runnable original){
        var prior=REACTION.get();REACTION.remove();
        try{original.run();}finally{if(prior!=null)REACTION.set(prior);}
    }
    public static DamageSource barrier(TensuraDamageSource d,float bypass,Supplier<DamageSource> original){
        var h=REACTION.get();return h==null||h.source==(Object)d&&active(h.f)&&Float.isFinite(bypass)&&bypass>=1F
            ?original.get():(DamageSource)(Object)d;
    }
    public static boolean queue(List<?> list,Object row,BooleanSupplier original){
        var h=REACTION.get();if(h==null)return original.getAsBoolean();
        if(!active(h.f)||h.bonus!=null||list!=ScopedDarknessPairAccess.Blade.aci$darkBonuses()
            ||!(row instanceof NativeBonus n)||!BLADE_BONUS.equals(row.getClass().getName())
            ||n.aci$darkVictim()!=h.f.t||n.aci$darkBonusSource()!=h.f.source||n.aci$darkAmount()!=h.expected
            ||!Float.isFinite(n.aci$darkAmount())||n.aci$darkAmount()<=0)return false;
        if(!original.getAsBoolean()||!list.contains(row))return false;
        h.bonus=row;BONUSES.put(row,h);return true;
    }
    public static boolean bonus(Object row,LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        var h=BONUSES.remove(row);
        if(h==null){
            // Scope expired/declined rows with our persistent native source are never treated as stock.
            return ROWS.values().stream().noneMatch(f->f.lane==BLADE&&f.source==d)&&original.getAsBoolean();
        }
        return h.accepted&&h.expected==amount&&h.f.w.getGameTime()-h.created<=1&&damage(h.f,t,d,amount,original);
    }
    private static boolean offense(F f,Entity t){return f.t==t&&active(f)&&(f.lane!=REALM||inRealm(f.a,f.t));}
    private static boolean damage(F f,LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        if(!offense(f,t)||f.source!=d||!Float.isFinite(amount)||amount<=0||HIT.get()!=null)return false;
        HIT.set(new Hit(f,amount));try{return original.getAsBoolean();}finally{HIT.remove();}
    }
    public static boolean nativeSplit(LivingEntity t,DamageSource d,float damage,float pct,boolean reset,BooleanSupplier original){
        var h=HIT.get();var prior=INNER.get();INNER.remove();
        if(h!=null&&h.f.source==d){
            if(prior!=null||!offense(h.f,t)||damage!=h.amount||pct!=.3F||!reset){if(prior!=null)INNER.set(prior);return false;}
            INNER.set(h);
        }
        try{return original.getAsBoolean();}finally{if(prior==null)INNER.remove();else INNER.set(prior);}
    }
    public static boolean firstIFrame(LivingEntity t,int ticks,DamageSource d){
        var h=INNER.get();return h==null||h.f.source!=d||ticks==0&&offense(h.f,t);
    }
    public static boolean split(Entity t,DamageSource dark,float x,DamageSource magic,float y,BooleanSupplier original){
        var h=INNER.get();
        if(h==null||!ownedSource(h.f,dark,true)&&!ownedSource(h.f,magic,false))return original.getAsBoolean();
        if(SPLIT.get()!=null||!offense(h.f,t)||!ownedSource(h.f,dark,true)||!ownedSource(h.f,magic,false)
            ||x!=h.amount*.3F||y!=h.amount-x)return false;
        SPLIT.set(new Split(h.f,dark,magic,x,y));try{return original.getAsBoolean();}finally{SPLIT.remove();}
    }
    public static boolean fallback(LivingEntity t,DamageSource d){
        var h=INNER.get();
        if(h==null||h.f.source!=d&&!ownedSource(h.f,d,true)&&!ownedSource(h.f,d,false))return true;
        return false; // Genuine pinned positive two-way split cannot be reduced to an unproved fallback.
    }
    public static boolean splitHurt(Entity t,DamageSource d,float n){
        var s=SPLIT.get();if(s==null||s.dark!=d&&s.magic!=d)return true;
        return offense(s.f,t)&&n==(s.dark==d?s.darkDmg:s.magicDmg);
    }
    public static boolean splitIFrame(Entity t,int n,DamageSource dark,DamageSource magic){
        var s=SPLIT.get();return s==null||s.dark!=dark||s.magic!=magic||(n==0||n==20)&&offense(s.f,t);
    }
    public static void bladeTick(MinecraftServer server,Runnable original){
        var old=CLEAN_BLADE.get();CLEAN_BLADE.remove();
        try{original.run();}finally{if(old==null)CLEAN_BLADE.remove();else CLEAN_BLADE.set(old);clean(server);}
    }
    public static Object bladeRow(Object row){var f=ROWS.get(row);if(f==null)CLEAN_BLADE.remove();else CLEAN_BLADE.set(f);return row;}
    public static boolean cooldown(Object row,ManasSkillInstance i,int sec,int mode){
        var f=row==null?CLEAN_BLADE.get():ROWS.get(row);
        return f==null||i==f.i&&sec==f.lane.cd&&mode==0&&learned(f);
    }
    public static boolean dirty(Object row,ManasSkillInstance i){
        var f=row==null?CLEAN_BLADE.get():ROWS.get(row);
        return f==null||i==f.i&&learned(f);
    }
    public static void clean(MinecraftServer s){
        BONUSES.entrySet().removeIf(e->{var h=e.getValue();return h.f.w.getServer()==s&&h.f.w.getGameTime()-h.created>2
            &&!ScopedDarknessPairAccess.Blade.aci$darkBonuses().contains(e.getKey());
        });
        ROWS.entrySet().removeIf(e->{var f=e.getValue();return f.w.getServer()==s&&f.lane.rows().get(f.a.getUUID())!=e.getKey()
            &&BONUSES.values().stream().noneMatch(h->h.f==f);});
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var first=START.get();if(first!=null&&(e.getEntity()==first.a&&e.getNewAboutToBeSetTarget()!=first.t
            ||e.getEntity()==first.t&&e.getNewAboutToBeSetTarget()!=first.a))first.revoked=true;
        for(var f:ROWS.values())if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var first=START.get();if(first!=null&&(who==first.a||who==first.t))first.revoked=true;
        for(var f:ROWS.values())if(f.w==w&&(who==f.a||who==f.t))f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        BONUSES.entrySet().removeIf(x->{var h=x.getValue();return h.f.w.getServer()==e.getServer();});
        ROWS.entrySet().removeIf(x->{var f=x.getValue();if(f.w.getServer()!=e.getServer())return false;
            f.lane.rows().remove(f.a.getUUID(),f.row);return true;});
    }
}
