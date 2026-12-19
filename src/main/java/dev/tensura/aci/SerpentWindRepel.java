package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.entity.monster.FeatheredSerpentEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.tslat.smartbrainlib.registry.SBLMemoryTypes;

/** Scoped native Wind gust after real melee injury, never the serpent's stock wing/tail/sphere attack. */
public final class SerpentWindRepel implements AciApi.Adapter {
    static final SerpentWindRepel INPUT=new SerpentWindRepel();
    static final ResourceLocation ID=ResourceLocation.parse("tensura:wind");
    static final int WINDUP=20;
    private static final int SPACING=100;
    private static final WeakHashMap<Mob,Hurt> THREATS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> SPENT=new WeakHashMap<>();
    private static final ThreadLocal<Frame> SCOPE=new ThreadLocal<>();
    private record Hurt(WeakReference<Mob> foe,long tick){}
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final Vec3 origin;
        boolean bill,paid,dispatched,push;
        Explosion explosion;
        Vec3 motion;
        Frame(Mob a,Mob t,ManasSkillInstance i){this.a=a;this.t=t;this.i=i;origin=a.position();}
    }
    private SerpentWindRepel(){}
    public static boolean scoped(){return SCOPE.get()!=null;}
    private static boolean enabled(){return Settings.serpentWindRepel&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;}
    static boolean shape(ManasSkillInstance i){return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==WindMagic.class&&i.getModes()==1;}
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isPassenger()&&!a.isVehicle()&&!a.isUsingItem()&&!Combat.operatorDisabled(a)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    private static boolean opponent(Mob a,Mob t,ServerLevel l){
        return t.getClass()==Zombie.class&&a.getTarget()==t&&live(t,l)&&!t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            &&VerifiedLanes.fieldOpponent(a,t)&&Combat.currentHostile(a)==t&&!t.isInvulnerable();
    }
    static void damaged(LivingDamageEvent.Post e){
        if(!enabled()||e.getEntity().getClass()!=FeatheredSerpentEntity.class||!(e.getEntity() instanceof Mob a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0)return;
        THREATS.remove(a);
        var src=e.getSource();
        if(src.getEntity() instanceof Mob t&&src.getDirectEntity()==t&&src.is(DamageTypes.MOB_ATTACK)
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&live(a,l)&&opponent(a,t,l))
            THREATS.put(a,new Hurt(new WeakReference<>(t),l.getGameTime()));
    }
    static long rest(Mob a){
        var b=a.getBrain();var mem=SBLMemoryTypes.SPECIAL_ATTACK_COOLDOWN.get();
        // CustomRangeAttack sets normal ATTACK_COOLING_DOWN during its startup;
        // only SPECIAL_ATTACK_COOLDOWN follows a real stock attack.
        if(b.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN))return 0;
        return b.hasMemoryValue(mem)?b.getTimeUntilExpiry(mem):0;
    }
    static boolean starting(Mob a,ManasSkillInstance i){return a!=null&&rest(a)>=WINDUP+3&&candidate(a,i);}
    static boolean candidate(Mob a,ManasSkillInstance i){return a!=null&&a.getTarget() instanceof Mob t&&base(a,t,i,true);}
    private static boolean base(Mob a,Mob t,ManasSkillInstance i,boolean budget){
        if(!shape(i)||a.getClass()!=FeatheredSerpentEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches()||!live(a,l)||!opponent(a,t,l)
            ||!a.onGround()||((FeatheredSerpentEntity)a).isFlying()||!t.onGround()||a.isShiftKeyDown()||a.isInWaterOrBubble()||t.isInWaterOrBubble()
            ||a.getHealth()>a.getMaxHealth()*.7F||a.distanceToSqr(t)<2.25||a.distanceToSqr(t)>7.84
            ||Math.abs(a.getY()-t.getY())>.25||!a.hasLineOfSight(t)||rest(a)<2
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
            ||!l.getEntities(a,new AABB(a.position(),t.position()).inflate(8),e->e instanceof Projectile p&&p.getOwner()==a&&p.isAlive()).isEmpty()
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())
            ||i.isMastered(a)||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        var mark=THREATS.get(a);long now=l.getGameTime();
        if(mark==null||mark.foe.get()!=t||now-mark.tick<0||now-mark.tick>75)return false;
        var spell=(WindMagic)i.getSkill();var spirit=(FeatheredSerpentEntity)a;var sp=TensuraStorages.getSpiritFrom(a);
        var grade=sp==null?null:sp.getSpiritLevel(Element.WIND);
        var book=SkillAPI.getSkillsFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        var dir=t.position().subtract(a.position()).multiply(1,0,1).normalize();
        return book!=null&&book.getSkill(ID).orElse(null)==i&&spirit.getElemental()==Element.WIND
            &&spirit.getSpiritLevel().compareTo(spell.getLevel())>=0&&(grade==null||grade.compareTo(spell.getLevel())>=0)
            &&ConfigRegistry.getConfig(SpiritualMagicConfig.class).Wind.power==1.5F
            &&spell.getCastingTime(i,a)==WINDUP&&spell.getMagiculeCost(a,i,0)==25&&spell.getAuraCost(a,i,0)==0
            &&floor(l,a,t,dir.scale(2.5))&&(!budget||ex!=null&&Double.isFinite(ex.getMagicule())&&ex.getMagicule()>=25
                &&now-SPENT.getOrDefault(a,-1000L)>=SPACING);
    }
    private static boolean floor(ServerLevel l,Mob a,Mob t,Vec3 along){
        var b=t.getBoundingBox().expandTowards(along.x,1.35,along.z).inflate(.07,0,.07);
        if(!l.getWorldBorder().isWithinBounds(b)||!l.hasChunksAt(BlockPos.containing(b.minX,b.minY-1,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            ||!l.noCollision(t,b)||!l.getEntities(t,b,e->e!=a&&e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        int y=t.blockPosition().getY()-1;
        for(int x=(int)Math.floor(b.minX);x<=(int)Math.floor(b.maxX);x++)for(int z=(int)Math.floor(b.minZ);z<=(int)Math.floor(b.maxZ);z++){
            var p=new BlockPos(x,y,z);var state=l.getBlockState(p);
            if(!state.isFaceSturdy(l,p,Direction.UP)||!state.getFluidState().isEmpty()
                ||state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)||state.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                ||!l.getFluidState(p.above()).isEmpty()||!l.getBlockState(p.above()).isAir())return false;
        }
        return true;
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public boolean defensive(){return true;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return 93;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ((WindMagic)i.getSkill()).getCastingTime(i,a);}
    @Override public double range(Mob a,ManasSkillInstance i){return 2.8;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&base(a,m,i,true);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,Runnable nativeRelease){
        if(SCOPE.get()!=null||!(t instanceof Mob foe)||!base(a,foe,i,true))return false;
        var b=new Frame(a,foe,i);SCOPE.set(b);
        try{nativeRelease.run();return b.push;}
        finally{if(b.paid)THREATS.remove(a);SCOPE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=SCOPE.get();if(f==null||f.a!=a)return nativeDebit.getAsBoolean();
        if(f.bill||f.i!=i||mode!=0||!base(f.a,f.t,i,true))return true;
        f.bill=true;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),aura=x.getAura();
        if(nativeDebit.getAsBoolean())return true;
        double used=mp-x.getMagicule();
        if(used>0)SPENT.put(f.a,a.level().getGameTime());
        f.paid=Math.abs(used-25)<.0001&&aura==x.getAura();
        return !f.paid;
    }
    public static Explosion launch(LivingEntity actor,Level l,Entity source,double x,double y,double z,float power,
            boolean fire,Level.ExplosionInteraction interaction,Supplier<Explosion> nativeNoTerrain,Supplier<Explosion> stock){
        var f=SCOPE.get();if(f==null||f.a!=actor)return stock.get();
        if(!f.paid||f.dispatched||source!=null||power!=1.5F||fire||interaction!=Level.ExplosionInteraction.TRIGGER
            ||l!=actor.level()||!new Vec3(x,y,z).equals(f.origin)||!base(f.a,f.t,f.i,false))return null;
        f.dispatched=true;
        return nativeNoTerrain.get();
    }
    private static boolean blast(Frame f,Explosion x){
        return f.dispatched&&f.paid&&x.center().equals(f.origin)&&!x.interactsWithBlocks()&&base(f.a,f.t,f.i,false);
    }
    public static void detonate(Level l,Explosion explosion,List<Entity> entities,Runnable event){
        var f=SCOPE.get();
        if(f==null||l!=f.a.level()||!f.dispatched||!explosion.center().equals(f.origin)||explosion.radius()!=1.5F
                ||f.explosion!=null&&f.explosion!=explosion){event.run();return;}
        f.explosion=explosion;
        if(!blast(f,explosion)){entities.clear();explosion.getToBlow().clear();return;}
        entities.removeIf(e->e!=f.t);explosion.getToBlow().clear();
        event.run();entities.removeIf(e->e!=f.t||!blast(f,explosion));explosion.getToBlow().clear();
    }
    public static boolean noDamage(Explosion x){var f=SCOPE.get();return f!=null&&f.explosion==x;}
    public static Vec3 knockback(Level l,Explosion x,Entity e,Vec3 quoted,Supplier<Vec3> event){
        var f=SCOPE.get();if(f==null||f.explosion!=x)return event.get();
        if(l!=f.a.level()||e!=f.t||f.motion!=null||!blast(f,x))return Vec3.ZERO;
        var result=event.get();
        var dir=f.t.position().subtract(f.a.position()).multiply(1,0,1).normalize();
        if(result==null||!result.equals(quoted)||!Double.isFinite(result.lengthSqr())||result.lengthSqr()>.85
            ||result.y<0||result.y>.55||dir.dot(result)<.02||!blast(f,x))return Vec3.ZERO;
        f.motion=f.t.getDeltaMovement().add(result);return result;
    }
    public static boolean motion(Explosion x,Entity t,Vec3 newMotion){
        var f=SCOPE.get();if(f==null||f.explosion!=x)return true;
        if(t!=f.t||f.push||f.motion==null||!f.motion.equals(newMotion)||!blast(f,x))return false;
        f.push=true;return true;
    }
}
