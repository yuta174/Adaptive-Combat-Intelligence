package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.mechanic.ArcaneSlayerConfig;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

public final class ScopedGoldDevil {
    static final String HOARD="gold_devil_hoard", RUSH="gold_devil_rush", MIDAS="gold_devil_midas";
    static final String FORMS="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms";
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private static final int LIMIT=64, STACKS=5, ENCASE=30, MIDAS_ENCASE=60;
    private static final Map<LivingEntity,Pair> PAIRS=new IdentityHashMap<>();
    private static final ThreadLocal<Contact> CONTACT=new ThreadLocal<>();
    private static final ThreadLocal<Contact> SEAL=new ThreadLocal<>();
    private static final Map<LivingEntity,RushGrace> GRACE=new IdentityHashMap<>();
    private static final ThreadLocal<RushGrace> INSTALL_GRACE=new ThreadLocal<>();
    private static final class RushGrace {
        final Mob actor,foe;final ServerLevel world;final ManasSkillInstance skill;
        final Map<Object,Object> nativeMap=new HashMap<>();
        boolean offered;final boolean school;
        RushGrace(Mob a,Mob t,ServerLevel w,ManasSkillInstance i,boolean school){actor=a;foe=t;world=w;skill=i;this.school=school;}
    }
    private record Pair(Mob actor,Mob foe,ServerLevel world,Set<ManasSkillInstance> contributors,
                        Map<Object,Object> gild,Map<Object,Object> sealed) {}
    private static final class Contact {
        final Pair pair;final SlayerArts.Striker striker;final BooleanSupplier authority;final String id;
        boolean gilded,threshold,encasing,sealed,ice;
        DamageSource first,second;
        Contact(Pair p,SlayerArts.Striker k,String id,BooleanSupplier authority){
            pair=p;striker=k;this.authority=authority;this.id=id;
        }
    }
    public static boolean config(){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.scopedGoldDevil||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return false;
        var q=SlayerArts.cfg().SchoolTuning;
        return q.goldGildStacks==STACKS&&q.goldEncaseTicks==ENCASE&&q.midasEncaseTicks==MIDAS_ENCASE
            &&SlayerArts.cfg().General.elementShare==.3f&&ArcaneSlayerConfig.get().Demonic.freezeBlocksHealing
            &&!SlayerHazards.school(ArcaneSlayerElement.GOLD_DEVIL);
    }
    private static boolean pairLive(Mob a,Mob t,ServerLevel w){
        return config()&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level()==w&&t.level()==w
            &&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!t.isNoAi()&&t.isPickable()&&!t.isInvulnerable()
            &&a.getTarget()==t&&t.getTarget()==a&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=24*24
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&!StockCastOwnership.blocksAci(a)&&!NativeOrigins.changing(a)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean owns(Mob a,ManasSkillInstance i) {
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&i!=null&&i.getSkillId()!=null&&!i.isTemporarySkill()&&!i.shouldRemove()
            &&!i.isSubInstance()&&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&!i.isMastered(a)
            &&i.canInteractSkill(a)&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean live(Pair p){
        return PAIRS.get(p.foe)==p&&pairLive(p.actor,p.foe,p.world)&&p.contributors.stream().allMatch(i->owns(p.actor,i));
    }
    public static boolean clean(LivingEntity a,LivingEntity t,ManasSkillInstance i){
        if(!(a instanceof Mob m)||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!pairLive(m,foe,w)||!owns(m,i)||CONTACT.get()!=null)
            return false;
        var p=PAIRS.get(t);
        if(p!=null){if(!live(p)){retire(p);p=null;}else if(p.actor!=a)return false;}
        if(p==null&&PAIRS.size()>=LIMIT)return false;
        var count=p==null?null:p.gild.get(t.getUUID());
        int prior=count instanceof Integer n?n:0;
        var id=i.getSkillId().getPath();
        return switch(id){
            case HOARD,RUSH -> prior<STACKS-1||!t.hasEffect(NightmareMobEffects.ICE_ENCASED);
            // Midas does not enter a same-tick 30->60 replacement or overwrite a foreign encase.
            case MIDAS -> prior<STACKS-1&&!t.hasEffect(NightmareMobEffects.ICE_ENCASED);
            default -> false;
        };
    }
    private static Contact context(SlayerArts.Striker k,LivingEntity t){
        var c=CONTACT.get();
        return c!=null&&c.striker==k&&c.pair.foe==t?c:null;
    }
    private static boolean current(Contact c){return live(c.pair)&&c.authority.getAsBoolean();}
    public static void contact(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,BooleanSupplier allowed,Runnable stock){
        String id=k.spell().location().getPath();
        if(k.element()!=ArcaneSlayerElement.GOLD_DEVIL||!allowed.getAsBoolean()||CONTACT.get()!=null
            ||k.mode()!=0||k.instance().getSkill()!=k.magic()||!k.spell().location().equals(k.instance().getSkillId())
            ||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4
            ||(id.equals(HOARD)?damage!=45f||seconds!=0f:id.equals(RUSH)?damage!=110f||seconds!=2f:
                !id.equals(MIDAS)||damage!=800f||seconds!=0f)
            ||!clean(k.caster(),t,k.instance())||!ScopedGoldDevilCharge.ready((Mob)k.caster(),k.instance()))return;
        var a=(Mob)k.caster();var f=(Mob)t;var w=(ServerLevel)a.level();
        var p=PAIRS.get(t);
        if(p==null){p=new Pair(a,f,w,Collections.newSetFromMap(new IdentityHashMap<>()),new HashMap<>(),new HashMap<>());PAIRS.put(t,p);}
        p.contributors.add(k.instance());
        var c=new Contact(p,k,id,allowed);
        CONTACT.set(c);
        try{stock.run();}finally{CONTACT.remove();}
    }
    public static void midas(SlayerArts.Striker k,LivingEntity t,int ticks,BooleanSupplier allowed,Runnable stock){
        if(!k.spell().location().getPath().equals(MIDAS)||ticks!=MIDAS_ENCASE||CONTACT.get()!=null
            ||!allowed.getAsBoolean()||k.element()!=ArcaneSlayerElement.GOLD_DEVIL)return;
        var p=PAIRS.get(t);if(p==null||p.actor!=k.caster()||!live(p)||!p.contributors.contains(k.instance()))return;
        var c=new Contact(p,k,MIDAS,allowed);
        CONTACT.set(c);try{encase(k,t,ticks,true,stock);}finally{CONTACT.remove();}
    }
    public static void gild(SlayerArts.Striker k,LivingEntity t,Runnable stock){
        var c=context(k,t);
        if(c==null){stock.run();return;}
        if(current(c)&&!c.gilded)stock.run();
    }
    public static Object addGild(Map<?,?> map,Object key,Object increment,BiFunction<Map<?,?>,Object,Object> stock,
                                 Object fn,SlayerArts.Striker k,LivingEntity t){
        var c=context(k,t);
        if(c==null)return stock.apply(map,fn);
        if(!current(c)||!t.getUUID().equals(key)||!Integer.valueOf(1).equals(increment)||c.gilded)
            return Integer.valueOf(0);
        c.gilded=true;
        var result=stock.apply(c.pair.gild,fn);
        if(result instanceof Integer n)c.threshold=n==STACKS;
        return result;
    }
    public static Object removeGild(Map<?,?> map,Object key,Function<Map<?,?>,Object> stock,SlayerArts.Striker k,LivingEntity t){
        var c=context(k,t);
        if(c==null)return stock.apply(map);
        return current(c)&&c.threshold&&t.getUUID().equals(key)?stock.apply(c.pair.gild):null;
    }
    public static void encase(SlayerArts.Striker k,LivingEntity t,int ticks,boolean forced,Runnable stock){
        var c=context(k,t);
        if(c==null){stock.run();return;}
        if(!current(c)||c.encasing||t.hasEffect(NightmareMobEffects.ICE_ENCASED)
            ||(forced?!c.id.equals(MIDAS)||ticks!=MIDAS_ENCASE:!c.threshold||ticks!=ENCASE))return;
        c.encasing=true;c.ice=false;c.sealed=false;
        try{stock.run();}finally{c.encasing=false;}
    }
    public static void sealHealing(SlayerArts.Striker k,LivingEntity t,int ticks,Runnable stock){
        var c=context(k,t);
        if(c==null){stock.run();return;}
        if(!c.encasing||!current(c)||SEAL.get()!=null||ticks!=(c.id.equals(MIDAS)&&!c.threshold?MIDAS_ENCASE:ENCASE))return;
        SEAL.set(c);
        try{stock.run();}finally{SEAL.remove();}
    }
    public static Object addSeal(Map<?,?> map,Object key,Object value,BiFunction<Map<?,?>,Object,Object> stock,Object fn,
                                 LivingEntity t,int ticks) {
        var c=SEAL.get();
        if(c==null||!c.encasing||c.pair.foe!=t)return stock.apply(map,fn);
        if(c.sealed||!current(c)||!t.getUUID().equals(key)||(ticks!=ENCASE&&ticks!=MIDAS_ENCASE)
            ||!Long.valueOf(c.pair.world.getGameTime()+ticks).equals(value))return null;
        c.sealed=true;return stock.apply(c.pair.sealed,fn);
    }
    public static Object readSeal(LivingEntity t,Object key,Supplier<Object> stock){
        var raw=stock.get();var p=PAIRS.get(t);
        if(p==null||!t.getUUID().equals(key)||!live(p))return raw;
        var extra=p.sealed.get(key);
        return extra instanceof Long n&&n>=p.world.getGameTime()&&(!(raw instanceof Long old)||n>old)?extra:raw;
    }
    public static boolean ice(LivingEntity t,MobEffectInstance effect,SlayerArts.Striker k,int tick,BooleanSupplier stock){
        var c=context(k,t);
        if(c==null)return stock.getAsBoolean();
        if(!current(c)||!c.encasing||!c.sealed||c.ice||!effect.is(NightmareMobEffects.ICE_ENCASED)
            ||effect.getDuration()!=tick||(tick!=ENCASE&&tick!=MIDAS_ENCASE)||effect.getAmplifier()!=0)return false;
        c.ice=true;
        boolean[] result={false};
        ScopedNightmareHybridStatus.run(c.pair,t,NightmareMobEffects.ICE_ENCASED,tick/20f,0,()->live(c.pair),()->{
            if(current(c))result[0]=stock.getAsBoolean();
        });
        return result[0];
    }
    private static boolean source(Contact c,DamageSource d){
        return d!=null&&d.getEntity()==c.pair.actor&&d.getDirectEntity()==c.pair.actor
            &&d instanceof TensuraDamageSource n&&n.tensura$getAbilityInstance()==c.striker.instance()&&n.tensura$getAbilityMode()==0
            &&(d.is(c.striker.element().damageType())||d.is(TensuraDamageTypes.MAGIC_GENERIC));
    }
    public static boolean direct(SlayerArts.Striker k,LivingEntity t,DamageSource d,BooleanSupplier stock){
        var c=context(k,t);
        return c==null?stock.getAsBoolean():current(c)&&source(c,d)&&stock.getAsBoolean();
    }
    public static boolean split(SlayerArts.Striker k,Entity t,DamageSource first,DamageSource second,BooleanSupplier stock){
        var c=CONTACT.get();
        if(c==null||c.striker!=k)return stock.getAsBoolean();
        if(t!=c.pair.foe||!current(c)||c.first!=null||!source(c,first)||!source(c,second))return false;
        c.first=first;c.second=second;try{return stock.getAsBoolean();}finally{c.first=null;c.second=null;}
    }
    public static boolean component(Entity t,DamageSource d){
        var c=CONTACT.get();
        return c==null||d!=c.first&&d!=c.second||t==c.pair.foe&&source(c,d)&&current(c);
    }
    public static void rushGrace(Mob a,Mob t,ManasSkillInstance i,int ticks,Runnable stock){
        installRushGrace(a,t,i,ticks,false,stock);
    }
    // Shares the exact DragonSlayerKit Map.merge without writing the native global map.
    static void foreignIsolatedRushGrace(Mob a,Mob t,ManasSkillInstance i,int ticks,Runnable stock){
        installRushGrace(a,t,i,ticks,true,stock);
    }
    private static boolean validGrace(RushGrace g){
        return g.school?SlayerRushes.hazardGraceAuthority(g.actor,g.foe,g.skill):
            pairLive(g.actor,g.foe,g.world)&&owns(g.actor,g.skill)&&g.skill.getSkillId().getPath().equals(RUSH);
    }
    private static void installRushGrace(Mob a,Mob t,ManasSkillInstance i,int ticks,boolean school,Runnable stock){
        if(ticks!=40||INSTALL_GRACE.get()!=null||!(a.level() instanceof ServerLevel w)
            ||(GRACE.size()>=LIMIT&&!GRACE.containsKey(a)))return;
        var g=new RushGrace(a,t,w,i,school);
        if(!validGrace(g))return;
        INSTALL_GRACE.set(g);
        try{stock.run();if(g.offered&&Long.valueOf(w.getGameTime()+40).equals(g.nativeMap.get(a.getUUID())))GRACE.put(a,g);}
        finally{INSTALL_GRACE.remove();}
    }
    public static Object addRushGrace(Map<?,?> map,Object id,Object end,Object fn,
                BiFunction<Map<?,?>,Object,Object> stock,LivingEntity a,int ticks){
        var g=INSTALL_GRACE.get();
        if(g==null||a!=g.actor)return stock.apply(map,fn);
        if(g.offered||ticks!=40||!a.getUUID().equals(id)||!Long.valueOf(g.world.getGameTime()+40).equals(end)
            ||!validGrace(g))return null;
        g.offered=true;return stock.apply(g.nativeMap,fn);
    }
    public static boolean rushGraceFallWrite(LivingEntity a){
        var g=INSTALL_GRACE.get();return g==null||g.actor!=a||g.offered&&validGrace(g);
    }
    private static boolean graceLive(RushGrace g){
        var time=g.nativeMap.get(g.actor.getUUID());
        return time instanceof Long at&&at>=g.world.getGameTime()&&validGrace(g);
    }
    public static Object readRushGrace(LivingEntity a,Object id,Supplier<Object> stock){
        var raw=stock.get();var g=GRACE.get(a);
        if(g==null||!a.getUUID().equals(id)||!graceLive(g))return raw;
        var time=(Long)g.nativeMap.get(id);
        return raw instanceof Long old&&old>=time?raw:time;
    }
    private static void retire(Pair p){
        if(PAIRS.remove(p.foe,p))ScopedNightmareHybridStatus.revoke(p);
    }
    public static void nativeReset(MinecraftServer server){
        for(var p:new ArrayList<>(PAIRS.values()))if(p.world.getServer()==server)p.gild.clear();
    }
    static void post(MinecraftServer server){
        ScopedGoldDevilCharge.post(server);
        GRACE.entrySet().removeIf(e->e.getValue().world.getServer()==server&&!graceLive(e.getValue()));
        if(PAIRS.isEmpty())return;
        for(var p:new ArrayList<>(PAIRS.values()))if(p.world.getServer()==server){
            var until=p.sealed.get(p.foe.getUUID());
            if(until instanceof Long when&&when<p.world.getGameTime())p.sealed.clear();
            if(!live(p)||(p.gild.isEmpty()&&p.sealed.isEmpty()&&
                ScopedNightmareHybridStatus.capture(p.foe,p.foe.getEffect(NightmareMobEffects.ICE_ENCASED))==null))retire(p);
        }
    }
    static void target(Entity e,Entity next,boolean unload){
        ScopedGoldDevilCharge.target(e,next,unload);
        GRACE.entrySet().removeIf(x->{var g=x.getValue();return e.level()==g.world
            &&(e==g.actor&&(unload||next!=g.foe)||e==g.foe&&(unload||next!=g.actor));});
        if(PAIRS.isEmpty())return;
        for(var p:new ArrayList<>(PAIRS.values()))if(e.level()==p.world
            &&(e==p.actor&&(unload||next!=p.foe)||e==p.foe&&(unload||next!=p.actor)))retire(p);
    }
    static void stopped(MinecraftServer server){
        ScopedGoldDevilCharge.stopped(server);
        GRACE.entrySet().removeIf(e->e.getValue().world.getServer()==server);
        for(var p:new ArrayList<>(PAIRS.values()))if(p.world.getServer()==server)retire(p);
    }
    static void foreign(LivingEntity a){
        GRACE.remove(a);
        if(!PAIRS.isEmpty())for(var p:new ArrayList<>(PAIRS.values()))if(p.actor==a)retire(p);
    }
    private ScopedGoldDevil(){}
}
