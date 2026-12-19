package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.entity.magic.lightning.TensuraLightningBolt;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.ThunderSphereProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Selected mode-0 moving orb aura. No direct collision or block-generated bolt. */
public enum ScopedThunderOrb implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.aspectual.lightning.ThunderOrbMagic";
    static final ResourceLocation ID=ResourceLocation.parse("tensura:thunder_orb");
    static final int TIME=120, COOLDOWN=5;
    static final double COST=20000D;
    static final float RADIUS=5F, PRIMARY=40F, SECONDARY=80F;
    private static final Map<Mob,Cast> ACTIVE=new IdentityHashMap<>();
    private static final Map<ThunderSphereProjectile,Cast> BODIES=new IdentityHashMap<>();
    private static final Set<Entity> MARKS=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final ThreadLocal<Cast> FRAME=new ThreadLocal<>();
    private static final ThreadLocal<ThunderSphereProjectile> ROSTER=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    public interface WovenSkill {}
    public interface WovenBody {}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    static final class Cast {
        final Mob actor,foe;
        final ManasSkillInstance skill;
        final ServerLevel world;
        final int key;
        final long started;
        ThunderSphereProjectile body;
        TensuraLightningBolt bolt;
        long launched;
        int held=-1;
        boolean press,sawHold,releasing,entered,debit,paid,armed,done,childUsed,revoked;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key){
            actor=a;foe=t;skill=i;world=(ServerLevel)a.level();this.key=key;started=world.getGameTime();
        }
        boolean slot(){
            var nativeSlots=TensuraStorages.getAbilityFrom(actor);
            return nativeSlots!=null&&nativeSlots.isAbilityInActivePreset(key,skill.getSkill(),0);
        }
        boolean anchored(boolean casting){
            return !revoked&&ACTIVE.get(actor)==this&&live(actor,foe,skill,casting)&&(!casting||slot());
        }
        boolean metadata(ThunderSphereProjectile p){
            var s=p.getSkill();
            return p.getClass()==ThunderSphereProjectile.class&&p instanceof WovenBody&&p.level()==world&&p.getOwner()==actor
                &&s!=null&&s.getSkill()==skill.getSkill()&&ID.equals(s.getSkillId())&&p.getMode()==0
                &&p.getMpCost()==COST&&p.getApCost()==0D&&p.getSpeed()==.75F&&p.getLookDistance()==20F&&p.getElement()==Element.WIND
                &&Float.isFinite(p.getSize())&&p.getSize()>0F&&p.getSize()<=1.11F
                &&p.getMagicCircle()==null&&p.getBurnTicks()==0&&p.getMobEffect()==null&&p.getEffectRange()==0F
                &&box(world,p.getBoundingBox().inflate(7D));
        }
        boolean prepared(){
            var n=skill.getTag();var b=body;
            return b!=null&&BODIES.get(b)==this&&!b.isRemoved()&&world.getEntity(b.getUUID())==b
                &&n!=null&&n.getInt("SphereID")==b.getId()&&b.noPhysics&&b.getDelayTick()>0
                &&b.getStrikeRadius()==0F&&b.getDamage()==0F&&b.getSecondaryDamage()==0F&&metadata(b);
        }
    }
    static ScopedThunderOrb adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedThunderOrb
            &&i!=null&&i.getSkill() instanceof WovenSkill&&i.getModes()==1&&ID.equals(i.getSkillId())
            &&TYPE.equals(i.getSkill().getClass().getName())&&OfflinePackProjectileProfile.matches()
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()?INPUT:null;
    }
    private static boolean box(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean tune(Mob a,ManasSkillInstance i,boolean casting){
        var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).ThunderOrb;
        return c!=null&&c.castTime==TIME&&c.cooldown==COOLDOWN&&c.magiculeCost==COST&&c.strikeRadius==RADIUS
            &&c.strikeInterval==10&&c.lightningDamage==PRIMARY&&c.magicDamage==SECONDARY
            &&i.getSkill() instanceof Magic m&&(!casting||!m.isCastingBlocked(i,a)&&m.getCastingTime(i,a)==TIME)
            &&m.getMagiculeCost(a,i,0)==COST&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,boolean casting){
        if(a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class||adapter(i)!=INPUT
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()||t.isVehicle()||t.isPassenger()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>18D*18D||(casting&&a.distanceToSqr(t)<25D)||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||TensuraGameRules.canSkillGrief(w)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||i.getMastery()+8>=i.getMaxMastery()
            ||!i.canInteractSkill(a)||!tune(a,i,casting))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&box(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(8D));
    }
    private static boolean reserve(Mob a){
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var e=TensuraStorages.getExistenceFrom(a);
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&e.getMagicule()>=COST+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i,true)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!reserve(a))return false;
        var q=ACTIVE.get(a);if(q!=null)return q.skill==i&&q.foe==t&&!q.revoked&&!q.armed;
        var tag=i.getTag();
        return ACTIVE.size()<24&&(tag==null||tag.getInt("SphereID")==0&&tag.getInt("MagicCircleID")==0)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    static boolean busy(Mob a){var q=ACTIVE.get(a);return q!=null&&q.armed&&!q.revoked;}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());return true;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return TIME;}
    public double range(Mob a,ManasSkillInstance i){return 18D;}
    public double priority(){return 67D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(FRAME.get()!=null||ACTIVE.containsKey(a)||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var q=new Cast(a,foe,i,key);ACTIVE.put(a,q);NEXT.put(a,q.started+180);
        if(!q.anchored(true)){retire(q);return false;}
        boolean ok=false;FRAME.set(q);
        try{ok=stock.getAsBoolean()&&q.press&&q.anchored(true)&&q.prepared();return ok;}
        catch(Denied|Combat.InputDeclined ignored){return false;}
        finally{FRAME.remove();if(!ok)retire(q);}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock,Runnable release){
        var q=ACTIVE.get(a);
        if(FRAME.get()!=null||q==null||q.armed||q.skill!=i||q.foe!=t||key!=q.key||tick!=q.held+1||tick>TIME
            ||!q.anchored(true)||!q.prepared()||!candidate(a,i))return false;
        q.held=tick;q.sawHold=false;FRAME.set(q);boolean keep=false;
        try{
            if(tick<TIME){keep=stock.getAsBoolean()&&q.sawHold&&q.anchored(true)&&q.prepared();return keep;}
            q.releasing=true;release.run();
            var b=q.body;var tag=i.getTag();
            if(q.entered&&q.paid&&q.anchored(true)&&b!=null&&q.metadata(b)&&q.world.getEntity(b.getUUID())==b
                &&!b.isRemoved()&&!b.noPhysics&&b.getAge()==0&&b.getDelayTick()==5&&tag!=null&&tag.getInt("SphereID")==0
                &&b.getStrikeInterval()==10&&b.getStrikeRadius()==RADIUS&&b.getDamage()==PRIMARY&&b.getSecondaryDamage()==SECONDARY
                &&i.getCoolDown(0)==COOLDOWN){q.launched=q.world.getGameTime();q.armed=true;}
            return false;
        }catch(Denied|Combat.InputDeclined ignored){return false;}
        finally{FRAME.remove();if(!keep&&!q.armed)retire(q);}
    }
    public static void input(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean release){
        var q=FRAME.get();if(q!=null&&q.actor==a&&(q.skill!=i||key!=q.key||mode!=0||q.releasing!=release))throw new Denied();
    }
    public static void phase(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,int phase){
        var q=FRAME.get();
        if(q==null||q.actor!=a){if(a instanceof Mob mob){var old=ACTIVE.get(mob);if(old!=null)retire(old);}return;}
        if(!q.anchored(true)||i!=q.skill||mode!=0||phase!=1&&key!=q.key)throw new Denied();
        if(phase==0){
            var n=i.getTag();
            if(q.press||q.held!=-1||n!=null&&(n.getInt("SphereID")!=0||n.getInt("MagicCircleID")!=0))throw new Denied();
            q.press=true;
        }else if(phase==1){
            if(q.sawHold||q.releasing||tick!=q.held||tick>=TIME||!q.prepared())throw new Denied();q.sawHold=true;
        }else{
            if(!q.releasing||q.entered||tick!=TIME||!q.prepared())throw new Denied();q.entered=true;
        }
    }
    public static boolean ownerFallback(Entity e,boolean noPhysics){
        var q=FRAME.get();
        if(!noPhysics||q==null||!q.press||q.held!=-1||q.body!=null||!(e instanceof ThunderSphereProjectile p)
            ||p.getOwner()!=q.actor||p.level()!=q.world||q.world.getEntity(p.getUUID())!=null||!q.anchored(true))return noPhysics;
        return false;
    }
    public static boolean sphere(Level world,Entity e,LivingEntity actor,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var q=FRAME.get();if(q==null||q.actor!=actor)return stock.getAsBoolean();
        if(q.held!=-1||q.body!=null||!q.press||world!=q.world||q.skill!=i||key!=q.key||mode!=0||!q.anchored(true)
            ||!(e instanceof ThunderSphereProjectile p)||!q.metadata(p)||!p.noPhysics||p.getDelayTick()!=10||p.getStrikeRadius()!=0F
            ||p.getDamage()!=0F||p.getSecondaryDamage()!=0F||p.position().distanceToSqr(q.actor.position())>9D)throw new Denied();
        q.body=p;MARKS.add(p);BODIES.put(p,q);
        if(!stock.getAsBoolean()||p.isRemoved()||q.world.getEntity(p.getUUID())!=p||!q.anchored(true))throw new Denied();
        return true;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var q=FRAME.get();if(q==null||q.actor!=a)return stock.getAsBoolean();
        if(!q.releasing||!q.entered||q.debit||q.skill!=i||mode!=0||!q.anchored(true)||!q.prepared()||!reserve(q.actor))return true;
        q.debit=true;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        q.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x
            &&Math.abs(mp-x.getMagicule()-COST)<1.e-5&&ap==x.getAura();
        return !q.paid||!q.anchored(true);
    }
    public static boolean marked(Entity e){return e instanceof ThunderSphereProjectile&&MARKS.contains(e);}
    private static boolean flying(Cast q,ThunderSphereProjectile p,boolean validStrike){
        if(q==null||q.body!=p||q.done||!q.armed||!q.anchored(false)||!q.metadata(p)||p.isRemoved()
            ||q.world.getEntity(p.getUUID())!=p||p.noPhysics||(validStrike&&p.getDelayTick()>0)
            ||p.getStrikeInterval()!=10||p.getStrikeRadius()!=RADIUS||p.getDamage()!=PRIMARY||p.getSecondaryDamage()!=SECONDARY
            ||q.world.getGameTime()-q.launched<0||q.world.getGameTime()-q.launched>=30
            ||q.world.getNearestPlayer(p,40)!=null||p.isInLiquid())return false;
        var v=p.getDeltaMovement();
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=4D&&box(q.world,p.getBoundingBox().expandTowards(v).inflate(7D));
    }
    private static boolean line(Cast q,Vec3 from){
        var to=q.foe.getBoundingBox().getCenter();var b=new AABB(from,to).inflate(1D);
        return box(q.world,b)&&q.world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,q.actor)).getType()==HitResult.Type.MISS;
    }
    public static boolean overlap(Entity parent,Entity target){
        if(!marked(parent))return true;
        if(!(parent instanceof ThunderSphereProjectile p)||ROSTER.get()!=p)return false;
        var q=BODIES.get(p);
        return flying(q,p,true)&&target==q.foe&&!q.childUsed&&line(q,p.position());
    }
    public static <T extends LivingEntity> List<T> roster(ThunderSphereProjectile p,Level world,Class<T> type,
          AABB bounds,Predicate<? super T> check,Function<Predicate<? super T>,List<T>> stock){
        if(!marked(p))return stock.apply(check);
        var q=BODIES.get(p);
        if(ROSTER.get()!=null||!flying(q,p,true)||q.childUsed||world!=q.world||!type.isInstance(q.foe)
            ||!bounds.intersects(q.foe.getBoundingBox())||!box(q.world,bounds)||!line(q,p.position()))return List.of();
        T foe=type.cast(q.foe);ROSTER.set(p);
        try{return stock.apply(x->x==foe&&overlap(p,x)&&check.test(x));}
        finally{ROSTER.remove();}
    }
    public static boolean bolt(ThunderSphereProjectile p,Level world,Entity entity,BooleanSupplier stock){
        if(!marked(p))return stock.getAsBoolean();
        var q=BODIES.get(p);
        if(!flying(q,p,true)||q.childUsed||world!=q.world||!(entity instanceof TensuraLightningBolt b)
            ||!line(q,p.position())||!p.getBoundingBox().inflate(RADIUS).intersects(q.foe.getBoundingBox())
            ||!b.position().equals(q.foe.position()))throw new Denied();
        q.childUsed=true;q.bolt=b;
        if(!BlackLightningPress.admitOrb(q,b,stock))throw new Denied();
        return true;
    }
    static boolean boltLive(Cast q,TensuraLightningBolt b){
        return q.armed&&q.paid&&q.childUsed&&q.bolt==b&&q.anchored(false)&&b.level()==q.world
            &&q.world.getGameTime()-q.launched<32&&line(q,b.position());
    }
    public static void tick(ThunderSphereProjectile p,Runnable stock){
        if(!marked(p)){stock.run();return;}
        var q=BODIES.get(p);
        if(q==null){p.discard();return;}
        if(q.armed?!flying(q,p,false):p.isRemoved()||!q.anchored(false)||!q.metadata(p)||!p.noPhysics
            ||q.world.getGameTime()-q.started>TIME+5){retire(q);return;}
        try{stock.run();}
        catch(Denied failure){retire(q);}
    }
    public static BlockHitResult block(Entity parent,BlockHitResult hit){
        if(!marked(parent)||hit.getType()!=HitResult.Type.BLOCK)return hit;
        if(parent instanceof ThunderSphereProjectile p){var q=BODIES.get(p);if(q!=null)endBody(q);}
        return BlockHitResult.miss(hit.getLocation(),hit.getDirection(),hit.getBlockPos());
    }
    static void abandon(Mob a){var q=ACTIVE.get(a);if(q!=null&&!q.armed)retire(q);}
    private static void endBody(Cast q){
        if(q.done)return;q.done=true;var p=q.body;
        if(p==null)return;
        BODIES.remove(p,q);
        var tag=q.skill.getTag();
        if(tag!=null&&tag.getInt("SphereID")==p.getId()){tag.remove("SphereID");q.skill.markDirty();}
        p.discard();
    }
    private static void retire(Cast q){
        if(q.revoked)return;q.revoked=true;ACTIVE.remove(q.actor,q);endBody(q);
        var b=q.bolt;if(b!=null)b.discard();
    }
    static void post(ServerTickEvent.Post e){
        for(var q:new ArrayList<>(ACTIVE.values()))if(q.world.getServer()==e.getServer()){
            if(!q.anchored(false)||q.world.getGameTime()-q.started>TIME+40){retire(q);continue;}
            if(q.body!=null&&(q.body.isRemoved()||q.armed&&q.world.getGameTime()-q.launched>=30))endBody(q);
            if(q.done&&(q.bolt==null||q.bolt.isRemoved()))retire(q);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var q:new ArrayList<>(ACTIVE.values()))if(e.getEntity()==q.actor&&e.getNewAboutToBeSetTarget()!=q.foe
            ||e.getEntity()==q.foe&&e.getNewAboutToBeSetTarget()!=q.actor)retire(q);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var q:new ArrayList<>(ACTIVE.values()))if(e.getEntity()==q.actor||e.getEntity()==q.foe)retire(q);
    }
    static void stopped(ServerStoppedEvent e){for(var q:new ArrayList<>(ACTIVE.values()))if(q.world.getServer()==e.getServer())retire(q);}
}
