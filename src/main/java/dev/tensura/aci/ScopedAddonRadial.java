package dev.tensura.aci;

import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Same-turn provider press, native single debit and singly licensed native roster. No synthesized effects. */
public enum ScopedAddonRadial implements AciApi.Adapter {
    DEVASTATOR("traddon:devastator","com.github.dominickwd04.traddon.ability.skill.unique.DevastatorSkill",
        "devastator.end_of_days",1,2,2500,14),
    GRIEF("mysticism:melancholy","io.github.Memoires.mysticism.ability.skill.unique.MelancholySkill",
        "melancholy.grief",2,3,750,6),
    DISCHARGE("tennogamenolife:spirit_circuit_overload","com.github.b4ndithelps.tennogamenolife.ability.skill.intrinsic.SpiritCircuitOverloadSkill",
        "spirit_circuit_overload.discharge",0,1,2000,3);
    public interface Hook {}
    private final ResourceLocation id;
    private final String clazz, modeId;
    private final int mode,modes;
    private final double cost,range;
    ScopedAddonRadial(String id,String clazz,String modeId,int mode,int modes,double cost,double range){
        this.id=ResourceLocation.parse(id);this.clazz=clazz;this.modeId=modeId;this.mode=mode;this.modes=modes;this.cost=cost;this.range=range;
    }
    private static final class Pin{
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final String HEAT="SpiritCircuitHeat", BURNOUT="SpiritCircuitBurnoutUntil";
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Frame{
        final ScopedAddonRadial r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key,heat;
        final long tick;final double mp,ap;final Object existence;final AABB box;
        boolean entered,paid,selected,hit,moved,weak,blind;
        Frame(ScopedAddonRadial r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();tick=w.getGameTime();
            var x=TensuraStorages.getExistenceFrom(a);existence=x;mp=x.getMagicule();ap=x.getAura();
            heat=r==DISCHARGE?i.getTag().getInt(HEAT):0;box=r.nativeBox(a,heat);
        }
        boolean valid(){
            var x=TensuraStorages.getAbilityFrom(a);
            return w.getGameTime()==tick&&r.live(a,t,i)&&x!=null&&x.isAbilityInActivePreset(key,i.getSkill(),r.mode)
                &&Combat.authorizesDirectPress(a,t,i,r.mode);
        }
        boolean debit(){
            var x=TensuraStorages.getExistenceFrom(a);
            return x!=null&&x==existence&&Math.abs(mp-x.getMagicule()-r.cost)<1e-5&&x.getAura()==ap;
        }
    }
    static ScopedAddonRadial adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedAddonRadials||Settings.legacyNativeAdapters
            ||!Pin.EXACT||i==null||!(i.getSkill() instanceof Hook)||!(i.getSkill() instanceof TensuraSkill s))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.clazz.equals(i.getSkill().getClass().getName())
            &&i.getModes()==r.modes&&r.modeId.equals(s.getModeId(i,r.mode)))return r;
        return null;
    }
    private AABB nativeBox(Mob a,int heat){
        if(this==GRIEF){
            var p=a.position();return new AABB(p.subtract(8D,8D,8D),p.add(8D,8D,8D));
        }
        return a.getBoundingBox().inflate(this==DEVASTATOR?16D:4D+heat/10D);
    }
    private boolean tuning(TensuraSkill k){
        if(this==DISCHARGE)return true;
        try{
            var f=k.getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var cfg=f.get(null);if(cfg==null)return false;var c=cfg.getClass();
            return this==DEVASTATOR?c.getField("endOfDaysRadius").getDouble(cfg)==16D&&c.getField("endOfDaysCost").getDouble(cfg)==2500D
                :c.getField("griefKnockbackRadius").getInt(cfg)==8&&c.getField("griefEffectLevel").getInt(cfg)==2
                    &&c.getField("magiculeCost").getDouble(cfg)==750D;
        }catch(ReflectiveOperationException|RuntimeException x){return false;}
    }
    private static boolean flugel(Mob a){
        var races=RaceAPI.getRaceFrom(a);var entry=races==null?null:races.getRace().orElse(null);
        if(entry==null||entry.getRace()==null)return false;
        return switch(entry.getRace().getClass().getName()){
            case "com.github.b4ndithelps.tennogamenolife.race.Flugel.AzrilRace",
                 "com.github.b4ndithelps.tennogamenolife.race.Flugel.HigherFlugelRace",
                 "com.github.b4ndithelps.tennogamenolife.race.Flugel.JibrilRace" -> true;
            default -> false;
        };
    }
    private boolean live(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(adapter(i)!=this||!(foe instanceof Mob t)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()
            ||!a.onGround()||!t.onGround()||a.distanceToSqr(t)<1D||a.distanceToSqr(t)>range*range
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,mode)!=cost
            ||s.getAuraCost(a,i,mode)!=0||!tuning(s)||this==DISCHARGE&&!flugel(a))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(id).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean funded(Mob a,double cost){
        var d=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return d!=null&&Double.isFinite(d.getAura())&&Double.isFinite(d.getMagicule())&&Double.isFinite(max)&&max>0
            &&d.getMagicule()>=cost+Math.max(1D,max*.1D);
    }
    private static Vec3 grief(Mob a,LivingEntity t){return t.position().subtract(a.position()).normalize().scale(5D);}
    private static boolean safePush(ServerLevel w,LivingEntity t,Vec3 v){
        var b=t.getBoundingBox().expandTowards(v.scale(2D)).inflate(.1D,0D,.1D);
        return Double.isFinite(v.x+v.y+v.z)&&v.lengthSqr()<=25.0001D&&Math.abs(v.y)<=.5D
            &&loaded(w,b)&&!w.containsAnyLiquid(b)&&w.noCollision(t,b);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!r.live(a,t,i)||i.onCoolDown(r.mode)||!i.canActivateSkill(a,r.mode)
            ||!funded(a,r.cost)||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        var w=(ServerLevel)a.level();
        var data=i.getTag();int heat=0;
        if(r==DISCHARGE){
            if(!i.isToggled()||data==null||data.getLong(BURNOUT)>w.getGameTime())return false;
            heat=data.getInt(HEAT);if(heat<1||heat>=100)return false;
        }else if(i.isToggled())return false;
        if(r==DEVASTATOR){
            if(!t.getAttributes().hasAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH))return false;
            double max=t.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
            if(!Double.isFinite(max)||max<=0||!Double.isFinite(EnergyHelper.getMaxEP(a))||!Double.isFinite(EnergyHelper.getMaxEP(t)))return false;
        }
        if(r==GRIEF&&(!safePush(w,t,grief(a,t))||t.hasEffect(MobEffects.WEAKNESS)
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.TRUE_BLINDNESS))))return false;
        var box=r.nativeBox(a,heat);
        return loaded(w,box)&&box.intersects(t.getBoundingBox());
    }
    public int mode(){return mode;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return this==GRIEF?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    public double priority(){return 68;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(ScopedAddonRadial r,Mob a,LivingEntity v,ManasSkillInstance i,int key,BooleanSupplier nativePress){
        if(ACTIVE.get()!=null||!(v instanceof Mob t)||t!=a.getTarget()||r!=adapter(i)||!candidate(a,i))return false;
        var f=new Frame(r,a,t,i,key);if(!f.valid())return false;
        ACTIVE.set(f);
        try{
            return nativePress.getAsBoolean()&&f.paid&&f.selected&&(r!=GRIEF?f.hit:f.moved&&(f.blind||f.weak));
        }catch(Decline veto){return false;}
        finally{
            ACTIVE.remove();
            if(f.entered&&f.debit()) NEXT.put(a,f.tick+80); // scheduler pacing only, not a synthetic native cooldown
        }
    }
    public static boolean enter(ScopedAddonRadial r,ManasSkillInstance i,LivingEntity a,int k,int m){
        var f=ACTIVE.get();if(f==null||a!=f.a)return true;
        return !f.entered&&f.r==r&&f.i==i&&k==f.key&&m==r.mode&&f.valid()&&candidate(f.a,i)&&(f.entered=true);
    }
    public static <T extends Entity> List<T> roster(ScopedAddonRadial r,LivingEntity a,Class<T> k,AABB box,
            Predicate<? super T> stock,Function<Predicate<? super T>,List<T>> iterate){
        var f=ACTIVE.get();if(f==null||a!=f.a)return iterate.apply(stock);
        if(r!=f.r||!f.entered||f.selected||!f.valid()||!f.debit()||!box.equals(f.box)
            ||!LivingEntity.class.equals(k)||!k.isInstance(f.t))throw new Decline();
        f.paid=true;
        var target=k.cast(f.t);
        var actual=iterate.apply(p->p==target&&stock.test(p)&&f.valid());
        if(actual.size()!=1||actual.getFirst()!=target||!f.valid())throw new Decline();
        f.selected=true;
        return actual;
    }
    private static boolean permits(Frame f,ScopedAddonRadial r,LivingEntity t){
        return f.r==r&&f.paid&&f.selected&&t==f.t&&f.valid();
    }
    public static boolean spiritual(LivingEntity t,Entity a,float hit,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.hit||!permits(f,DEVASTATOR,t))return false;
        double max=t.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
        if(!Float.isFinite(hit)||hit<=0||!(hit==(float)(max*2D)||hit==(float)(max*.5D)||hit==(float)(max*.10000000149011612D)))return false;
        f.hit=true;return stock.getAsBoolean();
    }
    public static boolean discharge(LivingEntity a,LivingEntity t,DamageSource src,float hit,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.hit||!permits(f,DISCHARGE,t)||hit!=4F+f.heat*.4F||!src.is(TensuraDamageTypes.MAGIC_GENERIC)||src.getEntity()!=f.a
            ||!(src instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()!=f.i||s.tensura$getAbilityMode()!=0)return false;
        f.hit=true;return stock.getAsBoolean();
    }
    public static void shove(LivingEntity a,LivingEntity t,double x,double y,double z,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        var v=new Vec3(x,y,z);
        if(f.hit&&permits(f,DISCHARGE,t)&&y==0D&&v.lengthSqr()<=.1225001D&&safePush(f.w,t,v))stock.run();
    }
    public static void griefMotion(LivingEntity a,LivingEntity t,Vec3 v,Runnable stock){
        var f=ACTIVE.get();if(f==null||a!=f.a){stock.run();return;}
        if(!f.moved&&permits(f,GRIEF,t)&&v.equals(grief(f.a,t))&&safePush(f.w,t,v)){f.moved=true;stock.run();}
    }
    public static boolean griefEffect(LivingEntity t,MobEffectInstance e,Entity cause,Object skill,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||cause!=f.a)return stock.getAsBoolean();
        if(!f.moved||!permits(f,GRIEF,t)||mode!=2||skill!=f.i.getSkill()||e.getDuration()!=200||e.getAmplifier()!=1)return false;
        boolean b=!f.blind&&e.is(TensuraMobEffects.getReference(TensuraMobEffects.TRUE_BLINDNESS));
        boolean w=!f.weak&&e.is(MobEffects.WEAKNESS);
        if(!b&&!w||t.hasEffect(e.getEffect()))return false;
        boolean applied=stock.getAsBoolean();if(b)f.blind=applied;else f.weak=applied;return applied;
    }
}
