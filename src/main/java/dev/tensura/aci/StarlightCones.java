package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/** Exact Starlight mode-0 cones, routed to a single NPC foe. Provider omits the advertised debit. */
public final class StarlightCones {
    public interface Scoped {}
    private static final String PKG="com.github.propheticeclipse.tensurastarlight.ability.skill.unique.";
    private static final String SHA="7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee";
    private static final int SPACING=40;
    private enum Route{
        ECHO("echo_endures","EchoEnduresSkill","sound_burst",1,750,8,160,10,5,"soundBurst"),
        LIGHT("light_remains","LightRemainsSkill","blinding_light",2,500,11,60,20,10,"blindingLight"),
        VESTIGES("vestiges_of_eidolons","evolvedUnique.VestigesOfEidolonsSkill","solar_echo",3,8000,13,160,100,50,"solarEcho");
        final ResourceLocation id;
        final String impl,modeId,cfg;
        final int modes,mp,range,angle,mastered,unmastered;
        Route(String path,String type,String mode,int modes,int mp,int range,int angle,int high,int low,String cfg){
            id=ResourceLocation.fromNamespaceAndPath("trstarlight",path);impl=PKG+type;modeId=path+"."+mode;
            this.modes=modes;this.mp=mp;this.range=range;this.angle=angle;mastered=high;unmastered=low;this.cfg=cfg;
        }
    }
    private static final Route[] ROUTES=Route.values();
    private static final class Stack {
        static final boolean EXACT=exact();
        private static boolean exact(){
            try{return OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("trstarlight",SHA);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return false;}
        }
    }
    private static final class Frame{
        final Mob actor,foe;final ManasSkillInstance skill;final Route route;final int key;
        DamageSource splitFirst,splitSecond;
        boolean entered,queried,paid;
        Frame(Mob a,Mob t,ManasSkillInstance i,Route r,int k){actor=a;foe=t;skill=i;route=r;key=k;}
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> LAST=new WeakHashMap<>();
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,67,false,false,
        (a,i)->{var r=route(i);return r==null?0:r.range;},(a,i,r)->Combat.currentHostile(a),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private static Route route(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.starlightCones||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||i==null||i.getSkillId()==null||!"trstarlight".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Scoped)||!(i.getSkill() instanceof TensuraSkill skill)||!Stack.EXACT)return null;
        for(var r:ROUTES)if(r.id.equals(i.getSkillId())&&r.impl.equals(skill.getClass().getName())
            &&i.getModes()==r.modes&&r.modeId.equals(skill.getModeId(i,0)))return r;
        return null;
    }
    static boolean matches(ManasSkillInstance i){return route(i)!=null;}
    private static boolean shape(ManasSkillInstance i,Route r){
        try{
            var f=i.getSkill().getClass().getDeclaredField("CONFIG");if(!f.trySetAccessible())return false;
            var c=f.get(null);if(c==null)return false;
            String p=r.cfg;
            return field(c,p+"ConeLength")==r.range&&field(c,p+"ConeAngle")==r.angle&&field(c,p+"Cooldown")==2
                &&field(c,p+(r==Route.VESTIGES?"MPCost":"ManaCost"))==r.mp
                &&field(c,p+(r==Route.ECHO?"MasteredDamage":"DamageMastered"))==r.mastered
                &&field(c,p+(r==Route.ECHO?"UnmasteredDamage":"DamageUnmastered"))==r.unmastered
                &&(r==Route.ECHO||field(c,p+"DarknessDuration")==100&&field(c,p+"DarknessAmplifier")== (r==Route.VESTIGES?1:0))
                &&(r!=Route.VESTIGES||field(c,p+"FragilityDuration")==100&&field(c,p+"FragilityAmplifier")==1
                    &&field(c,p+"SilenceDuration")==100&&field(c,p+"SilenceAmplifier")==0);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static double field(Object c,String name)throws ReflectiveOperationException{
        return ((Number)c.getClass().getField(name).get(c)).doubleValue();
    }
    private static boolean same(Mob a,Mob t,ManasSkillInstance i,Route r){
        if(t==null||route(i)!=r||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>r.range*r.range
            ||!a.hasLineOfSight(t)||!t.hasLineOfSight(a)||!a.canAttack(t)||t.isInvulnerable()||t.isNoAi()||t.isBaby()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isSubInstance()||i.shouldRemove()||i.isTemporarySkill()
            ||i.isToggled()||!i.canInteractSkill(a)||AddonPressLanes.opponent(a,i)!=t)return false;
        var store=SkillAPI.getSkillsFrom(a);
        if(store==null||store.getSkill(r.id).orElse(null)!=i)return false;
        BlockPos p=a.blockPosition();int d=r.range+2;
        for(int cx=(p.getX()-d)>>4;cx<=(p.getX()+d)>>4;cx++)
            for(int cz=(p.getZ()-d)>>4;cz<=(p.getZ()+d)>>4;cz++)
                if(!w.hasChunkAt(new BlockPos(cx<<4,p.getY(),cz<<4)))return false;
        return true;
    }
    private static boolean reserve(Mob a,ManasSkillInstance i,Route r){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=r.mp||s.getAuraCost(a,i,0)!=0
            ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var x=TensuraStorages.getExistenceFrom(a);
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=r.mp+Math.max(1D,max*.10);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=route(i);
        return r!=null&&a.getTarget() instanceof Mob t&&same(a,t,i,r)&&a.level().getGameTime()>=LAST.getOrDefault(a,0L)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&shape(i,r)&&reserve(a,i,r);
    }
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(ACTIVE.get()!=null||target!=a.getTarget()||!(target instanceof Mob t)||!candidate(a,i))return false;
        var r=route(i);
        var f=new Frame(a,t,i,r,key);if(!stillAuthorizes(f))return false;ACTIVE.set(f);
        try{return original.getAsBoolean()&&f.entered&&f.queried&&f.paid;}
        catch(Decline veto){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean stillAuthorizes(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.actor);
        return slots!=null&&slots.isAbilityInActivePreset(f.key,f.skill.getSkill(),0)
            &&Combat.authorizesDirectPress(f.actor,f.foe,f.skill,0)&&same(f.actor,f.foe,f.skill,f.route);
    }
    public static boolean enter(LivingEntity actor,ManasSkillInstance i,int key,int mode){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor)return true;
        if(f.skill!=i||f.key!=key||mode!=0||f.entered||!stillAuthorizes(f)||!shape(i,f.route))return false;
        f.entered=true;return true;
    }
    public static List<LivingEntity> select(Level l,LivingEntity a,ManasSkillInstance i,int mode,List<LivingEntity> offered){
        var f=ACTIVE.get();
        if(f==null||f.actor!=a)return offered;
        if(f.skill!=i||mode!=0||!f.entered||f.queried||l!=a.level()||!stillAuthorizes(f)
            ||!shape(i,f.route)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!offered.stream().anyMatch(x->x==f.foe)
            ||!reserve(f.actor,i,f.route))throw new Decline();
        f.queried=true;LAST.put(f.actor,a.level().getGameTime()+SPACING);
        var x=TensuraStorages.getExistenceFrom(a);
        double before=x.getMagicule(), aura=x.getAura();
        // One compatibility debit, after the provider itself confirms the original foe.
        if(EnergyHelper.isOutOfEnergy(a,i,0))throw new Decline();
        f.paid=true;
        if(Math.abs(before-x.getMagicule()-f.route.mp)>1.e-5||x.getAura()!=aura
            ||!stillAuthorizes(f))throw new Decline();
        return List.of(f.foe);
    }
    private static boolean allowed(LivingEntity caster,ManasSkillInstance i,int mode,Entity target){
        var f=ACTIVE.get();
        return f==null||f.actor!=caster||f.entered&&f.queried&&f.paid&&f.skill==i&&mode==0
            &&target==f.foe&&stillAuthorizes(f);
    }
    public static boolean damage(LivingEntity caster,ManasSkillInstance i,int mode,Entity t,DamageSource src,float amount){
        var f=ACTIVE.get();
        if(f==null||f.actor!=caster)return true;
        return src.getEntity()==caster&&Float.isFinite(amount)&&amount>=0&&amount<=f.route.mastered
            &&allowed(caster,i,mode,t);
    }
    public static boolean effect(LivingEntity caster,ManasSkillInstance i,int mode,LivingEntity t,MobEffectInstance effect,Entity source,ManasSkill sk,int skMode){
        var f=ACTIVE.get();
        if(f==null||f.actor!=caster)return true;
        return source==caster&&sk==i.getSkill()&&skMode==0&&effect.getDuration()>0&&effect.getDuration()<=160
            &&allowed(caster,i,mode,t);
    }
    public static boolean split(LivingEntity caster,ManasSkillInstance i,int mode,Entity t,DamageSource first,float a,
                                DamageSource second,float b,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=caster)return original.getAsBoolean();
        if(f.route!=Route.VESTIGES||f.splitFirst!=null||!damage(caster,i,mode,t,first,a)||!damage(caster,i,mode,t,second,b))return false;
        f.splitFirst=first;f.splitSecond=second;
        try{return original.getAsBoolean();}
        finally{f.splitFirst=null;f.splitSecond=null;}
    }
    public static boolean splitNext(Entity target,DamageSource first,DamageSource second){
        var f=ACTIVE.get();
        if(f==null||f.splitFirst==null)return true;
        if(!((first==f.splitFirst&&second==f.splitSecond)||(first==f.splitSecond&&second==f.splitFirst)))return true;
        return target==f.foe&&stillAuthorizes(f);
    }
    private StarlightCones(){}
}
