package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.unique.SlothSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Native non-player Rest press. Never run the held storage generator. */
public enum ScopedSlothRest implements AciApi.Adapter {
    INPUT;
    public interface Bound {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:sloth");
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Frame> LIVE=new ThreadLocal<>();
    private static final class Frame {
        final Mob caster,foe,ally;
        final ManasSkillInstance skill;
        final int key;
        final double balance;
        boolean entered,selected;
        Frame(Mob a,Mob t,Mob g,ManasSkillInstance i,int k){
            caster=a;foe=t;ally=g;skill=i;key=k;balance=stored(i);
        }
    }
    static boolean matches(ManasSkillInstance i){
        if(!Settings.slothRest||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||!ID.equals(i.getSkillId())||i.getSkill().getClass()!=SlothSkill.class
            ||!(i.getSkill() instanceof Bound)||i.getModes()!=6||!OfflinePackProjectileProfile.matches()
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return false;
        var c=SlothSkill.CONFIG;
        return c.restAllyRadius==15&&c.restAllyCost==1000&&c.restAllyHP==50&&c.restAllySHP==10
            &&c.restAllyEP==1000&&"sloth.rest".equals(((SlothSkill)i.getSkill()).getModeId(i,3));
    }
    private static double stored(ManasSkillInstance i){
        return i.getTag()==null?0:i.getTag().getDouble("storedMagicule");
    }
    private static boolean ordinary(ServerLevel w,Mob m){
        return m.level()==w&&w.getEntity(m.getUUID())==m&&m.isAlive()&&!m.isRemoved()&&!m.isBaby()
            &&!m.isNoAi()&&!m.isPassenger()&&!m.isVehicle()&&!m.isSleeping()&&!m.isInvulnerable()
            &&!NativeOrigins.changing(m)&&NativeOwnership.confirmedUnowned(m)&&!SerpentLance.summoned(m)
            &&w.getNearestPlayer(m,48)==null;
    }
    private static Mob recipient(Mob a,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!ordinary(w,a)||a.getTeam()==null||a.isUsingItem()||a.isShiftKeyDown()
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.REST))||StockCastOwnership.blocksAci(a)
            ||!(a.getTarget() instanceof Mob t)||t.getClass()!=Zombie.class||!ordinary(w,t)||t.getTarget()!=a
            ||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!Combat.ordinaryMovementMob(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||i.onCoolDown(3)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,3))return null;
        var book=SkillAPI.getSkillsFrom(a);
        var sk=(SlothSkill)i.getSkill();
        double bal=stored(i);
        if(book==null||book.getSkill(ID).orElse(null)!=i||sk.getMagiculeCost(a,i,3)!=0||sk.getAuraCost(a,i,3)!=0
            ||!Double.isFinite(bal)||bal<1000||bal-(bal-1000)!=1000)return null;
        // The provider gives the caster, not the ally, these two resources.
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null)return null;
        double auraRoom=EnergyHelper.getMaxAura(a)-ep.getAura();
        double mpRoom=EnergyHelper.getMaxMagicule(a)-ep.getMagicule();
        if(!Double.isFinite(auraRoom)||!Double.isFinite(mpRoom)||auraRoom<1000||mpRoom<1000)return null;
        var box=a.getBoundingBox().inflate(15);
        if(!w.getWorldBorder().isWithinBounds(box)||!w.hasChunksAt(net.minecraft.core.BlockPos.containing(box.minX,box.minY,box.minZ),
            net.minecraft.core.BlockPos.containing(box.maxX,box.maxY,box.maxZ)))return null;
        var roster=w.getEntitiesOfClass(LivingEntity.class,box,e->!e.is(a)&&e.isAlive()&&e.isAlliedTo(a));
        if(roster.size()!=1||!(roster.getFirst() instanceof Mob g)||g.getClass()!=GoblinEntity.class
            ||!ordinary(w,g)||g.getTeam()!=a.getTeam()||!a.isAlliedTo(g)||!a.hasLineOfSight(g)
            ||g.getTarget()!=t||!g.canAttack(t)||StockCastOwnership.blocksAci(g)||!Combat.ordinaryMovementMob(g)
            ||!(g.getHealth()>0&&g.getHealth()<.75F*g.getMaxHealth())
            ||!g.getAttributes().hasAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH))return null;
        var ally=TensuraStorages.getExistenceFrom(g);
        double max=g.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
        return ally!=null&&Double.isFinite(max)&&ally.getSpiritualHealth()>0&&max-ally.getSpiritualHealth()>=10?g:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return LIVE.get()==null&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&recipient(a,i)!=null;
    }
    static boolean press(Mob a,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(LIVE.get()!=null||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var g=recipient(a,i);
        if(g==null||!(a.getTarget() instanceof Mob t))return false;
        var f=new Frame(a,t,g,i,key);
        LIVE.set(f);
        try{return stock.getAsBoolean()&&f.selected&&stored(i)==f.balance-1000;}
        finally{LIVE.remove();}
    }
    public static void dispatch(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=LIVE.get();
        if(f==null||a!=f.caster){stock.run();return;}
        if(f.entered||f.skill!=i||mode!=3||key!=f.key)return;
        f.entered=true;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),3)&&f.caster.getTarget()==f.foe
            &&stored(i)==f.balance&&recipient(f.caster,i)==f.ally)stock.run();
    }
    public static List<?> roster(LivingEntity a,List<?> nativeList){
        var f=LIVE.get();
        if(f==null||a!=f.caster)return nativeList;
        if(!f.entered||f.selected||nativeList.size()!=1||nativeList.getFirst()!=f.ally
            ||f.caster.getTarget()!=f.foe||stored(f.skill)!=f.balance||recipient(f.caster,f.skill)!=f.ally)return List.of();
        f.selected=true;
        NEXT.put(f.caster,a.level().getGameTime()+200);
        return nativeList;
    }
    public static boolean mayHold(LivingEntity a){var f=LIVE.get();return f==null||a!=f.caster;}
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 3;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return 15;}
    public double priority(){return 90;}
    public boolean pressed(){return true;}
    public boolean selfOnly(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
}
