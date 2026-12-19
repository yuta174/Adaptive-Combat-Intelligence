package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.entity.magic.field.haki.HakiField;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/** One native tick-zero, two-native-debit dragon field; no independent effect implementation. */
public final class OriginsHeldFields {
    public interface ScopedSkill {}
    public interface ScopedField {}
    private static final String PREFIX="io.github.dranyas.trorigins.";
    private static final String FACTOR_BODY=PREFIX+"entity.field.DragonFactorField";
    private static final String SPIRIT_BODY=PREFIX+"entity.field.DragonSpiritHakiField";
    public static final String DIGEST="0eb8d2c57a782c6a88df3ffc2e6bc9f38f6569a0c5e1ab78d5f4a00f00e9fa3a";
    private static final String HAKI_ID="HakiID";
    private static final int LIFE=16,SPACING=140;
    public static final String BASE_HAKI="io.github.manasmods.tensura.ability.skill.extra.HakiSkill";
    public static final String BASE_MORTAL="io.github.manasmods.tensura.ability.skill.extra.MortalFearSkill";
    public static final String BASE_HERO="io.github.manasmods.tensura.ability.skill.extra.HeroHakiSkill";
    public static final String BASE_DEMON="io.github.manasmods.tensura.ability.skill.extra.DemonLordHakiSkill";
    public static final String BASE_VILLAIN="io.github.manasmods.tensura.ability.skill.unique.VillainSkill";
    public static final String BASE_CHOSEN="io.github.manasmods.tensura.ability.skill.unique.ChosenOneSkill";
    public static final String NIGHTMARE_TRUE_HERO="com.github.hvnbael.trnightmare.ability.skill.ultimate.TrueHeroSkill";
    private static final double MP=20_000;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,0,67,false,false,
        (a,i)->6,(a,i,r)->Combat.currentHostile(a),(a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,false,1);
    private static AciApi.Adapter heroInput(int mode){
        return new StandardCast.Profile(AciApi.Role.CONTROL,mode,67,false,false,(a,i)->6,
            (a,i,r)->Combat.currentHostile(a),(a,t,i)->t instanceof Mob foe&&extendedCandidate(a,foe,i),t->null,true,0);
    }
    private static final AciApi.Adapter CHOSEN_INPUT=heroInput(0),TRUE_HERO_INPUT=heroInput(2);
    static boolean heroInput(AciApi.Adapter a){return a==CHOSEN_INPUT||a==TRUE_HERO_INPUT;}
    static AciApi.Adapter input(ManasSkillInstance i){
        var r=route(i);return (r==Route.CHOSEN||r==Route.VILLAIN||r==Route.DEMON)?CHOSEN_INPUT:r==Route.TRUE_HERO?TRUE_HERO_INPUT:r==null?null:INPUT;
    }
    static boolean expanded(ManasSkillInstance i){var r=route(i);return r!=null&&r.expanded();}
    static boolean extendedCandidate(Mob a,Mob t,ManasSkillInstance i){return expanded(i)&&a.getTarget()==t&&candidate(a,i);}
    private enum Route {
        ABYSS("dragon_factor_abyss","ability.factors.DragonFactorAbyssSkill"),
        EARTH("dragon_factor_earth","ability.factors.DragonFactorEarthSkill"),
        FROST("dragon_factor_frost","ability.factors.DragonFactorFrostSkill"),
        SCORCH("dragon_factor_scorch","ability.factors.DragonFactorScorchSkill"),
        STORM("dragon_factor_storm","ability.factors.DragonFactorStormSkill"),
        SPIRIT("dragon_spirit_haki","ability.extra.DragonSpiritHakiSkill"),
        BASIC("tensura","haki",BASE_HAKI), HERO("tensura","hero_haki",BASE_HERO), MORTAL("tensura","mortal_fear",BASE_MORTAL),
        DEMON("tensura","demon_lord_haki",BASE_DEMON),
        VILLAIN("tensura","villain",BASE_VILLAIN),
        CHOSEN("tensura","chosen_one",BASE_CHOSEN), TRUE_HERO("trnightmare","true_hero",NIGHTMARE_TRUE_HERO);
        final ResourceLocation id;
        final String implementation;
        Route(String path,String name){this("trorigins",path,PREFIX+name);}
        Route(String namespace,String path,String name){id=ResourceLocation.fromNamespaceAndPath(namespace,path);implementation=name;}
        boolean base(){return this==BASIC||this==HERO||this==MORTAL||expanded();}
        boolean expanded(){return this==DEMON||this==VILLAIN||this==CHOSEN||this==TRUE_HERO;}
        boolean hero(){return this==HERO||this==CHOSEN||this==TRUE_HERO;}
        boolean scopedFear(){return this==MORTAL||expanded();}
        int mode(){return this==TRUE_HERO?2:0;}
        int modes(){return switch(this){case SPIRIT->3;case CHOSEN,VILLAIN,DEMON->2;case TRUE_HERO->5;default->1;};}
        double cost(){return this==TRUE_HERO?0D:this==DEMON?50D:base()?25D:MP;}
        double minEP(){return this==BASIC?100000D:this==TRUE_HERO?5000000D:200000D;}
    }
    private static final Route[] ROUTES=Route.values();
    private static final class Installed {
        static final boolean MATCH=match();
        private static boolean match(){
            try{return OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("trorigins",DIGEST);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private static final class Frame {
        final Mob a,t;
        final ManasSkillInstance i;
        final Route route;
        final Enum<?> variant;
        int attempted,paid;
        boolean held,releasing,releaseEntered,releaseSeen,revoked;
        AreaField body;
        Frame(Mob a,Mob t,ManasSkillInstance i,Route r,Enum<?> v){this.a=a;this.t=t;this.i=i;route=r;variant=v;}
    }
    private record Lease(WeakReference<Mob> caster,WeakReference<Mob> foe,
                         WeakReference<ManasSkillInstance> skill,WeakReference<AreaField> body,
                         Route route,Enum<?> variant,long expires) {}
    private static final Map<Mob,Lease> CASTERS=new WeakHashMap<>();
    private static final Map<AreaField,Lease> BODIES=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<AreaField> PUSH=new ThreadLocal<>();
    private static final java.util.Set<AreaField> RETIRED=java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private static final class BasePin {
        static final boolean MATCH=OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore();
    }
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static Route route(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||i.getSkillId()==null||!(i.getSkill() instanceof ScopedSkill))return null;
        for(var r:ROUTES)if(r.id.equals(i.getSkillId())&&r.implementation.equals(i.getSkill().getClass().getName())
            &&i.getModes()==r.modes()){
            if(r==Route.DEMON)return Settings.scopedDemonHaki&&BasePin.MATCH?r:null;
            if(r==Route.VILLAIN)return Settings.scopedVillainHaki&&BasePin.MATCH?r:null;
            if(r.expanded())return Settings.scopedHeroHaki&&BasePin.MATCH?r:null;
            if(r.base())return (r==Route.MORTAL?Settings.scopedMortalFear:Settings.coreHeldHaki)&&BasePin.MATCH?r:null;
            return Settings.originsHeldFields&&Installed.MATCH?r:null;
        }
        return null;
    }
    static boolean additionalDemonMode(ManasSkillInstance i){return route(i)==Route.DEMON;}
    static boolean matches(ManasSkillInstance i){return route(i)!=null;}
    private static Enum<?> spiritVariant(Mob a){
        try{
            var races=RaceAPI.getRaceFrom(a);
            var ri=races==null?null:races.getRace().orElse(null);
            var race=ri==null?null:ri.getRace();
            if(race==null)return null;
            Class<?> k=race.getClass();
            while(k!=null&&!k.getName().equals(PREFIX+"race.SubTrueDragonRace"))k=k.getSuperclass();
            if(k==null)return null;
            var v=k.getMethod("getDragonSpiritVariant").invoke(race);
            return v instanceof Enum<?> e&&e.getDeclaringClass().getName().equals(SPIRIT_BODY+"$DragonSpiritVariant")?e:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    private static boolean shape(ManasSkillInstance i,Route r){
        try{
            if(r.base()){
                var cfg=ConfigRegistry.getConfig(ExtraSkillConfig.class);
                var g=cfg.Haki;
                if(r==Route.MORTAL){
                    var m=cfg.MortalFear;
                    return g.magiculeCost==25D&&g.fearDuration==200&&g.cooldown==5&&g.cooldownMastered==3
                        &&m!=null&&m.epAcquirement==200000D&&m.epDifferenceMultiplier==.25D&&m.hakiRadius==7D
                        &&m.strengthDuration==1200&&m.strengthLevel==3&&m.strengthLevelMastered==7;
                }
                return g.magiculeCost==25D&&g.hakiRadius==15D&&g.fearDuration==200&&g.epDifferenceMultiplier==.25D
                    &&g.epAcquirement==100000D&&g.cooldown==5&&g.cooldownMastered==3
                    &&(r!=Route.DEMON||cfg.DemonLordHaki.epAcquirement==200000D
                        &&cfg.DemonLordHaki.epDifferenceMultiplier==.5D&&cfg.DemonLordHaki.magiculeCost==50D)
                    &&(r!=Route.VILLAIN||cfg.DemonLordHaki.epAcquirement==200000D
                        &&cfg.DemonLordHaki.epDifferenceMultiplier==.5D
                        &&ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class).Villain.magiculeCostHaki==25D)
                    &&(!r.hero()||cfg.HeroHaki.epAcquirement==200000D&&cfg.HeroHaki.epDifferenceMultiplier==.375D)
                    &&(!r.expanded()||g.speedMultiplier==.05D);
            }
            var field=i.getSkill().getClass().getDeclaredField("CONFIG");
            if(!field.trySetAccessible())return false;
            var c=field.get(null);if(c==null)return false;
            var k=c.getClass();
            return k.getField("magiculeCost").getDouble(c)==MP&&k.getField("hakiRadius").getDouble(c)==15
                && k.getField("effectDuration").getInt(c)==200&&k.getField("epDifferenceMultiplier").getDouble(c)==.25
                && k.getField("damage").getInt(c)==(r==Route.SPIRIT?40:50)
                && k.getField("damageTrueDragon").getInt(c)==(r==Route.SPIRIT?20:25)
                && k.getField("cooldown").getInt(c)==5&&k.getField("cooldownMastered").getInt(c)==3;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static boolean same(Mob a,Mob t,ManasSkillInstance i,Route r){
        if(a==null||t==null||route(i)!=r||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>36
            ||!a.hasLineOfSight(t)||t.isAlliedTo(a)||t.isInvulnerable()||t.isNoAi()||t.isBaby()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||AddonPressLanes.opponent(a,i)!=t)return false;
        if(r.base()){
            // Mode 1 is Charisma, a separate ownership-changing input. Never dispatch it.
            if((r==Route.VILLAIN||r==Route.DEMON)&&(i.onCoolDown(1)||a.isAlliedTo(t)||!a.onGround()||!t.onGround()))return false;
            double caster=EnergyHelper.getMaxEP(a),foe=EnergyHelper.getMaxEP(t);
            if(a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||a.isBaby()||a.isNoAi()||a.isPassenger()||a.isVehicle()
                ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()||!a.canAttack(t)
                ||!t.canAttack(a)||i.isMastered(a)||i.getMastery()<0||!Double.isFinite(i.getMastery())
                ||!Double.isFinite(caster)||!Double.isFinite(foe)||foe<=0||caster<r.minEP()
                ||caster<foe*3D||t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
                ||r==Route.MORTAL&&(!Float.isFinite(a.getBbHeight())||a.getBbHeight()<.5F||a.getBbHeight()>2.2F)
                ||!loaded(w,a.getBoundingBox().inflate(17)))return false;
        }
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        BlockPos p=a.blockPosition();
        for(int x:new int[]{p.getX()-17,p.getX(),p.getX()+17})
            for(int z:new int[]{p.getZ()-17,p.getZ(),p.getZ()+17})
                if(!w.hasChunkAt(new BlockPos(x,p.getY(),z)))return false;
        return true;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean reserve(Mob a,ManasSkillInstance i,int bills){
        var r=route(i);if(r==null)return false;
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,r.mode())!=r.cost()||s.getAuraCost(a,i,r.mode())!=0
            ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var d=TensuraStorages.getExistenceFrom(a);
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return d!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(d.getMagicule())
            &&d.getMagicule()>=Math.max(1,max*.10)+bills*r.cost()&&Double.isFinite(d.getAura());
    }
    private static String key(Route r,Mob a){return r==Route.MORTAL?HAKI_ID+"_"+a.getId():HAKI_ID;}
    private static boolean fresh(Mob a,ManasSkillInstance i,Route r){
        var tag=i.getTag();
        return tag==null||tag.getInt(key(r,a))==0&&!tag.contains("scale")
            &&(r!=Route.MORTAL||tag.getAllKeys().stream().noneMatch(k->k.startsWith("HakiID_")&&tag.getInt(k)!=0));
    }
    public static <T extends Entity> java.util.List<T> mortalRoster(LivingEntity a,ManasSkillInstance i,int tick,int mode,java.util.List<T> nativeRoster){
        var f=ACTIVE.get();if(f==null||f.a!=a||f.route!=Route.MORTAL)return nativeRoster;
        // Keep singular caster fallback only when the provider's real native subordinate scan was already empty.
        if(f.i!=i||tick!=0||mode!=0||!f.held||f.revoked||!nativeRoster.isEmpty()||!same(f.a,f.t,i,f.route))throw new Decline();
        return nativeRoster;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=route(i);
        return r!=null&&a.getTarget() instanceof Mob t&&same(a,t,i,r)&&!CASTERS.containsKey(a)
            &&a.level().getGameTime()>=LAST.getOrDefault(a,0L)&&fresh(a,i,r)&&!i.onCoolDown(r.mode())&&i.canActivateSkill(a,r.mode())
            &&(!r.expanded()||!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FEAR)))
            &&shape(i,r)&&reserve(a,i,2)&&(r!=Route.SPIRIT||spiritVariant(a)!=null);
    }
    public static boolean canPress(LivingEntity a,ManasSkillInstance i,int mode){
        var frame=ACTIVE.get();if(frame!=null&&frame.a==a)return false;
        // Exclude only our own licensed field/mode on this actor; unrelated native casts still delegate.
        if(!(a instanceof Mob mob)||!CASTERS.containsKey(mob))return true;
        var lease=CASTERS.get(mob);
        return lease==null||lease.skill().get()!=i||mode!=lease.route().mode();
    }
    public static boolean enterHold(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        var f=ACTIVE.get();
        if(f==null||f.a!=a)return canPress(a,i,mode);
        if(f.i!=i||mode!=f.route.mode()||tick!=0||f.held||f.revoked)return false;
        f.held=true;
        return true;
    }
    public static boolean enterRelease(LivingEntity a,ManasSkillInstance i,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return true;
        if(!f.releasing||f.releaseEntered||f.i!=i||mode!=f.route.mode())return false;
        f.releaseEntered=true;return true;
    }
    public static void observeRelease(LivingEntity a,ManasSkillInstance i,int mode){
        var f=ACTIVE.get();
        if(f!=null&&f.a==a&&f.i==i&&mode==f.route.mode()&&f.paid>0)f.releaseSeen=true;
    }
    static boolean pulse(Mob a,Mob t,ManasSkillInstance i,int tick,BooleanSupplier original,Runnable release){
        if(tick!=0||ACTIVE.get()!=null||a.getTarget()!=t||!candidate(a,i))return false;
        var r=route(i);var v=r==Route.SPIRIT?spiritVariant(a):null;
        if(r==Route.SPIRIT&&v==null)return false;
        var f=new Frame(a,t,i,r,v);
        ACTIVE.set(f);LAST.put(a,a.level().getGameTime()+SPACING);
        boolean held=false;
        try{
            try{held=original.getAsBoolean();}
            catch(Decline denied){held=false;}
            finally{if(f.paid>0){f.releasing=true;try{release.run();}finally{f.releasing=false;}}}
            boolean accepted=held&&f.releaseSeen&&f.paid==2&&f.body!=null&&valid(f.body,BODIES.get(f.body))
                &&(!r.expanded()||i.getCoolDown(r.mode())==5);
            if(f.body!=null&&!accepted){revoke(f.body);f.body.discard();}
            return accepted;
        }catch(RuntimeException e){
            if(f.body!=null){revoke(f.body);f.body.discard();}
            throw e;
        }finally{ACTIVE.remove();}
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,boolean factory,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||a!=f.a)return original.getAsBoolean();
        if(i!=f.i||mode!=f.route.mode()||!f.held||f.revoked||!same(f.a,f.t,i,f.route)||!fresh(f.a,i,f.route)
            ||(factory?f.attempted!=1||f.paid!=1:f.attempted!=0||f.paid!=0)
            ||!reserve(f.a,i,2-f.paid))return true;
        f.attempted++;
        var d=TensuraStorages.getExistenceFrom(a);
        double mp=d.getMagicule(),ap=d.getAura();
        if(original.getAsBoolean())return true;
        f.paid++; // Native helper replied success; release even on a later accounting mismatch.
        return (f.route.expanded()&&TensuraStorages.getExistenceFrom(a)!=d)||Math.abs((mp-d.getMagicule())-f.route.cost())>1.e-5||d.getAura()!=ap||f.revoked;
    }
    private static boolean variant(AreaField b,Route r,Enum<?> expected){
        try{
            if(r.base()){
                return b instanceof HakiField h&&b instanceof ScopedField&&h.getClass()==HakiField.class
                    &&h.getVariant()==(r==Route.VILLAIN||r==Route.DEMON?HakiField.HakiVariant.DEMON_LORD:r==Route.BASIC?HakiField.HakiVariant.DEFAULT:r.hero()?HakiField.HakiVariant.HERO:HakiField.HakiVariant.MORTAL_FEAR)
                    &&(r!=Route.MORTAL?h.getSize()==15F:h.getOwner() instanceof Mob owner
                        &&!h.isSubordinate()&&h.getSize()==(float)(7D*owner.getBbHeight())&&h.getEffectSizeMultiplier()==owner.getBbHeight()/1.8F)
                    &&h.getFearDuration()==200&&h.getTickEachHit()==5
                    &&h.getEpDifferenceMultiplier()==(r==Route.VILLAIN||r==Route.DEMON?.5D:r.hero()?.375D:.25D)&&h.getLife()==16;
            }
            String k=r==Route.SPIRIT?SPIRIT_BODY:FACTOR_BODY;
            if(b==null||!(b instanceof ScopedField)||!b.getClass().getName().equals(k))return false;
            var v=b.getClass().getMethod("getVariant").invoke(b);
            if(!(v instanceof Enum<?> e)||!e.getDeclaringClass().getName().equals(k+(r==Route.SPIRIT?"$DragonSpiritVariant":"$DragonFactorVariant")))return false;
            return r==Route.SPIRIT?e==expected:e.name().equals(r.name());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    public static boolean insert(Level l,Entity body,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||body instanceof AreaField foreign&&foreign.getOwner()!=f.a)return original.getAsBoolean();
        if(!(body instanceof AreaField b)||f.revoked||l!=f.a.level()||b.getOwner()!=f.a||f.body!=null||f.paid!=2
            ||!same(f.a,f.t,f.i,f.route)||!variant(b,f.route,f.variant)||!fresh(f.a,f.i,f.route))throw new Decline();
        var source=b.getSkill();
        if(source==null||source.getSkill()!=f.i.getSkill()||!f.route.id.equals(source.getSkillId())
            ||b.getMode()!=f.route.mode())throw new Decline();
        f.body=b;
        var lease=new Lease(new WeakReference<>(f.a),new WeakReference<>(f.t),new WeakReference<>(f.i),
            new WeakReference<>(b),f.route,f.variant,l.getGameTime()+LIFE);
        BODIES.put(b,lease);CASTERS.put(f.a,lease);
        if(!original.getAsBoolean()||b.isRemoved()||!same(f.a,f.t,f.i,f.route)){
            revoke(b);b.discard();throw new Decline();
        }
        return true;
    }
    public static boolean marked(Entity b){return b instanceof AreaField f&&BODIES.containsKey(f);}
    private static boolean valid(AreaField b,Lease l){
        if(l==null||RETIRED.contains(b)||l.body().get()!=b||b.isRemoved()||b.level().getGameTime()>=l.expires())return false;
        var a=l.caster().get();var t=l.foe().get();var i=l.skill().get();
        if(a==null||i==null||CASTERS.get(a)!=l||b.getOwner()!=a||b.level()!=a.level()||!same(a,t,i,l.route())
            ||!(b.level() instanceof ServerLevel world)||world.getEntity(b.getUUID())!=b
            ||!variant(b,l.route(),l.variant())||l.route()==Route.SPIRIT&&spiritVariant(a)!=l.variant()
            ||i.getTag()==null||i.getTag().getInt(key(l.route(),a))!=b.getId())return false;
        if(l.route().base()&&(!(b instanceof HakiField h)||h.getEp()!=EnergyHelper.getMaxEP(a)))return false;
        return b.position().distanceToSqr(a.position())<=9;
    }
    public static boolean allowed(AreaField b,Entity t){
        var l=BODIES.get(b);
        if(l==null)return true;
        var f=ACTIVE.get();if(f!=null&&f.body==b)return false;
        return t==l.foe().get()&&valid(b,l);
    }
    public static boolean tick(AreaField b){
        if(!marked(b)||valid(b,BODIES.get(b)))return true;
        revoke(b);b.discard();return false;
    }
    private static void revoke(AreaField b){
        var l=BODIES.get(b);
        if(l==null)return;
        var a=l.caster().get();var i=l.skill().get();
        if(a!=null&&CASTERS.get(a)==l)CASTERS.remove(a);
        if(a!=null&&i!=null&&i.getTag()!=null&&i.getTag().getInt(key(l.route(),a))==b.getId()){
            i.getTag().remove(key(l.route(),a));i.markDirty();
        }
        RETIRED.add(b);
        // Keep the weak body mark until entity GC so removal callbacks cannot re-enable hits or saves.
    }
    public static boolean baseFear(AreaField body,LivingEntity victim,net.minecraft.world.effect.MobEffectInstance effect,
                                   java.util.UUID source,io.github.manasmods.manascore.skill.api.ManasSkill skill,int mode,BooleanSupplier nativeAdd){
        var l=BODIES.get(body);if(l==null)return nativeAdd.getAsBoolean();
        var a=l.caster().get();var i=l.skill().get();var fear=TensuraMobEffects.getReference(TensuraMobEffects.FEAR);
        if(!l.route().base()||!allowed(body,victim)||a==null||i==null||!a.getUUID().equals(source)||i.getSkill()!=skill||mode!=l.route().mode()
            ||!effect.is(fear)||effect.getDuration()!=200||effect.getAmplifier()<0)return false;
        var old=victim.getEffect(fear);
        if(l.route().scopedFear()){
            if(old!=null||effect.getAmplifier()>64||!(victim instanceof Mob t))return false;
            // The real source-bearing effect can outlive its Haki body. Retain original foe/learned identity.
            return ScopedNightmareHybridStatus.runSourcedHaki(l,a,t,skill,mode,effect,
                ()->same(a,t,i,l.route())&&shape(i,l.route()),nativeAdd);
        }
        if(old!=null){
            var prov=(TensuraMobEffectInstance)(Object)old;var cause=prov.tensura$getSourceAbility();
            if(!source.equals(prov.tensura$getSource())||cause==null||cause.getSkill()!=skill||cause.getMode()!=0)return false;
        }
        return nativeAdd.getAsBoolean();
    }
    public static void basePush(AreaField body,LivingEntity t,Runnable nativePush){
        var l=BODIES.get(body);if(l==null){nativePush.run();return;}
        if(!l.route().base()||!allowed(body,t)||PUSH.get()!=null)return;
        PUSH.set(body);try{nativePush.run();}finally{PUSH.remove();}
    }
    public static boolean basePushWrite(LivingEntity t,Vec3 movement){
        var body=PUSH.get();if(body==null)return true;
        double d=movement.lengthSqr();return allowed(body,t)&&Double.isFinite(d)&&d<=16
            &&loaded((ServerLevel)body.level(),t.getBoundingBox().expandTowards(movement.scale(3D)).inflate(1));
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=ACTIVE.get();
        if(f!=null&&f.route.base()&&changes(e,f.a,f.t))f.revoked=true;
        ScopedNightmareHybridStatus.revokeIf(owner->owner instanceof Lease l&&l.route().scopedFear()
            &&changes(e,l.caster().get(),l.foe().get()));
        for(var body:BODIES.keySet()){
            var l=BODIES.get(body);
            if(l!=null&&l.route().base()&&changes(e,l.caster().get(),l.foe().get()))RETIRED.add(body);
        }
    }
    private static boolean changes(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e,Mob a,Mob t){
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())return;
        if(e.getEntity() instanceof AreaField b&&marked(b))revoke(b);
        else if(e.getEntity() instanceof Mob a){
            ScopedNightmareHybridStatus.revokeIf(owner->owner instanceof Lease l&&l.route().scopedFear()
                &&(l.caster().get()==a||l.foe().get()==a));
            var l=CASTERS.get(a);var f=l==null?null:l.body().get();
            if(f!=null)revoke(f);
            for(var body:BODIES.keySet()){
                var lease=BODIES.get(body);if(lease!=null&&lease.route().base()&&lease.foe().get()==a)RETIRED.add(body);
            }
        }
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        ScopedNightmareHybridStatus.dropIf(owner->owner instanceof Lease l&&l.route().scopedFear()
            &&(l.caster().get()==null||l.caster().get().level().getServer()==event.getServer()));
    }
    private OriginsHeldFields(){}
}

