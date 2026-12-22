package dev.tensura.aci;

import com.github.hvnbael.trnightmare.feature.nation.NationService;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import io.github.manasmods.tensura.entity.magic.field.MagicExplosion;
import io.github.manasmods.tensura.entity.magic.misc.MagicLandmineEntity;
import io.github.manasmods.tensura.entity.monster.ArchDaemonEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One genuine native Chain: the immediate field and both real MAGIC_FULL timer mines. */
public final class ScopedChainExplosion implements AciApi.Adapter {
    public interface Woven {}
    public interface MineHook {}
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.aspectual.explosion.ChainExplosionMagic";
    static final ScopedChainExplosion INPUT=new ScopedChainExplosion();
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:chain_explosion"), PREREQUISITE=ResourceLocation.parse("tensura:explosion");
    private static final String MARK="tensura_aci_scoped_chain_explosion_v1";
    private static final int CHANT=140, FIELD_LIFE=50, DELAY=30, LIMIT=8;
    private static final double MP=80000D, REACH=32D;
    private static final float RADIUS=10F, SECONDARY=200F;
    private static final Map<Mob,Cast> RUNS=new WeakHashMap<>();
    private static final Map<MagicLandmineEntity,Mine> MINES=new WeakHashMap<>();
    private static final Map<MagicExplosion,Field> FIELDS=new WeakHashMap<>();
    private static final ThreadLocal<Input> CURRENT=new ThreadLocal<>();
    private static final ThreadLocal<Mine> TIMER=new ThreadLocal<>();
    private static final ThreadLocal<Hit> IMPACT=new ThreadLocal<>();
    private enum Phase{PRESS,RELEASE}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Pin{
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Cast{
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int key,preset;final long started;
        final CompoundTag tag=new CompoundTag();final Vec3[] centers=new Vec3[3];final Field[] f=new Field[3];final Mine[] m=new Mine[3];
        TickingSkill held;AbilitySlot carrier;CompoundTag projected;Vec3 anchor;
        int n=-1,insertions;long armedAt;
        boolean paid,armed,revoked,terminal;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();started=w.getGameTime();
            preset=TensuraStorages.getAbilityFrom(a).getActivePreset();
        }
    }
    private static final class Input{
        final Cast cast;final Phase phase;boolean dispatched,selected,entered,attempted,spread;
        Input(Cast c,Phase p){cast=c;phase=p;}
    }
    private static final class Mine{
        final Cast c;final MagicLandmineEntity e;final int index;int expected;
        boolean fired,entering;
        Mine(Cast c,MagicLandmineEntity e,int index){this.c=c;this.e=e;this.index=index;expected=index*DELAY;}
    }
    private static final class Field{
        final Cast c;final MagicExplosion e;final int index;final long born;boolean receipt;
        Field(Cast c,MagicExplosion e,int index){this.c=c;this.e=e;this.index=index;born=c.w.getGameTime();}
    }
    private record Hit(Field f,DamageSource secondary){}
    private ScopedChainExplosion(){}
    static ScopedChainExplosion adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedChainExplosion&&!Settings.legacyNativeAdapters&&Pin.OK
            &&i!=null&&i.getModes()==1&&i.getSkill() instanceof Woven&&ID.equals(i.getSkillId())
            &&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(AspectualMagicConfig.class);var q=root==null?null:root.ChainExplosion;var m=(Magic)i.getSkill();
        return q!=null&&q.castTime==CHANT&&q.magiculeCost==MP&&q.range==REACH&&q.explosionNumber==3
            &&q.magicDamage==SECONDARY&&q.magicDamageMastered==300F&&q.explosionRadius==RADIUS
            &&q.explosionRadiusMastered==15F&&q.explosionDelay==DELAY&&m.getCastingTime(i,a)==CHANT
            &&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean learned(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!config(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getSkill(ID).orElse(null)!=i)return false;
        var prior=book.getSkill(PREREQUISITE).orElse(null);
        return prior!=null&&!prior.shouldRemove()&&!prior.isTemporarySkill()&&!prior.isSubInstance()
            &&ScopedExplosionField.SKILL.equals(prior.getSkill().getClass().getName())&&prior.isMastered(a);
    }
    private static boolean world(ServerLevel w){
        return w.getServer().isSameThread()&&w.getDifficulty()!=Difficulty.HARD
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    private static boolean actor(Mob a,ServerLevel w,ManasSkillInstance i){
        return a.getClass()==ArchDaemonEntity.class&&a.level()==w&&w.getEntity(a.getUUID())==a
            &&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!a.isInLiquid()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.hasInfiniteMaterials()&&!StockCastOwnership.blocksAci(a)
            &&Combat.ordinaryMovementMob(a)&&NativeOwnership.confirmedUnowned(a)&&!NativeOrigins.changing(a)&&!SerpentLance.summoned(a)
            &&world(w)&&learned(a,i);
    }
    private static boolean pair(Mob a,Mob t,ServerLevel w,ManasSkillInstance i){
        return t.getClass()==Warden.class&&t.level()==w&&w.getEntity(t.getUUID())==t&&t.isAlive()&&!t.isRemoved()
            &&!t.isBaby()&&!t.hasInfiniteMaterials()&&!t.isInvulnerable()&&!t.isPassenger()&&!t.isVehicle()&&!t.isInLiquid()
            &&!StockCastOwnership.blocksAci(t)&&actor(a,w,i)&&ScopedNightmareSlotReactions.ordinary(a,t)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&a.distanceToSqr(t)<=REACH*REACH
            &&ScopedNuclearProtection.clear(t)&&t.getActiveEffects().isEmpty();
    }
    private static boolean funds(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        double gain=a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.ABILITY_MASTERY_GAIN);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=MP+Math.max(1D,max*.1D)&&Double.isFinite(gain)&&gain>0&&i.getMastery()+gain<i.getMaxMastery()
            &&i.canActivateSkill(a,0)&&!i.onCoolDown(0);
    }
    private static boolean noResidue(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.contains("circleX")&&!n.contains("circleY")&&!n.contains("circleZ")
            &&!n.contains("MagicCircleID");
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.level() instanceof ServerLevel w&&a.getTarget() instanceof Mob t&&pair(a,t,w,i)&&funds(a,i)&&noResidue(i)
            &&t.getMaxHealth()==500F&&t.getHealth()>400F&&!RUNS.containsKey(a);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    @Override public double range(Mob a,ManasSkillInstance i){return REACH;}
    @Override public double priority(){return 74;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static Vec3 position(Vec3 p,int k){
        double phi=6.283185307179586D/3D*k;
        float spread=(10*2)/3F;
        return p.add(Math.cos(phi)*spread,0D,Math.sin(phi)*spread);
    }
    private static AABB box(Vec3 p){return new AABB(p.x-20D,p.y-10D,p.z-20D,p.x+20D,p.y+30D,p.z+20D);}
    private static boolean sameBox(AABB a,AABB b){
        return Math.abs(a.minX-b.minX)<1.e-7D&&Math.abs(a.minY-b.minY)<1.e-7D&&Math.abs(a.minZ-b.minZ)<1.e-7D
            &&Math.abs(a.maxX-b.maxX)<1.e-7D&&Math.abs(a.maxY-b.maxY)<1.e-7D&&Math.abs(a.maxZ-b.maxZ)<1.e-7D;
    }
    private static boolean wardAndTerritory(Cast c,AABB b){
        if(!loaded(c.w,b)||!XzsSovereignRays.clearWardState(c.w,c.a))return false;
        var lo=new ChunkPos(BlockPos.containing(b.minX,b.minY,b.minZ));var hi=new ChunkPos(BlockPos.containing(b.maxX,b.maxY,b.maxZ));
        try{
            for(int x=lo.x;x<=hi.x;x++)for(int z=lo.z;z<=hi.z;z++)
                if(NationService.nationAt(c.w.getServer(),c.w.dimension(),new ChunkPos(x,z))!=null)return false;
            return true;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean sibling(Cast c,Entity e){
        for(var f:c.f)if(f!=null&&f.e==e)return true;
        for(var m:c.m)if(m!=null&&m.e==e)return true;
        return false;
    }
    private static boolean room(Cast c,Vec3 p,AABB b,boolean keepOriginal){
        return finite(p)&&wardAndTerritory(c,b)&&c.w.canSeeSky(BlockPos.containing(p).above())
            &&c.w.players().stream().noneMatch(q->q.distanceToSqr(p)<64D*64D||q.distanceToSqr(c.a)<64D*64D)
            &&(!keepOriginal||b.intersects(c.t.getBoundingBox()))
            &&c.w.getEntitiesOfClass(Entity.class,b,e->e!=c.a&&e!=c.t&&e.isAlive()&&!sibling(c,e)
                &&(e instanceof BarrierPart||!e.isSpectator())).isEmpty();
    }
    private static boolean rooms(Cast c,boolean target){
        if(!finite(c.anchor))return false;
        for(var p:c.centers)if(!room(c,p,box(p),target))return false;
        return true;
    }
    private static boolean ray(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        return loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(REACH))).inflate(2D))
            &&ObjectSelectionHelper.getTargetingEntity(a,REACH,false,true)==t;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!(t instanceof Mob m)||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,m.getEyePosition());a.setYHeadRot(a.getYRot());return ray(a,m);
    }
    private static AbilitySlot selected(Cast c){
        var s=TensuraStorages.getAbilityFrom(c.a);
        if(s==null||s.getActivePreset()!=c.preset)return null;
        var l=s.getAbilitySlots(c.preset);
        return c.key>=0&&c.key<l.size()&&s.isAbilityInActivePreset(c.key,c.i.getSkill(),0)?l.get(c.key):null;
    }
    private static boolean prepared(Cast c){
        return !c.revoked&&pair(c.a,c.t,c.w,c.i)&&selected(c)==c.carrier&&noResidue(c.i);
    }
    private static Input frame(ManasSkillInstance i,LivingEntity a){
        var q=CURRENT.get();return q!=null&&q.cast.i==i&&q.cast.a==a?q:null;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(CURRENT.get()!=null||RUNS.size()>=LIMIT||!(t instanceof Mob target)||!aim(a,t,i)||TensuraStorages.getAbilityFrom(a)==null)return false;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||!b.getHeldSkills().isEmpty())return false;
        var c=new Cast(a,target,i,key);c.carrier=selected(c);
        if(c.carrier==null)return false;
        var q=new Input(c,Phase.PRESS);CURRENT.set(q);
        try{
            if(!stock.getAsBoolean()||!q.entered||!q.selected||!prepared(c)||!anchorTag(c)||!rooms(c,true))return false;
            var l=b.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,key)).toList();
            if(l.size()!=1)return false;
            c.held=l.getFirst();RUNS.put(a,c);return true;
        }catch(Declined refused){return false;}finally{CURRENT.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int key,int n,BooleanSupplier stock,Runnable release){
        var c=RUNS.get(a);
        if(c==null||c.revoked||c.armed||CURRENT.get()!=null||c.t!=t||c.i!=i||c.held!=h||c.key!=key
            ||n!=c.n+1||n>CHANT||c.w.getGameTime()-c.started>CHANT+5L||!pair(a,c.t,c.w,i)||!funds(a,i))return false;
        c.n=n;c.carrier=selected(c);
        if(c.carrier==null||!stock.getAsBoolean())return false;
        if(n<CHANT)return true;
        if(c.t.getHealth()<=400F||!anchorTag(c)||!rooms(c,true))return false;
        var q=new Input(c,Phase.RELEASE);CURRENT.set(q);
        try{
            release.run();
            if(q.entered&&q.spread&&c.paid&&c.insertions==3&&prepared(c)&&rooms(c,true)&&batchReceipts(c)){
                c.armed=true;c.armedAt=c.w.getGameTime();
            }
            return false;
        }finally{CURRENT.remove();if(!c.armed)retire(c);}
    }
    static void finish(Mob a){var c=RUNS.get(a);if(c!=null&&!c.armed)retire(c);}
    private static boolean anchorTag(Cast c){
        return c.anchor!=null&&c.tag.contains("circleX")&&c.tag.contains("circleY")&&c.tag.contains("circleZ")
            &&c.anchor.equals(new Vec3(c.tag.getDouble("circleX"),c.tag.getDouble("circleY"),c.tag.getDouble("circleZ")));
    }
    public static boolean pressDispatch(ManasSkillInstance i,LivingEntity a,int key,int mode,BooleanSupplier stock){
        var q=frame(i,a);if(q==null)return stock.getAsBoolean();
        if(q.phase!=Phase.PRESS||q.dispatched||key!=q.cast.key||mode!=0||!prepared(q.cast))return false;
        q.dispatched=true;return stock.getAsBoolean();
    }
    public static void releaseDispatch(ManasSkillInstance i,LivingEntity a,int key,int mode,boolean skip,Runnable stock){
        var q=frame(i,a);if(q==null){stock.run();return;}
        if(q.phase!=Phase.RELEASE||q.dispatched||key!=q.cast.key||mode!=0||!skip||!prepared(q.cast))return;
        q.dispatched=true;stock.run();
    }
    public static Object selection(ManasSkillInstance i,LivingEntity a,Object actual,boolean press){
        var q=frame(i,a);if(q==null)return actual;
        return q.dispatched&&press==(q.phase==Phase.PRESS)&&actual==i&&prepared(q.cast)?actual:null;
    }
    public static void nativeInput(ManasSkillInstance i,LivingEntity a,int key,int mode,int n,Runnable stock){
        var q=frame(i,a);if(q==null){stock.run();return;}
        if(!q.dispatched||q.entered||key!=q.cast.key||mode!=0||n!=(q.phase==Phase.PRESS?-1:CHANT)||!prepared(q.cast))return;
        q.entered=true;
        try{stock.run();}catch(Declined refused){/* Complete only the stock input cleanup outside this frame. */}
    }
    public static CompoundTag tag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var q=CURRENT.get();return q!=null&&q.entered&&q.cast.i==i?q.cast.tag:stock.get();
    }
    public static LivingEntity nativeTarget(LivingEntity a,double range,boolean first,boolean second,Supplier<LivingEntity> stock){
        var q=CURRENT.get();
        if(q==null||q.cast.a!=a)return stock.get();
        var c=q.cast;
        if(!q.entered||q.phase!=Phase.PRESS||q.selected||range!=REACH||first||!second||!prepared(c))throw new Declined();
        var actual=stock.get();
        if(actual!=c.t||!prepared(c))throw new Declined();
        c.anchor=actual.position();
        for(int n=0;n<3;n++)c.centers[n]=position(c.anchor,n);
        if(!rooms(c,true))throw new Declined();
        q.selected=true;return actual;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var q=frame(i,a);if(q==null)return stock.getAsBoolean();
        var c=q.cast;
        if(q.phase!=Phase.RELEASE||!q.entered||q.attempted||mode!=0||!prepared(c)||!funds(c.a,i)||!anchorTag(c)||!rooms(c,true))return true;
        q.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        c.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Double.isFinite(ep.getMagicule())
            &&Math.abs(mp-ep.getMagicule()-MP)<1.e-6D&&ep.getAura()==ap;
        return !c.paid||!prepared(c)||!rooms(c,true);
    }
    public static void spread(ManasSkillInstance i,LivingEntity a,int mode,Vec3 p,Runnable stock){
        var q=frame(i,a);if(q==null){stock.run();return;}
        var c=q.cast;
        if(q.spread||q.phase!=Phase.RELEASE||!q.entered||!c.paid||mode!=0||!c.anchor.equals(p)
            ||!anchorTag(c)||!prepared(c)||!rooms(c,true))throw new Declined();
        q.spread=true;stock.run();
        if(c.insertions!=3)throw new Declined();
    }
    private static boolean fieldPayload(MagicExplosion e,Cast c,int n){
        return (Object)e instanceof ScopedExplosionField.BodyHook&&e.getClass()==MagicExplosion.class&&e.level()==c.w&&e.getOwner()==c.a
            &&e.position().equals(c.centers[n])&&!e.isVisualOnly()&&!e.isLimitedGriefing()&&e.isElementalAttack()&&e.getMode()==0
            &&e.getSize()==RADIUS&&e.getLife()==FIELD_LIFE&&e.getTickEachHit()==1&&e.getDamage()==0F&&e.getSecondaryDamage()==SECONDARY
            &&e.getMpCost()==MP&&e.getApCost()==0D&&e.getTarget()==null&&sameBox(e.getBoundingBox().inflate(RADIUS),box(c.centers[n]))
            &&ProjectedNativeSkill.matches(e,c.i,c.projected);
    }
    private static boolean minePayload(MagicLandmineEntity m,Cast c,int n){
        return (Object)m instanceof MineHook&&m.getClass()==MagicLandmineEntity.class&&m.level()==c.w&&m.getOwner()==c.a&&m.noPhysics
            &&m.position().equals(c.centers[n])&&m.getExplosionType()==MagicLandmineEntity.ExplosionType.MAGIC_FULL
            &&m.getRadius()==(int)RADIUS&&m.getDamage()==0F&&m.getSecondaryDamage()==SECONDARY&&m.isElementalAttack()
            &&!m.isLimitedGriefing()&&m.getMode()==0&&m.getMpCost()==MP&&m.getApCost()==0D
            &&ProjectedNativeSkill.matches(m.getSkill(),c.i,c.projected);
    }
    private static boolean batchReceipts(Cast c){
        var f=c.f[0];
        if(f==null||FIELDS.get(f.e)!=f||f.e.isRemoved()||c.w.getEntity(f.e.getUUID())!=f.e||f.e.getAge()!=0||!fieldPayload(f.e,c,0))return false;
        for(int n=1;n<=2;n++){
            var m=c.m[n];
            if(m==null||MINES.get(m.e)!=m||m.e.isRemoved()||c.w.getEntity(m.e.getUUID())!=m.e
                ||m.e.getTriggerTimer()!=n*DELAY||!minePayload(m.e,c,n))return false;
        }
        return true;
    }
    public static boolean batchInsert(Level w,Entity e,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var q=frame(i,a);if(q==null)return stock.getAsBoolean();
        var c=q.cast;int n=c.insertions;
        if(q.phase!=Phase.RELEASE||!q.entered||!q.spread||!c.paid||n>2||w!=c.w||!prepared(c)||!rooms(c,true))throw new Declined();
        if(n==0&&e instanceof MagicExplosion p){
            c.projected=ProjectedNativeSkill.seal(p,c.i);
            if(c.projected==null||p.getAge()!=0||!fieldPayload(p,c,0))throw new Declined();
            var f=new Field(c,p,0);c.f[0]=f;FIELDS.put(p,f);
        }else if(n>0&&e instanceof MagicLandmineEntity m&&minePayload(m,c,n)&&m.getTriggerTimer()==n*DELAY){
            var mine=new Mine(c,m,n);c.m[n]=mine;MINES.put(m,mine);
        }else throw new Declined();
        e.getPersistentData().putBoolean(MARK,true);
        if(!stock.getAsBoolean()||c.w.getEntity(e.getUUID())!=e||e.isRemoved()
            ||!prepared(c)||!rooms(c,true)
            ||(n==0?!fieldPayload(c.f[0].e,c,0):!minePayload(c.m[n].e,c,n)||c.m[n].e.getTriggerTimer()!=n*DELAY))throw new Declined();
        c.insertions++;
        return true;
    }
    public static boolean marked(Entity e){
        return e!=null&&e.level() instanceof ServerLevel&&(e.getClass()==MagicExplosion.class||e.getClass()==MagicLandmineEntity.class)
            &&e.getPersistentData().getBoolean(MARK);
    }
    private static boolean running(Cast c){
        return c.armed&&!c.revoked&&RUNS.get(c.a)==c&&c.w.getGameTime()-c.armedAt<=2L*DELAY+FIELD_LIFE+3L
            &&(c.terminal?actor(c.a,c.w,c.i):pair(c.a,c.t,c.w,c.i));
    }
    public static boolean validField(MagicExplosion p){
        if(!marked(p))return true;
        var f=FIELDS.get(p);return f!=null&&f.c.f[f.index]==f&&running(f.c)&&f.c.w.getEntity(p.getUUID())==p
            &&p.getAge()>=0&&p.getAge()<=FIELD_LIFE&&f.c.w.getGameTime()-f.born<=FIELD_LIFE+1
            &&fieldPayload(p,f.c,f.index)&&room(f.c,p.position(),p.getBoundingBox().inflate(p.getSize()),false);
    }
    public static boolean allowField(MagicExplosion p,Entity t){
        if(!marked(p))return true;
        var f=FIELDS.get(p);
        return f!=null&&t==f.c.t&&p.getAge()==1&&!f.c.terminal&&validField(p);
    }
    public static <E extends Entity> List<E> roster(MagicExplosion p,List<E> actual){
        if(!marked(p))return actual;
        var f=FIELDS.get(p);
        if(f==null||!validField(p))return List.of();
        // Owner/sibling records cannot receive a positive native effect in the authorized batch.
        // A newly foreign recipient invalidates this whole sample, rather than silently truncating its native roster.
        if(actual.stream().anyMatch(e->e!=f.c.a&&e!=f.c.t&&e.isAlive()&&!sibling(f.c,e)))return List.of();
        return actual.stream().filter(e->e==f.c.a||e==f.c.t||sibling(f.c,e)).toList();
    }
    public static boolean unarmedDamage(Entity t,DamageSource source){
        if(source==null||!(source.getDirectEntity() instanceof MagicExplosion e)||!marked(e))return true;
        var h=IMPACT.get();return h!=null&&h.f.e==e&&h.secondary==source&&allowField(e,t);
    }
    private static boolean sameSource(Field f,DamageSource d){
        return d!=null&&d.getEntity()==f.c.a&&d.getDirectEntity()==f.e&&d.is(DamageTypes.EXPLOSION)
            &&d instanceof TensuraDamageSource td&&td.tensura$getAbilityMode()==0
            &&ProjectedNativeSkill.matches(td.tensura$getAbilityInstance(),f.c.i,f.c.projected);
    }
    public static boolean compound(Entity t,DamageSource primary,float d0,DamageSource secondary,float d1,BooleanSupplier stock){
        if(primary==null||!(primary.getDirectEntity() instanceof MagicExplosion p)||!marked(p))return stock.getAsBoolean();
        var f=FIELDS.get(p);
        if(f==null||IMPACT.get()!=null||f.receipt||!allowField(p,t)||d0!=0F||d1!=SECONDARY
            ||primary==secondary||!sameSource(f,primary)||!sameSource(f,secondary)
            ||f.index>0&&(f.c.f[f.index-1]==null||!f.c.f[f.index-1].receipt))return false;
        f.receipt=true;IMPACT.set(new Hit(f,secondary));
        try{return stock.getAsBoolean();}
        finally{IMPACT.remove();if(f.index==2)f.c.terminal=true;}
    }
    public static boolean damage(Entity t,DamageSource source,float amount,BooleanSupplier stock){
        if(source==null||!(source.getDirectEntity() instanceof MagicExplosion p)||!marked(p))return stock.getAsBoolean();
        var h=IMPACT.get();
        if(h==null||h.f.e!=p||source!=h.secondary||t!=h.f.c.t||amount!=SECONDARY||!allowField(p,t))return false;
        return ScopedNativePegasusContactFrame.externalChain(h.f.c.t,source,h.f.c.a,p,amount,()->allowField(p,t),stock);
    }
    public static boolean blocked(DamageSource source){
        var h=IMPACT.get();return h!=null&&h.secondary==source&&!ScopedNuclearProtection.clear(h.f.c.t);
    }
    private static boolean mineLive(Mine m){
        return m!=null&&m.c.m[m.index]==m&&running(m.c)&&m.c.w.getEntity(m.e.getUUID())==m.e&&!m.e.isRemoved()
            &&minePayload(m.e,m.c,m.index)&&room(m.c,m.e.position(),box(m.e.position()),true);
    }
    public static boolean mineHurt(MagicLandmineEntity mine,DamageSource d,BooleanSupplier stock){
        if(!marked(mine))return stock.getAsBoolean();
        var m=MINES.get(mine);
        return mineLive(m)&&d!=null&&d.getEntity()==m.c.a&&stock.getAsBoolean(); // native exact owner's harmless branch only
    }
    public static void mineTick(MagicLandmineEntity e,Runnable stock){
        if(!marked(e)){stock.run();return;}
        var m=MINES.get(e);
        if(!mineLive(m)||TIMER.get()!=null||m.expected<=0||e.getTriggerTimer()!=m.expected){
            if(m!=null)retire(m.c);else e.discard();
            return;
        }
        TIMER.set(m);
        try{
            stock.run();
            if(m.expected==1?(!m.fired||!e.isRemoved()):e.getTriggerTimer()!=m.expected-1)throw new Declined();
            m.expected--;
        }catch(Declined refused){retire(m.c);}
        finally{TIMER.remove();}
    }
    public static void mineTimer(MagicLandmineEntity e,Runnable stock){
        if(!marked(e)){stock.run();return;}
        var m=TIMER.get();
        if(m==null||m.e!=e||m.expected!=1||m.fired||m.entering||e.getTriggerTimer()!=0||!mineLive(m))throw new Declined();
        m.entering=true;stock.run();
        if(m.c.f[m.index]==null||!e.isRemoved())throw new Declined();
        m.fired=true;
    }
    public static void mineTrigger(MagicLandmineEntity e,double x,double y,double z,Runnable stock){
        if(!marked(e)){stock.run();return;}
        var m=TIMER.get();
        if(m==null||m.e!=e||!m.entering||m.fired||m.expected!=1||e.getTriggerTimer()!=0
            ||!e.position().equals(new Vec3(x,y,z))||!mineLive(m))return;
        stock.run();
    }
    public static boolean mineSpawn(MagicLandmineEntity mine,Level w,Entity e,BooleanSupplier stock){
        if(!marked(mine))return stock.getAsBoolean();
        var m=TIMER.get();
        if(m==null||m.e!=mine||!m.entering||m.fired||!mineLive(m)||w!=m.c.w||m.c.f[m.index]!=null
            ||!(e instanceof MagicExplosion p)||p.getAge()!=0||!fieldPayload(p,m.c,m.index))throw new Declined();
        var f=new Field(m.c,p,m.index);m.c.f[m.index]=f;FIELDS.put(p,f);p.getPersistentData().putBoolean(MARK,true);
        if(!stock.getAsBoolean()||m.c.w.getEntity(p.getUUID())!=p||p.isRemoved()||!validField(p))throw new Declined();
        return true;
    }
    private static void retire(Cast c){
        if(c.revoked)return;
        c.revoked=true;RUNS.remove(c.a,c);
        for(var m:c.m)if(m!=null&&MINES.remove(m.e,m)&&!m.e.isRemoved())m.e.discard();
        for(var f:c.f)if(f!=null&&FIELDS.remove(f.e,f)&&!f.e.isRemoved())f.e.discard();
    }
    static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var c=RUNS.get(a);
        if(c==null)return;
        if(c.armed){if(!running(c))retire(c);return;}
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||!b.getHeldSkills().contains(c.held)||w.getGameTime()-c.started>CHANT+5L)retire(c);
    }
    static void leave(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var e=event.getEntity();
        if(e instanceof MagicLandmineEntity m)MINES.remove(m);
        if(e instanceof MagicExplosion p)FIELDS.remove(p);
        for(var c:List.copyOf(RUNS.values()))if(c.w==w&&(c.a==e||c.t==e&&!c.terminal))retire(c);
    }
    static void stopped(ServerStoppedEvent event){
        for(var c:List.copyOf(RUNS.values()))if(c.w.getServer()==event.getServer())retire(c);
    }
}
