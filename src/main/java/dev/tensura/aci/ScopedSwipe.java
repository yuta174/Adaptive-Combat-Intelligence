package dev.tensura.aci;

import dev.architectury.event.EventResult;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.player.WarpPoint.TransmissionType;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native Swipe's complete no-bystander, normal forced-warp branch. A sample is never removed or substituted. */
public final class ScopedSwipe implements AciApi.Adapter {
    public interface Woven {}
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.spiritual.space.SwipeMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:swipe");
    static final ScopedSwipe INPUT=new ScopedSwipe();
    private static final int CHANT=60, CD=5, LIMIT=16;
    private static final float DAMAGE=200F;
    private static final double MP=50000D, REACH=15D;
    private static final Map<Mob,Frame> HOLDS=new WeakHashMap<>();
    private static final ThreadLocal<Frame> PREPARING=new ThreadLocal<>(),ACTIVE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private record Sample(AABB box,boolean hits){}
    private record Plan(Vec3 actorPos,Vec3 eye,Vec3 look,Vec3 initial,Vec3 landing,AABB projected,List<Sample> path){}
    private static final class Profile {
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;final long start;
        TickingSkill held;AbilitySlot slot;Plan plan;
        int tick=-1,index,phase;
        boolean pressEntered,pressPicked,releaseEntered,entered,attempted,paid,cooled,veto;
        DamageSource source;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
            preset=TensuraStorages.getAbilityFrom(a).getActivePreset();
        }
    }
    private ScopedSwipe(){}
    static ScopedSwipe adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSwipe&&!Settings.legacyNativeAdapters
            &&Profile.OK&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Woven
            &&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean pinned(Mob a,ManasSkillInstance i){
        var x=ConfigRegistry.getConfig(SpiritualMagicConfig.class);var c=x==null?null:x.Swipe;
        var spell=(Magic)i.getSkill();
        return c!=null&&c.castTime==CHANT&&c.castTimeMastered==CHANT&&c.magiculeCost==MP
            &&c.range==REACH&&c.rangeMastered==20D&&c.damage==DAMAGE&&c.damageMastered==300F
            &&c.cooldown==CD&&c.cooldownMastered==3&&spell.getCastingTime(i,a)==CHANT
            &&spell.getMagiculeCost(a,i,0)==MP&&spell.getAuraCost(a,i,0)==0D;
    }
    private static boolean interest(Mob a,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(a);
        return adapter(i)!=null&&b!=null&&b.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()
            &&!i.shouldRemove()&&!i.isToggled()&&!i.isMastered(a)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D
            &&i.canInteractSkill(a)&&pinned(a,i);
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        return a.getClass()==OrcLordEntity.class&&t.getClass()==Warden.class
            &&a.level() instanceof ServerLevel w&&t.level()==w&&w.getServer().isSameThread()
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&ScopedNightmareSlotReactions.ordinary(a,t)
            &&Combat.ordinaryMovementMob(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&!a.hasInfiniteMaterials()&&!t.hasInfiniteMaterials()
            &&a.getPose()==Pose.STANDING&&t.getPose()==Pose.STANDING&&!a.isBaby()&&!t.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.isOnFire()&&!t.isOnFire()
            &&!SkillUtils.shouldCancelTeleportation(a)&&!SkillUtils.shouldCancelTeleportation(t)
            &&!t.getType().is(TensuraEntityTags.NO_FORCED_WARP)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null&&interest(a,i);
    }
    private static boolean funds(Mob a,ManasSkillInstance i){
        var s=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        double inc=a.getAttributeValue(TensuraAttributes.ABILITY_MASTERY_GAIN);
        return s!=null&&Double.isFinite(s.getMagicule())&&Double.isFinite(s.getAura())&&Double.isFinite(max)&&max>0
            &&inc>0D&&inc<=10D&&i.getMastery()+inc<i.getMaxMastery()&&s.getMagicule()>=MP+Math.max(1D,.1D*max)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i)||!a.onGround()||!t.onGround()||!funds(a,i))return false;
        double d=a.distanceToSqr(t);
        return d>=6.25D&&d<=144D&&t.getHealth()>400F&&t.getMaxHealth()==500F;
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    @Override public double range(Mob a,ManasSkillInstance i){return 12D;}
    @Override public double priority(){return 79;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}

    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        return orient(a,t);
    }
    private static boolean orient(Mob a,LivingEntity t){
        // Provider starts at our eyes but forms its end from our feet: correct that drop using the genuine look vector.
        Vec3 flat=t.position().subtract(a.position()).multiply(1D,0D,1D).normalize();
        double y=(a.getEyeY()-a.getY()+.08D)/REACH;
        if(flat.lengthSqr()<.99D||y<=0D||y>=.5D)return false;
        Vec3 p=flat.scale(Math.sqrt(1D-y*y)).add(0D,y,0D);
        a.lookAt(Anchor.EYES,a.getEyePosition().add(p.scale(REACH)));a.setYHeadRot(a.getYRot());
        return true;
    }

    static boolean press(Mob a,LivingEntity original,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||PREPARING.get()!=null||HOLDS.size()>=LIMIT||HOLDS.containsKey(a)||original!=a.getTarget()||!(original instanceof Mob t)
            ||!candidate(a,i)||TensuraStorages.getAbilityFrom(a)==null)return false;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||!b.getHeldSkills().isEmpty())return false;
        var f=new Frame(a,t,i,key);
        f.slot=selected(f);
        if(f.slot==null)return false;
        PREPARING.set(f);
        try{
            if(!stock.getAsBoolean()||!f.pressEntered||!f.pressPicked||selected(f)!=f.slot||!live(a,t,i))return false;
            var captured=b.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,key)).toList();
            if(captured.size()!=1)return false;
            f.held=captured.getFirst();HOLDS.put(a,f);
            return true;
        }finally{PREPARING.remove();}
    }
    private static AbilitySlot selected(Frame f){
        var x=TensuraStorages.getAbilityFrom(f.a);
        if(x==null||x.getActivePreset()!=f.preset)return null;
        var slots=x.getAbilitySlots(f.preset);
        return f.key>=0&&f.key<slots.size()&&x.isAbilityInActivePreset(f.key,f.i.getSkill(),0)?slots.get(f.key):null;
    }
    static void finish(Mob a){HOLDS.remove(a);}
    static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=HOLDS.get(a);
        if(f==null)return;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||f.w!=w||w.getGameTime()-f.start>CHANT+5L||!b.getHeldSkills().contains(f.held))finish(a);
    }
    static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
            HOLDS.values().removeIf(f->f.w==w&&(f.a==event.getEntity()||f.t==event.getEntity()));
    }
    static void stopped(ServerStoppedEvent event){HOLDS.values().removeIf(f->f.w.getServer()==event.getServer());}
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill held,int key,int n,
                        BooleanSupplier stock,Runnable release){
        var f=HOLDS.get(a);
        if(f==null||ACTIVE.get()!=null||f.i!=i||f.t!=t||f.held!=held||key!=f.key||n!=f.tick+1||n>CHANT
            ||f.w.getGameTime()-f.start>CHANT+5L||!live(f.a,f.t,i)||!funds(a,i))return false;
        f.tick=n;f.slot=selected(f);
        if(f.slot==null||!stock.getAsBoolean())return false; // Preserve native blocked/held attributes/visual rules.
        if(n<CHANT)return true;
        if(!a.onGround()||!t.onGround()||t.getHealth()<=400F||!orient(a,t))return false;
        f.plan=plan(f);
        if(f.plan==null)return false;
        ACTIVE.set(f);
        try{release.run();return false;}
        catch(Declined refused){return false;}
        finally{ACTIVE.remove();finish(a);}
    }

    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean plain(AABB b,ServerLevel w){
        if(!loaded(w,b)||w.containsAnyLiquid(b)||b.getXsize()>18D||b.getYsize()>4D||b.getZsize()>18D)return false;
        for(int x=Mth.floor(b.minX+1.e-6D);x<=Mth.floor(b.maxX-1.e-6D);x++)
            for(int y=Mth.floor(b.minY+1.e-6D);y<=Mth.floor(b.maxY-1.e-6D);y++)
                for(int z=Mth.floor(b.minZ+1.e-6D);z<=Mth.floor(b.maxZ-1.e-6D);z++)
                    if(!w.getBlockState(new BlockPos(x,y,z)).isAir())return false;
        return true;
    }
    private static boolean stoneFloor(AABB b,ServerLevel w){
        int y=Mth.floor(b.minY-.15D);
        if(!loaded(w,new AABB(b.minX,y,b.minZ,b.maxX,y+1,b.maxZ)))return false;
        for(int x=Mth.floor(b.minX+1.e-6D);x<=Mth.floor(b.maxX-1.e-6D);x++)
            for(int z=Mth.floor(b.minZ+1.e-6D);z<=Mth.floor(b.maxZ-1.e-6D);z++){
                var s=w.getBlockState(new BlockPos(x,y,z));
                if(!s.is(Blocks.STONE)&&!s.is(Blocks.STONE_BRICKS)&&!s.is(Blocks.DEEPSLATE)&&!s.is(Blocks.COBBLESTONE)
                    &&!s.is(Blocks.DEEPSLATE_BRICKS))return false;
            }
        return b.minY-y-1D>=-1.e-6D&&b.minY-y-1D<=.145D;
    }
    private static boolean exclusivity(Frame f,AABB b){
        return loaded(f.w,b)&&f.w.getEntitiesOfClass(LivingEntity.class,b,e->e!=f.a&&e!=f.t).isEmpty();
    }
    private static boolean landing(Frame f,Vec3 to){
        if(!finite(to)||!finite(f.t.position()))return false;
        AABB destination=f.t.getBoundingBox().move(to.subtract(f.t.position()));
        AABB sweep=destination.minmax(f.t.getBoundingBox());
        return plain(sweep,f.w)&&stoneFloor(destination,f.w)&&!destination.intersects(f.a.getBoundingBox())
            &&f.w.noCollision(f.t,destination)&&exclusivity(f,sweep.inflate(.1D))
            &&f.w.getEntities(f.t,destination.inflate(.05D),e->e!=f.a&&e!=f.t).isEmpty();
    }
    private static Plan plan(Frame f){
        var a=f.a;var t=f.t;var w=f.w;
        if(!candidate(a,f.i)||selected(f)!=f.slot)return null;
        Vec3 p=a.position(),eye=a.getEyePosition(),look=a.getLookAngle();
        Vec3 end=p.add(look.scale(REACH)),line=end.subtract(eye),unit=line.normalize(),to=p.add(unit.scale(2D));
        if(!finite(p)||!finite(eye)||!finite(look)||!finite(to)||unit.y<0D||unit.y>.04D
            ||!landing(f,to)||!stoneFloor(t.getBoundingBox(),w)||!stoneFloor(a.getBoundingBox(),w))return null;
        AABB beam=new AABB(eye,end).inflate(2D);
        if(!exclusivity(f,beam)||w.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()!=HitResult.Type.MISS)
            return null;
        Vec3 before=t.position();
        AABB front=t.getBoundingBox(),projected=front.move(to.subtract(before));
        List<Sample> path=new ArrayList<>();
        boolean moved=false;
        for(int n=1;n<Mth.floor(line.length());n++){
            var box=new AABB(ObjectSelectionHelper.getBlockPos(eye.add(unit.scale(n)))).inflate(.5D);
            boolean hit=(moved?projected:front).intersects(box);
            path.add(new Sample(box,hit));
            if(hit)moved=true;
        }
        return moved?new Plan(p,eye,look,before,to,projected,List.copyOf(path)):null;
    }
    private static boolean attested(Frame f,boolean moved){
        var p=f.plan;
        return p!=null&&ACTIVE.get()==f&&selected(f)==f.slot&&live(f.a,f.t,f.i)
            &&f.a.position().equals(p.actorPos())&&f.a.getEyePosition().equals(p.eye())&&f.a.getLookAngle().equals(p.look())
            &&f.t.position().closerThan(moved?p.landing():p.initial(),1.e-7D)&&landing(f,p.landing());
    }
    public static boolean pressDispatch(ManasSkillInstance requested,LivingEntity caster,int key,int mode,BooleanSupplier stock){
        var f=PREPARING.get();
        if(f==null||f.i!=requested||f.a!=caster)return stock.getAsBoolean();
        if(f.pressEntered||key!=f.key||mode!=0||selected(f)!=f.slot||!live(f.a,f.t,f.i))return false;
        f.pressEntered=true;return stock.getAsBoolean();
    }
    public static Object pressSelection(ManasSkillInstance requested,LivingEntity caster,Object returned){
        var f=PREPARING.get();
        if(f==null||f.i!=requested||f.a!=caster)return returned;
        if(!f.pressEntered||f.pressPicked||returned!=f.i||selected(f)!=f.slot||!candidate(f.a,f.i))return null;
        f.pressPicked=true;return returned;
    }
    public static void releaseDispatch(ManasSkillInstance requested,LivingEntity caster,int key,int mode,boolean skip,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=requested||f.a!=caster){stock.run();return;}
        if(f.releaseEntered||key!=f.key||mode!=0||!skip||!attested(f,false))return;
        f.releaseEntered=true;stock.run();
    }
    public static Object releaseSelection(ManasSkillInstance requested,LivingEntity caster,Object returned){
        var f=ACTIVE.get();
        if(f==null||f.i!=requested||f.a!=caster)return returned;
        return f.releaseEntered&&returned==f.i&&attested(f,false)?returned:null;
    }
    public static boolean afterNativeReleaseRedirect(ManasSkillInstance current,LivingEntity a,int n,int key,int mode){
        var f=ACTIVE.get();
        return f==null||f.a!=a||stillDispatch(f.i,current,a,n,key,mode);
    }
    private static boolean stillDispatch(ManasSkillInstance requested,ManasSkillInstance current,LivingEntity a,int n,int key,int mode){
        var f=ACTIVE.get();
        return f==null||f.i!=requested||f.a!=a
            ||f.releaseEntered&&current==f.i&&n==CHANT&&key==f.key&&mode==0&&!f.entered&&attested(f,false);
    }
    public static boolean releaseCleanup(ManasSkillInstance requested,ManasSkillInstance current,LivingEntity a,int mode){
        var f=ACTIVE.get();
        return f==null||f.i!=requested||f.a!=a||current==f.i&&mode==0;
    }
    public static void release(ManasSkillInstance i,LivingEntity a,int n,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i){stock.run();return;}
        if(f.entered||n!=CHANT||key!=f.key||mode!=0||!attested(f,false))return;
        f.entered=true;
        try{
            stock.run();
            if(f.paid&&f.cooled&&!f.veto&&(f.phase!=0||f.index!=f.plan.path().size()))throw new Declined();
        }catch(Declined refused){/* Return to stock SkillStorage so the original casting attributes are cleaned up. */}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(!f.entered||f.attempted||mode!=0||!attested(f,false)||!funds(f.a,i)||!f.plan.equals(plan(f)))throw new Declined();
        f.attempted=true;
        var s=TensuraStorages.getExistenceFrom(a);double before=s.getMagicule(),ap=s.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==s&&Double.isFinite(s.getMagicule())
            &&Math.abs(before-s.getMagicule()-MP)<1.e-6D&&s.getAura()==ap&&attested(f,false);
        return !f.paid;
    }
    public static void cooldown(ManasSkillInstance i,int mode,int value,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i){stock.run();return;}
        if(!f.paid||f.cooled||mode!=0||value!=CD||!attested(f,false))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(0)==value;
        if(!f.cooled)throw new Declined();
    }
    public static List<LivingEntity> roster(Level w,Class<?> kind,AABB box,ManasSkillInstance i,LivingEntity a,Supplier<List<LivingEntity>> stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.a!=a)return stock.get();
        if(f.veto||!f.paid||!f.cooled||f.phase!=0||f.index>=f.plan.path().size()||w!=f.w||kind!=LivingEntity.class
            ||!attested(f,f.source!=null))throw new Declined();
        Sample sample=f.plan.path().get(f.index++);
        if(!sample.box().equals(box)||!loaded(f.w,box))throw new Declined();
        var result=stock.get();
        if(sample.hits()?(result.size()!=1||result.getFirst()!=f.t):!result.isEmpty())throw new Declined();
        if(sample.hits())f.phase=1;
        return result;
    }
    public static EventResult transmission(Entity moving,Entity source,Changeable<Vec3> point,TransmissionType type,
                                           ManasSkillInstance i,LivingEntity a,Supplier<EventResult> stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.a!=a)return stock.get();
        if(f.phase!=1||moving!=f.t||source!=f.a||type!=TransmissionType.ABILITY||!f.plan.landing().equals(point.get())
            ||!attested(f,f.source!=null))throw new Declined(); // Never permit either native self-teleport fallback.
        var result=stock.get();
        if(result.isFalse()){f.veto=true;return result;}
        if(!f.plan.landing().equals(point.get())||!attested(f,f.source!=null)){
            f.veto=true;return EventResult.interruptFalse();
        }
        f.phase=2;return result;
    }
    public static void unride(LivingEntity receiver,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();
        if(f!=null&&f.i==i&&f.a==a&&(receiver!=f.t||f.phase!=2||!attested(f,f.source!=null)))throw new Declined();
        stock.run();
    }
    public static void move(LivingEntity receiver,double x,double y,double z,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.a!=a){stock.run();return;}
        if(receiver!=f.t||f.phase!=2||!f.plan.landing().equals(new Vec3(x,y,z))||!attested(f,f.source!=null))throw new Declined();
        stock.run();
        if(!attested(f,true))throw new Declined();
        f.phase=3;
    }
    public static void impulse(LivingEntity receiver,boolean value,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.a!=a){stock.run();return;}
        if(receiver!=f.t||!value||f.phase!=3||!attested(f,true))throw new Declined();
        stock.run();f.phase=4;
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||f.i!=i||f.a!=a)return stock.getAsBoolean();
        if(f.phase!=4||t!=f.t||d==null||d==f.source||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(TensuraDamageTypes.SPACE_ELEMENTAL)
            ||!(d instanceof TensuraDamageSource meta)||meta.tensura$getAbilityInstance()!=i||meta.tensura$getAbilityMode()!=0
            ||amount!=DAMAGE||!attested(f,true))throw new Declined();
        f.source=d;
        try{return ScopedNativePegasusContactFrame.external(t,d,a,amount,()->attested(f,true),stock);}
        finally{f.phase=0;}
    }
}
