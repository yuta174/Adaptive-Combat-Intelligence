package dev.tensura.aci;

import java.io.IOException;
import java.security.GeneralSecurityException;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.server.level.ServerLevel;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import io.github.manasmods.tensura.entity.magic.breath.FlameBreathProjectile;
import io.github.manasmods.tensura.entity.magic.breath.IceBreathProjectile;
import io.github.manasmods.tensura.entity.magic.breath.BlackFlameBreathProjectile;
import io.github.manasmods.tensura.ability.skill.extra.BlackFlameSkill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Native Mysticism held-breath route catalogue; hook through FlameBreathChannel only on a qualified exact pack. */
public final class MysticismBreathRoutes {
    private static final String PKG="io.github.Memoires.mysticism.ability.skill.";
    private static final String PROVIDER="61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3";
    private static final String QUARANTINE="tensura_aci_reshiram_release_declined";
    private static final ThreadLocal<NativeFinish> FINISH=new ThreadLocal<>();
    static final int PREVIEW_TICKS=12; // one payment at native duration 0 only; never renew at 20
    enum Route {
        CRYOGENIC("cryogenic_cessation","extra.CryogenicCessationSkill",0,2,IceBreathProjectile.class),
        DOMINATE_ICE("ice_domination","extra.IceDominationSkill",0,1,IceBreathProjectile.class),
        MANIPULATE_ICE("ice_manipulation","extra.IceManipulationSkill",0,1,IceBreathProjectile.class),
        PROFANED("profaned_prominence","extra.ProfanedProminenceSkill",0,2,FlameBreathProjectile.class),
        RESHIRAM("reshiram","unique.ReshiramSkill",3,4,FlameBreathProjectile.class),
        BLACK_FLAME("tensura","black_flame","io.github.manasmods.tensura.ability.skill.extra.BlackFlameSkill",0,4,BlackFlameBreathProjectile.class);
        final ResourceLocation id;final String skillType;final int mode, modeCount;
        final Class<? extends BreathEntity> body;
        Route(String name,String type,int mode,int count,Class<? extends BreathEntity> body) {
            this("mysticism",name,PKG+type,mode,count,body);
        }
        Route(String ns,String name,String type,int mode,int count,Class<? extends BreathEntity> body) {
            id=ResourceLocation.fromNamespaceAndPath(ns,name);
            skillType=type;this.mode=mode;modeCount=count;this.body=body;
        }
        boolean inheritedPress() { return this==DOMINATE_ICE || this==MANIPULATE_ICE; }
    }
    private static final Route[] ROUTES=Route.values();
    private static final class Pinned {
        private static final boolean PROVIDER_OK=verify();
        private static final boolean STACK_OK=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
        private static boolean verify(){
            try { return NightmareDiscovery.hasDigest("mysticism",PROVIDER); }
            catch(IOException|GeneralSecurityException|RuntimeException ex) { return false; }
        }
    }
    private static final AciApi.Adapter MODE_ZERO = adapterFor(0), RESHIRAM = adapterFor(3);
    private static AciApi.Adapter adapterFor(int mode) {
        return new StandardCast.Profile(AciApi.Role.DAMAGE,mode,70,false,false,
            (a,s)->6,(a,s,r)->a.getTarget(),(a,t,s)->t instanceof Mob f&&stable(a,f,s),t->null,false,PREVIEW_TICKS);
    }
    static boolean tracked(AciApi.Adapter a){return a==MODE_ZERO||a==RESHIRAM;}
    static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
        &&(Settings.scopedBlackFlameBreath||Settings.mysticismBreathFamily&&Pinned.PROVIDER_OK)&&Pinned.STACK_OK;}
    static AciApi.Adapter adapter(ManasSkillInstance i){
        var r=match(i);
        return r==null?null:r.mode==0?MODE_ZERO:RESHIRAM;
    }
    static Route match(ManasSkillInstance i) {
        if(i==null||i.getSkill()==null||i.getSkillId()==null
                ||(!i.getSkillId().equals(Route.BLACK_FLAME.id)&&!i.getSkillId().getNamespace().equals("mysticism"))||!enabled())return null;
        for(Route r:ROUTES) {
            if(r.id.equals(i.getSkillId())&&r.skillType.equals(i.getSkill().getClass().getName())
                  &&i.getModes()==r.modeCount
                  &&(r==Route.BLACK_FLAME?Settings.scopedBlackFlameBreath:Settings.mysticismBreathFamily&&Pinned.PROVIDER_OK))return r;
        }
        return null;
    }
    static boolean stable(Mob a,Mob f,ManasSkillInstance s){
        var r=match(s);
        if(r==null||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!VerifiedLanes.extendedActor(a,s)||s.isToggled()||a.isOnFire()||f.getTarget()!=a
            ||!foeInRange(a,f)||!VerifiedLanes.fieldOpponent(a,f)||!Combat.eligibleBaseDelayedAttack(a,f)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(f)
            ||!NativeOwnership.singleOwnerLane(a,f,Combat.owner(a))||SerpentLance.summoned(a)||SerpentLance.summoned(f)
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(f)<256)
            ||!SalamanderFireBreath.clear(a,f)||r==Route.BLACK_FLAME&&!exactBlackFlame(a,s))return false;
        var store=SkillAPI.getSkillsFrom(a);
        return store!=null&&store.getSkill(r.id).orElse(null)==s;
    }
    private static boolean exactBlackFlame(Mob a,ManasSkillInstance s){
        var c=BlackFlameSkill.CONFIG;
        return !s.isMastered(a)&&c.magiculeCostBreath==50&&c.breathFlameDamage==9&&c.breathMagicDamage==1
            &&c.blackBurnDuration==200&&c.blackBurnDamage==2;
    }
    static boolean readyBodyForImpact(BreathEntity b,ManasSkillInstance s){
        if(b.getClass()!=BlackFlameBreathProjectile.class)return true;
        return match(s)==Route.BLACK_FLAME&&b.getDamage()==9&&b.getSecondaryDamage()==1&&b.getApCost()==0D&&b.getMpCost()==50D;
    }
    static boolean canAfford(Mob a,ManasSkillInstance s,Route r){
        if(!(s.getSkill() instanceof TensuraSkill t))return false;
        var data=TensuraStorages.getExistenceFrom(a);
        if(data==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double mp=t.getMagiculeCost(a,s,r.mode),max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(mp)&&mp>=0&&t.getAuraCost(a,s,r.mode)==0D&&Double.isFinite(max)
            &&max>0&&Double.isFinite(data.getMagicule())&&data.getMagicule()>=mp+Math.max(1D,max*.10);
    }
    static boolean ready(Mob a,ManasSkillInstance s){
        var r=match(s);
        return r!=null&&(r!=Route.RESHIRAM||!a.getPersistentData().getBoolean(QUARANTINE))&&a.getTarget() instanceof Mob f&&stable(a,f,s)
            &&(s.getTag()==null||s.getTag().getInt("BreathEntity")==0)
            &&!s.onCoolDown(r.mode)&&s.canInteractSkill(a)&&s.canActivateSkill(a,r.mode)&&canAfford(a,s,r);
    }
    // Caller additionally guards committed native slot + held object, original hostile
    // mob-only foe, custody/stock AI, line of sight, loaded bounds, and refundable/declined dispatch.
    static boolean accepts(BreathEntity b, Mob actor, ManasSkillInstance i, int dispatchedMode, int heldTick) {
        Route r=match(i);
        if(r==null||heldTick!=0||r.mode!=dispatchedMode||b.getClass()!=r.body||b.getMode()!=r.mode
            ||b.getOwner()!=actor||i.isToggled()||!(i.getSkill() instanceof TensuraSkill t))return false;
        var projected=b.getSkill();
        if(projected==null||projected.getSkill()!=i.getSkill()||!r.id.equals(projected.getSkillId())
            ||projected.getMastery()!=i.getMastery())return false;
        double mp=t.getMagiculeCost(actor,i,r.mode), ap=t.getAuraCost(actor,i,r.mode);
        float dmg=b.getDamage();
        return Float.isFinite(dmg)&&dmg>0&&(r!=Route.BLACK_FLAME||exactBlackFlame(actor,i)&&dmg==9&&mp==50)&&Double.isFinite(mp)&&mp>=0&&ap==0D
            &&b.getMpCost()==mp&&b.getApCost()==ap;
    }
    static boolean foeInRange(Mob actor, LivingEntity foe) {
        if(!(foe instanceof Mob)||actor.getTarget()!=foe||actor.level()!=foe.level())return false;
        final double d2=actor.distanceToSqr(foe);
        return d2>=4&&d2<=36&&actor.hasLineOfSight(foe);
    }
    static boolean needsFinish(AciApi.Adapter adapter){return adapter==RESHIRAM;}
    private static final class NativeFinish {
        final Mob a;final SkillStorage book;final ManasSkillInstance i;final TickingSkill hold;final int key;final ServerLevel level;
        boolean dispatch,entered;
        NativeFinish(Mob a,SkillStorage book,ManasSkillInstance i,TickingSkill hold,int key,ServerLevel level){
            this.a=a;this.book=book;this.i=i;this.hold=hold;this.key=key;this.level=level;
        }
    }
    /** Only the native release's cooldown bookkeeping is allowed, and only if the original held object is still installed. */
    static boolean finish(Mob a,SkillStorage book,ManasSkillInstance i,TickingSkill h,int key){
        if(FINISH.get()!=null||i==null||match(i)!=Route.RESHIRAM||!(a.level() instanceof ServerLevel l))return false;
        var x=new NativeFinish(a,book,i,h,key,l);if(!armed(x))return false;
        FINISH.set(x);
        try{book.handleSkillRelease(i,key,3,true);return x.entered&&i.onCoolDown(3);}
        finally{FINISH.remove();}
    }
    private static boolean armed(NativeFinish x){
        var abilities=TensuraStorages.getAbilityFrom(x.a);
        return x.level.getServer().isSameThread()&&x.a.level()==x.level&&x.level.getEntity(x.a.getUUID())==x.a
            &&x.a.isAlive()&&x.hold.getMode()==3&&x.hold.getKeyNumber()==x.key&&x.hold.getSkill()==x.i.getSkill()
            &&SkillAPI.getSkillsFrom(x.a)==x.book&&x.book.getHeldSkills().stream().anyMatch(h->h==x.hold)
            &&x.book.getSkill(Route.RESHIRAM.id).orElse(null)==x.i&&match(x.i)==Route.RESHIRAM&&abilities!=null
            &&abilities.isAbilityInActivePreset(x.key,x.i.getSkill(),3)&&!x.i.shouldRemove()&&!x.i.isTemporarySkill()
            &&!x.i.onCoolDown(3);
    }
    public static boolean finishing(LivingEntity actor){var x=FINISH.get();return x!=null&&x.a==actor;}
    public static void dispatchFinish(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable nativeCall){
        var x=FINISH.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=3||x.dispatch||x.entered||!armed(x))return;
        x.dispatch=true;try{nativeCall.run();}finally{x.dispatch=false;}
    }
    public static boolean enterFinish(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var x=FINISH.get();if(x==null||x.a!=a)return true;
        if(!x.dispatch||x.entered||x.i!=i||x.key!=key||mode!=3||!armed(x))return false;
        x.entered=true;return true;
    }
    static void quarantine(Mob a){
        a.getPersistentData().putBoolean(QUARANTINE,true);
        System.getLogger("TensuraACI").log(System.Logger.Level.WARNING,
            "Reshiram ACI disarmed for this NPC: accepted held pulse did not complete the native release");
    }
    private MysticismBreathRoutes(){}
}
