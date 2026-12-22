package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.MudHandMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.entity.magic.field.MudHands;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native bind carrier, first paid hold followed by exact native release on its original foe. */
public enum ScopedMudHands implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.aspectual.earth.MudHandMagic";
    public interface SkillHook {}
    public interface BodyHook {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:mud_hand");
    private static final String MARK="tensura_aci_mud_hands",FIELD="FieldID";
    private static final int CHARGE=80,RELEASE=102,NATIVE_LIFE=25;
    private static final double COST=5000D,RAY=20D;
    private static final class Profile{
        static final boolean PIN=VerifiedLanes.pinnedCore()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68)&&StockCastOwnership.pinnedPair();
    }
    private static final class Refused extends RuntimeException {Refused(){super(null,null,false,false);}}
    private enum Step { PRESS,HOLD,RELEASE }
    private static final class Session{
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final ServerLevel w;final long born;final int key;
        final CompoundTag work=new CompoundTag();
        TickingSkill h;WeakReference<MudHands> body;WeakReference<MobEffectInstance> bind;
        Vec3 last;long made=-1;
        int clock=-1;
        boolean revoked,paid,armed,released,slow;
        Session(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=new WeakReference<>(a);this.t=new WeakReference<>(t);this.i=new WeakReference<>(i);
            this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean key(){
            var a=this.a.get();var i=this.i.get();
            if(a==null||i==null)return false;
            var s=TensuraStorages.getAbilityFrom(a);
            return s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean held(){
            var a=this.a.get();var i=this.i.get();var s=a==null?null:SkillAPI.getSkillsFrom(a);
            return s!=null&&h!=null&&i!=null&&s.getHeldSkills().size()==1&&s.getHeldSkills().contains(h)&&h.matches(i.getSkill(),0,key);
        }
        MudHands body(){return body==null?null:body.get();}
        boolean current(){
            var a=this.a.get();var t=this.t.get();var i=this.i.get();
            return !revoked&&a!=null&&t!=null&&i!=null&&a.level()==w&&live(a,t,i,true)&&w.getGameTime()-born<=135L;
        }
        boolean residue(){
            var a=this.a.get();var t=this.t.get();var i=this.i.get();
            return !revoked&&a!=null&&t!=null&&i!=null&&a.level()==w&&live(a,t,i,false)&&w.getGameTime()-born<=230L;
        }
    }
    private static final class Input{
        final Session s;final Step step;final int clock;
        boolean entered,factory,attempted,target,attached,posed,synced,grew;
        Vec3 launch;
        Input(Session s,Step step,int clock){this.s=s;this.step=step;this.clock=clock;}
    }
    private static final ThreadLocal<Input> SCOPE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Session> SESSIONS=new WeakHashMap<>();
    private static final WeakHashMap<MudHands,Session> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Session,Boolean> RESIDUE=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();

    static ScopedMudHands adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedMudHands||Settings.legacyNativeAdapters
            ||!Profile.PIN||!ID.equals(i.getSkillId())||i.getModes()!=1||i.getSkill().getClass()!=MudHandMagic.class
            ||!(i.getSkill() instanceof SkillHook))return null;
        return INPUT;
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean ground(ServerLevel w,AABB box,double y){
        var lo=BlockPos.containing(box.minX,y+.025D,box.minZ);
        var hi=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
        if(lo.getY()<=w.getMinBuildHeight()||hi.getY()>=w.getMaxBuildHeight()||!w.getWorldBorder().isWithinBounds(box)
            ||!w.hasChunksAt(lo,hi))return false;
        for(int x=lo.getX();x<=hi.getX();x++)for(int z=lo.getZ();z<=hi.getZ();z++){
            var floor=new BlockPos(x,lo.getY()-1,z);
            if(!w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP)||!w.getFluidState(floor).isEmpty())return false;
            for(int h=lo.getY();h<=hi.getY();h++)if(!w.getBlockState(new BlockPos(x,h,z)).isAir())return false;
        }
        return true;
    }
    private static boolean initial(Mob t){
        var p=t.position();
        return finite(p)&&t.onGround()&&Math.abs(p.y-Math.rint(p.y))<.03D
            &&ground((ServerLevel)t.level(),t.getBoundingBox().inflate(.20D,0D,.20D),p.y);
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,boolean inChannel){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isSleeping()
            ||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()||t.isInvulnerable()||!t.isPickable()
            ||!a.canAttack(t)||a.isAlliedTo(t)||t.isAlliedTo(a)||inChannel&&a.distanceToSqr(t)<4D||a.distanceToSqr(t)>144D
            ||!a.hasLineOfSight(t)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||inChannel&&i.isMastered(a)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||i.getTag()!=null&&i.getTag().getInt(FIELD)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);var cfg=ConfigRegistry.getConfig(AspectualMagicConfig.class);
        var c=cfg==null?null:cfg.MudHand;var m=(MudHandMagic)i.getSkill();
        return book!=null&&book.getSkill(ID).orElse(null)==i&&c!=null&&c.castTime==CHARGE&&c.magiculeCost==COST
            &&c.range==RAY&&c.bindLevel==10&&c.slowLevel==2&&c.slowDuration==100&&c.maxHold==100
            &&m.getCastingTime(i,a)==CHARGE&&m.getAuraCost(a,i,0)==0D&&m.getMagiculeCost(a,i,0)==COST;
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&!a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getAura())
            &&Double.isFinite(e.getMagicule())&&e.getMagicule()>=COST+Math.max(1D,max*.1D);
    }
    private static net.minecraft.core.Holder<MobEffect> bind(){return TensuraMobEffects.getReference(TensuraMobEffects.MOVEMENT_INTERFERENCE);}
    private static boolean ownerBind(Session s,MobEffectInstance v){
        if(v==null)return true;
        var a=s.a.get();var i=s.i.get();var meta=(TensuraMobEffectInstance)(Object)v;
        var k=meta.tensura$getSourceAbility();
        return s.bind!=null&&s.bind.get()==v&&a!=null&&i!=null&&a.getUUID().equals(meta.tensura$getSource())&&ScopedNightmareHybridStatus.ownsCarrier(v)&&k!=null
            &&k.getSkill()==i.getSkill()&&k.getMode()==0&&v.getAmplifier()==9&&v.getDuration()<=60;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i,true))return false;
        var s=SESSIONS.get(a);
        if(s!=null&&s.i.get()==i&&s.t.get()==t)return s.current()&&(s.paid||funds(a))&&ownerBind(s,t.getEffect(bind()));
        return a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&funds(a)&&initial(t)
            &&!t.hasEffect(bind())&&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        var s=SESSIONS.get(a);
        if(s!=null&&s.paid)return true;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return RELEASE;}
    @Override public double priority(){return 72D;}
    @Override public double range(Mob a,ManasSkillInstance i){return 12D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){
        var s=SESSIONS.get(a);return s!=null&&s.i.get()==i&&s.t.get()==t&&s.paid?0D:COST;
    }
    private static Input scope(LivingEntity a){var x=SCOPE.get();return x!=null&&x.s.a.get()==a?x:null;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(SCOPE.get()!=null||SESSIONS.containsKey(a)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var book=SkillAPI.getSkillsFrom(a);if(book==null||!book.getHeldSkills().isEmpty())return false;
        var s=new Session(a,foe,i,key);var x=new Input(s,Step.PRESS,0);
        if(!s.key())return false;
        SCOPE.set(x);
        try{
            if(!stock.getAsBoolean()||!x.entered||!s.current()||s.work.getInt(FIELD)!=0)return false;
            var held=book.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,key)&&h.getDuration()==0).toList();
            if(held.size()!=1||book.getHeldSkills().size()!=1)return false;
            s.h=held.get(0);SESSIONS.put(a,s);return true;
        }catch(Refused aborted){return false;}finally{SCOPE.remove();}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int clock,BooleanSupplier stock){
        var s=SESSIONS.get(a);
        if(SCOPE.get()!=null||s==null||s.t.get()!=t||s.i.get()!=i||s.key!=key||clock!=s.clock+1||clock>=RELEASE
            ||!s.current()||!s.key()||!s.held()||s.h.getDuration()!=clock||!aim(a,t,i))return false;
        var x=new Input(s,Step.HOLD,clock); SCOPE.set(x);
        try{
            boolean ok=stock.getAsBoolean()&&x.entered&&s.current();
            if(clock==CHARGE){
                var p=s.body();
                ok=ok&&s.paid&&p!=null&&x.attached&&x.posed&&x.synced&&p.getTarget()==t&&s.work.getInt(FIELD)==p.getId();
                s.armed=ok;
            }
            if(clock>CHARGE)ok=ok&&x.grew==(clock%20!=0)&&field(s.body())&&s.body().getLife()==lifeAt(clock);
            if(ok)s.clock=clock;
            return ok;
        }catch(Refused aborted){return false;}finally{SCOPE.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var s=SESSIONS.get(a);var p=s==null?null:s.body();
        if(SCOPE.get()!=null||s==null||s.t.get()!=t||s.i.get()!=i||s.key!=key||s.clock!=RELEASE-1||!s.current()
            ||!s.key()||!s.held()||s.h.getDuration()!=RELEASE||p==null||!field(p)||s.bind==null
            ||p.distanceToSqr(t)>16D)return false;
        var x=new Input(s,Step.RELEASE,RELEASE);SCOPE.set(x);
        try{
            stock.run();
            s.released=x.entered&&s.slow&&s.current();return s.released;
        }catch(Refused aborted){return false;}finally{SCOPE.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var s=SESSIONS.get(a);
        if(s!=null&&(i==null||s.i.get()==i)&&SESSIONS.remove(a,s)){
            if(s.paid)NEXT.put(a,s.w.getGameTime()+100L);
            if(!s.released){revoke(s);var p=s.body();if(p!=null&&!p.isRemoved())p.discard();}
        }
    }
    public static void pressed(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var x=scope(a);if(x==null){stock.run();return;}
        if(x.entered||x.step!=Step.PRESS||x.s.i.get()!=i||x.s.key!=key||m!=0||!x.s.current()||!x.s.key())return;
        x.entered=true;stock.run();
    }
    public static boolean held(ManasSkillInstance i,LivingEntity a,int n,int m,BooleanSupplier stock){
        var x=scope(a);if(x==null)return stock.getAsBoolean();
        if(x.entered||x.step!=Step.HOLD||x.s.i.get()!=i||x.clock!=n||m!=0||!x.s.current()||!x.s.key()||!x.s.held())return false;
        x.entered=true;return stock.getAsBoolean();
    }
    public static void released(ManasSkillInstance i,LivingEntity a,int n,int key,int m,Runnable stock){
        var x=scope(a);if(x==null){stock.run();return;}
        if(x.entered||x.step!=Step.RELEASE||x.s.i.get()!=i||x.clock!=n||x.s.key!=key||m!=0
            ||!x.s.current()||!x.s.key()||!field(x.s.body()))return;
        x.entered=true;stock.run();
    }
    public static boolean scoped(LivingEntity a){return scope(a)!=null;}
    public static CompoundTag state(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var x=SCOPE.get();if(x==null||x.s.i.get()!=i)return stock.get();
        if(!x.entered||!x.s.current())throw new Refused();return x.s.work;
    }
    public static void dirty(ManasSkillInstance i,Runnable stock){
        var x=SCOPE.get();if(x==null||x.s.i.get()!=i)stock.run();
    }
    public static LivingEntity target(LivingEntity a,double range,boolean first,boolean second,Supplier<LivingEntity> stock){
        var x=scope(a);if(x==null)return stock.get();
        if(!x.entered||x.step!=Step.HOLD||x.clock!=CHARGE||x.target||range!=RAY||first||!second||!x.s.current())throw new Refused();
        var t=stock.get();
        if(t!=x.s.t.get()||!(t instanceof Mob foe)||!initial(foe)||foe.hasEffect(bind())||!x.s.current())throw new Refused();
        x.target=true;x.launch=t.position();return t;
    }
    public static boolean factory(LivingEntity a,ManasSkillInstance i,float damage,float size,int life,int beat,MobEffectInstance e,
                                  Vec3 p,int m,double ap,double mp,double apUp,double mpUp,int ticks){
        var x=scope(a);if(x==null)return true;
        var s=x.s;var t=s.t.get();
        if(!x.entered||x.step!=Step.HOLD||ticks!=CHARGE||ticks!=x.clock||!x.target||x.factory||s.i.get()!=i||!s.current()
            ||!s.key()||m!=0||t==null||damage!=0F||size!=t.getBbWidth()/.60F||life!=25||beat!=20||e==null||!e.is(bind())
            ||e.getAmplifier()!=9||e.getDuration()!=60||ap!=0D||mp!=COST||apUp!=0D||mpUp!=0D
            ||!p.equals(x.launch)||!p.equals(t.position())||s.work.getInt(FIELD)!=0)return false;
        x.factory=true;return true;
    }
    public static boolean debit(LivingEntity a,double ap,double mp,boolean start,BooleanSupplier stock){
        var x=scope(a);if(x==null)return stock.getAsBoolean();
        var s=x.s;var actor=s.a.get();
        if(!start||!x.factory||x.attempted||s.paid||ap!=0D||mp!=COST||!s.current()||!s.key()||!funds(actor))return true;
        x.attempted=true;
        var e=TensuraStorages.getExistenceFrom(actor);double before=e.getMagicule(),oldAp=e.getAura();
        if(stock.getAsBoolean())return true;
        s.paid=TensuraStorages.getExistenceFrom(actor)==e&&Double.isFinite(e.getMagicule())&&e.getAura()==oldAp
            &&Math.abs(before-e.getMagicule()-COST)<=1e-6;
        return !s.paid;
    }
    private static boolean payload(MudHands p,Session s){
        var a=s.a.get();var t=s.t.get();var i=s.i.get();var e=p.getMobEffect();var copy=p.getSkill();
        return a!=null&&t!=null&&i!=null&&(Object)p instanceof BodyHook&&p.getClass()==MudHands.class&&p.getOwner()==a
            &&copy!=null&&ID.equals(copy.getSkillId())&&copy.getSkill()==i.getSkill()&&p.getMode()==0&&p.getDamage()==0F
            &&p.getSecondaryDamage()==0F&&p.getBurnTicks()==0&&p.getKnockForce()==0F&&p.getApCost()==0D&&p.getMpCost()==COST
            &&p.getTickEachHit()==20&&p.getSize()==t.getBbWidth()/.60F&&e!=null&&e.is(bind())&&e.getAmplifier()==9&&e.getDuration()==60;
    }
    public static boolean spawn(Level w,Entity p,BooleanSupplier stock){
        var x=SCOPE.get();if(x==null)return stock.getAsBoolean();
        var s=x.s;
        if(!x.factory||!s.paid||s.body()!=null||!(p instanceof MudHands hands)||w!=s.w||!s.current()||!s.key()
            ||!payload(hands,s)||p.getClass()!=MudHands.class||hands.getTarget()!=null||hands.getLife()!=NATIVE_LIFE
            ||!p.position().equals(x.launch)||!initial(s.t.get()))throw new Refused();
        p.getPersistentData().putBoolean(MARK,true);s.body=new WeakReference<>(hands);s.made=w.getGameTime();s.last=p.position();
        BODIES.put(hands,s);
        if(!stock.getAsBoolean()||s.w.getEntity(p.getUUID())!=p||p.isRemoved()||!s.current())throw new Refused();
        return true;
    }
    public static void grow(MudHands p,int by,Runnable stock){
        if(!marked(p)){stock.run();return;}
        var x=SCOPE.get();var s=BODIES.get(p);
        if(s==null||x==null||x.s!=s||x.step!=Step.HOLD||x.clock<=CHARGE||x.clock%20==0
            ||by!=1||x.grew||!s.key()||!field(p)||p.getLife()!=lifeAt(x.clock-1))throw new Refused();
        stock.run();if(p.getLife()!=lifeAt(x.clock)||!s.current())throw new Refused();
        x.grew=true;
    }
    public static void attach(MudHands p,Entity t,Runnable stock){
        var x=SCOPE.get();if(x==null){stock.run();return;}
        var s=x.s;
        if(!x.factory||x.attached||s.body()!=p||t!=s.t.get()||p.getTarget()!=null||!s.current()||!s.key()
            ||!p.position().equals(x.launch)||!t.position().equals(x.launch)||!sweep(p,t.position()))throw new Refused();
        stock.run();x.attached=p.getTarget()==t;
    }
    public static void initialPose(LivingEntity t,Vec3 p,Runnable stock){
        var x=SCOPE.get();if(x==null){stock.run();return;}
        var s=x.s;var body=s.body();
        if(!x.attached||x.posed||t!=s.t.get()||body==null||!s.current()||!s.key()
            ||!p.equals(x.launch)||!p.equals(t.position())||!p.equals(body.position())||!sweep(body,p))throw new Refused();
        stock.run();x.posed=t.position().equals(p);
    }
    public static void sync(LivingEntity t,boolean v,Runnable stock){
        var x=SCOPE.get();if(x==null){stock.run();return;}
        if(t!=x.s.t.get()||!x.posed||x.synced||!v||!x.s.current())throw new Refused();
        stock.run();x.synced=t.hurtMarked;
    }
    public static boolean marked(Entity p){
        return p instanceof MudHands&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(MARK);
    }
    private static boolean sweep(MudHands p,Vec3 destination){
        if(!(p.level() instanceof ServerLevel w)||!finite(destination)||!finite(p.position())
            ||p.position().distanceToSqr(destination)>6.25D||Math.abs(destination.y-p.getY())>.035D)return false;
        var b=p.getBoundingBox().inflate(.04D,0D,.04D);
        return ground(w,b.minmax(b.move(destination.subtract(p.position()))),destination.y);
    }
    private static int lifeAt(int clock){
        return NATIVE_LIFE+Math.max(0,clock-CHARGE)-Math.max(0,clock/20-CHARGE/20);
    }
    private static boolean field(MudHands p){
        if(p==null)return false;
        var s=BODIES.get(p);var t=s==null?null:s.t.get();if(t==null||!s.armed||!s.current()||p.isRemoved()||!payload(p,s))return false;
        return s.body()==p&&p.getTarget()==t&&p.level()==s.w&&s.w.getEntity(p.getUUID())==p&&s.made>=0
            &&s.w.getGameTime()-s.made<=48L&&p.getLife()>=NATIVE_LIFE&&p.getLife()<=lifeAt(RELEASE-1)&&p.getAge()<=p.getLife()
            &&(s.released||s.held())&&s.work.getInt(FIELD)==p.getId()&&p.position().equals(s.last)&&initial(t)&&sweep(p,t.position());
    }
    public static boolean tick(MudHands p){return !marked(p)||field(p);}
    public static void follow(MudHands p,Vec3 point,Runnable stock){
        if(!marked(p)){stock.run();return;}
        var s=BODIES.get(p);if(s==null||!field(p)||!point.equals(s.t.get().position())||!sweep(p,point)){p.discard();return;}
        stock.run();s.last=point;
        if(!p.position().equals(point))p.discard();
    }
    public static boolean contact(Entity p,LivingEntity t){
        if(!marked(p))return true;
        var m=(MudHands)p;var s=BODIES.get(m);
        return s!=null&&s.t.get()==t&&field(m)&&m.getBoundingBox().intersects(t.getBoundingBox())&&ownerBind(s,t.getEffect(bind()));
    }
    public static boolean install(Entity p,LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int mode,BooleanSupplier stock){
        if(!marked(p))return stock.getAsBoolean();
        var s=BODIES.get((MudHands)p);var i=s==null?null:s.i.get();
        if(i==null||a!=s.a.get()||k!=i.getSkill()||mode!=0||!contact(p,t)||!e.is(bind())||e.getAmplifier()!=9||e.getDuration()!=60)return false;
        var before=t.getEffect(bind());RESIDUE.put(s,Boolean.TRUE);
        boolean ok=ScopedNightmareHybridStatus.mudBind(s,s.a.get(),t,k,e,s::residue,()->field((MudHands)p)&&stock.getAsBoolean());
        var after=t.getEffect(bind());
        if(ok&&after!=null&&(before==null?after==e:after==before)&&ScopedNightmareHybridStatus.ownsCarrier(after))
            s.bind=new WeakReference<>(after);
        return ok;
    }
    public static boolean slow(LivingEntity t,MobEffectInstance e,Entity a,BooleanSupplier stock){
        if(!(a instanceof LivingEntity actor))return stock.getAsBoolean();
        var x=scope(actor);if(x==null)return stock.getAsBoolean();
        var s=x.s;var p=s.body();
        if(!x.entered||x.step!=Step.RELEASE||s.slow||t!=s.t.get()||!s.key()||!field(p)||p.distanceToSqr(t)>16D
            ||!e.is(MobEffects.MOVEMENT_SLOWDOWN)||e.getAmplifier()!=1||e.getDuration()!=100||t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))return false;
        RESIDUE.put(s,Boolean.TRUE);
        return s.slow=ScopedNightmareHybridStatus.mudSlow(s,t,e,s::residue,stock)
            &&t.getEffect(MobEffects.MOVEMENT_SLOWDOWN)==e&&ScopedNightmareHybridStatus.ownsCarrier(e);
    }
    private static void revoke(Session s){
        if(s==null||s.revoked)return;
        s.revoked=true;RESIDUE.remove(s);ScopedNightmareHybridStatus.revoke(s);
    }
    private static java.util.Set<Session> tracked(){
        var all=new java.util.HashSet<Session>();
        all.addAll(SESSIONS.values());all.addAll(BODIES.values());all.addAll(RESIDUE.keySet());return all;
    }
    static void targetChanged(LivingChangeTargetEvent ev){
        if(ev.isCanceled()||!(ev.getEntity() instanceof Mob))return;
        for(var s:tracked())if(s!=null&&(ev.getEntity()==s.a.get()&&ev.getNewAboutToBeSetTarget()!=s.t.get()
            ||ev.getEntity()==s.t.get()&&ev.getNewAboutToBeSetTarget()!=s.a.get()))revoke(s);
    }
    static void leave(EntityLeaveLevelEvent ev){
        var x=ev.getEntity();
        if(x instanceof MudHands p){
            var s=BODIES.remove(p);if(s!=null&&(!s.released||p.getAge()<p.getLife()))revoke(s);
            return;
        }
        if(!(x instanceof Mob a))return;
        for(var s:tracked())if(s!=null&&(x==s.a.get()||x==s.t.get()))revoke(s);
        var s=SESSIONS.get(a);if(s!=null)finish(a,s.i.get());
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        ScopedNightmareHybridStatus.dropIf(owner->owner instanceof Session);
        SESSIONS.clear();BODIES.clear();RESIDUE.clear();NEXT.clear();
    }
}
