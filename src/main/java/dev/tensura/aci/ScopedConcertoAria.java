package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.ConcertoConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import com.github.hvnbael.trnightmare.registry.NightmareAttachments;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** A real paid Aria on a natively learned Concerto, against its one proved counterpart. */
public final class ScopedConcertoAria {
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.skill.unique.concerto.";
    public static final String ULTIMATE="com.github.hvnbael.trnightmare.ability.skill.ultimate.PersephoneSkill";
    public static final String SONGS="com.github.hvnbael.trnightmare.ability.skill.ultimate.persephone.PersephoneSongs";
    public interface BattleStage {
        LivingEntity aci$performer();
        long aci$lastCombat();
        boolean aci$fever();
    }
    private static final String IMPL=PREFIX+"ConcertoSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:concerto"),PERSEPHONE=ResourceLocation.parse("trnightmare:persephone");
    private static final int MODE=0, CD=40, DURATION=400, LIMIT=16;
    private static final double COST=2000D, BONUS=.3D;
    public interface Woven {}
    public interface Buff {
        LivingEntity aci$body(); long aci$ariaUntil(); double aci$ariaBonus();
        void aci$ariaUntil(long v); void aci$ariaBonus(double v);
    }
    public interface Singer {
        LivingEntity aci$body(); long aci$singUntil(); long aci$concertoUntil(); boolean aci$toggled();
        void aci$singUntil(long v);
    }
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Hit {
        final BladeTigerEntity a; final DwarfEntity foe; final ServerLevel w; final DamageSource source;
        final boolean inbound; final long at; final float hp;
        boolean post;
        Hit(BladeTigerEntity a,DwarfEntity foe,DamageSource source,boolean inbound){
            this.a=a;this.foe=foe;w=(ServerLevel)a.level();this.source=source;this.inbound=inbound;at=w.getGameTime();hp=a.getHealth();
        }
    }
    private static final class Cast {
        final Hit h; final ManasSkillInstance i; final NativeSlot slot; final AbilitySlot placed; final IExistence energy;
        final double mp,aura; final long until;
        Map<?,?> buffs,singers; Buff buff; Singer singer; long priorSing;
        boolean authorized,entered,modeEntered,paying,asked,auraNeutral,paid,waitingSongs,nativeRoster,bonus,deadline,singing,cooled,foreign,committed;
        Cast(Hit h,ManasSkillInstance i,NativeSlot slot,AbilitySlot placed,IExistence energy){
            this.h=h;this.i=i;this.slot=slot;this.placed=placed;this.energy=energy;mp=energy.getMagicule();aura=energy.getAura();
            until=h.at+DURATION;
        }
    }
    private static final class Read {
        final LivingIncomingDamageEvent event;
        Cast owner; float original; boolean applied;
        Read(LivingIncomingDamageEvent e){event=e;}
    }
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<LivingEntity> SONG=new ThreadLocal<>();
    private static final ThreadLocal<Read> READ=new ThreadLocal<>();
    private static final Map<BladeTigerEntity,Cast> WINDOWS=new IdentityHashMap<>();

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&(Settings.scopedConcertoAria||Settings.scopedPersephoneAria)&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean configured(){
        var c=ConcertoConfig.get();
        return c!=null&&c.aria!=null&&c.range==24D&&c.aria.cost==COST&&c.aria.cooldownSeconds==CD
            &&c.aria.seconds==20&&c.aria.damageBonus==BONUS;
    }
    private static ManasSkillInstance ownedSkill(BladeTigerEntity a){
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b.getOwner()!=a)return null;
        var evolved=b.getSkill(PERSEPHONE).orElse(null);
        if(evolved!=null)return Settings.scopedPersephoneAria?evolved:null;
        return Settings.scopedConcertoAria?b.getSkill(ID).orElse(null):null;
    }
    private static boolean learned(BladeTigerEntity a,ManasSkillInstance i){
        return i!=null&&ownedSkill(a)==i&&i.getSkill() instanceof Woven&&(PERSEPHONE.equals(i.getSkillId())
            ? ULTIMATE.equals(i.getSkill().getClass().getName())&&i.getModes()==7&&i.getOwningStorage()==SkillAPI.getSkillsFrom(a)
                &&!SpellcraftPriority.blocks(a)
            : ID.equals(i.getSkillId())&&IMPL.equals(i.getSkill().getClass().getName())&&i.getModes()==4)&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.shouldRemove()
            &&!i.isToggled()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.canInteractSkill(a)
            &&i.getSkill() instanceof TensuraSkill s&&s.canLearnSkill(i,a)&&s.getMagiculeCost(a,i,MODE)==COST&&s.getAuraCost(a,i,MODE)==0D;
    }
    private static boolean willing(BladeTigerEntity a,ManasSkillInstance i){
        return learned(a,i)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)
            &&SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty();
    }
    private static boolean pair(BladeTigerEntity a,DwarfEntity t,ServerLevel w){
        return enabled()&&w.getServer().isSameThread()&&a.getClass()==BladeTigerEntity.class&&t.getClass()==DwarfEntity.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&ScopedNightmareSlotReactions.ordinary(a,t)&&Combat.ordinaryMovementMob(a)&&Combat.ordinaryMovementMob(t)
            &&t.getTarget()==a&&t.canAttack(a)&&!t.isAlliedTo(a)&&a.distanceToSqr(t)<=36D&&a.hasLineOfSight(t)&&t.hasLineOfSight(a)
            &&!a.isInvulnerable()&&!t.isInvulnerable()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isVehicle()&&!t.isVehicle()&&!a.isPassenger()&&!t.isPassenger()&&!a.isUsingItem()&&!t.isUsingItem()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&t.getMainHandItem().isEmpty()
            &&!a.hasInfiniteMaterials()&&!t.hasInfiniteMaterials()&&!Combat.operatorDisabled(a)
            &&!AstralLightHelper.hasDirectiveImprint(a)&&!AstralLightHelper.hasDeepStorage(a)&&AstralLightHelper.getDirectiveSlot(a)==null;
    }
    private static boolean physical(Entity actor,DamageSource s){
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.getEntity()==actor&&s.getDirectEntity()==actor&&s.isDirect()
            &&s instanceof TensuraDamageSource x&&x.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s);
    }
    private static boolean noSong(BladeTigerEntity a){
        return !a.getData(NightmareAttachments.PERSISTENT_DATA).contains("trnightmare_concerto_song");
    }
    private static boolean castScene(Hit h){
        return HIT.get()==h&&h.inbound&&h.post&&h.a.getHealth()<h.hp&&h.w.getGameTime()==h.at
            &&physical(h.foe,h.source)&&pair(h.a,h.foe,h.w)&&configured()&&noSong(h.a);
    }
    private static boolean open(Cast f){
        return f.committed&&!f.foreign&&f.h.w.getGameTime()<=f.until&&pair(f.h.a,f.h.foe,f.h.w)
            &&configured()&&learned(f.h.a,f.i)&&actualBuff(f,true);
    }
    private static boolean actualBuff(Cast f,boolean complete){
        return f.buff!=null&&f.buffs!=null&&f.buffs.get(f.h.a.getUUID())==f.buff&&f.buff.aci$body()==f.h.a
            &&f.buff.aci$ariaUntil()==(complete?f.until:0L)&&f.buff.aci$ariaBonus()==(f.bonus?BONUS:0D);
    }
    private static boolean windowOwnsBuff(Cast f){
        return f.buff!=null&&f.buffs!=null&&f.buffs.get(f.h.a.getUUID())==f.buff&&f.buff.aci$body()==f.h.a;
    }
    private static boolean quietSinger(Singer r,LivingEntity a,long now){
        return r.aci$body()==a&&!r.aci$toggled()&&r.aci$concertoUntil()==0L&&r.aci$singUntil()<now;
    }
    private static void clearOwn(Cast f){
        if(windowOwnsBuff(f)&&f.bonus&&f.buff.aci$ariaBonus()==BONUS
            &&f.buff.aci$ariaUntil()==(f.deadline?f.until:0L)){
            f.buff.aci$ariaUntil(0L);f.buff.aci$ariaBonus(0D);
        }
        if(f.singing&&f.singer!=null&&f.singers!=null&&f.singers.get(f.h.a.getUUID())==f.singer
            &&f.singer.aci$body()==f.h.a&&!f.singer.aci$toggled()&&f.singer.aci$concertoUntil()==0L
            &&f.singer.aci$singUntil()==f.until)f.singer.aci$singUntil(f.priorSing);
        WINDOWS.remove(f.h.a,f);
    }
    public static boolean melee(Entity actor,Entity target,DamageSource s,float raw,BooleanSupplier stock){
        if(HIT.get()!=null||ACTIVE.get()!=null||!Float.isFinite(raw)||raw<=0F||!physical(actor,s))return stock.getAsBoolean();
        boolean in=actor instanceof DwarfEntity&&target instanceof BladeTigerEntity;
        boolean out=actor instanceof BladeTigerEntity&&target instanceof DwarfEntity;
        if(!in&&!out)return stock.getAsBoolean();
        var a=(BladeTigerEntity)(in?target:actor);var t=(DwarfEntity)(in?actor:target);
        if(!enabled()||!(a.level() instanceof ServerLevel w)||!pair(a,t,w))return stock.getAsBoolean();
        var present=WINDOWS.get(a);
        if(in){
            if(present!=null||!configured()||WINDOWS.size()>=LIMIT||!willing(a,ownedSkill(a)))return stock.getAsBoolean();
        }else if(present==null||present.h.foe!=t||!open(present))return stock.getAsBoolean();
        var h=new Hit(a,t,s,in);HIT.set(h);
        try{
            boolean hit=stock.getAsBoolean();
            if(hit&&in&&castScene(h))cast(h);
            return hit;
        }finally{HIT.remove();}
    }
    static void damage(LivingDamageEvent.Post e){
        var h=HIT.get();
        if(h!=null&&h.inbound&&ACTIVE.get()==null&&h.source==e.getSource()&&h.a==e.getEntity()
            &&Float.isFinite(e.getNewDamage())&&e.getNewDamage()>0F&&h.a.getHealth()<h.hp)h.post=true;
    }
    private static boolean vacant(Cast f){
        if(f.buffs==null||f.singers==null||f.buffs.get(f.h.a.getUUID())!=null)return false;
        var singer=f.singers.get(f.h.a.getUUID());
        return singer==null||singer instanceof Singer r&&quietSinger(r,f.h.a,f.h.at);
    }
    private static boolean slot(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.h.a);
        if(s==null||s.getActivePreset()!=f.slot.preset())return false;
        var p=s.getAbilitySlots(f.slot.preset());int k=f.slot.index();
        return k>=0&&k<p.size()&&p.get(k)==f.placed&&s.isAbilityInActivePreset(k,f.i.getSkill(),MODE);
    }
    private static boolean valid(Cast f){
        return ACTIVE.get()==f&&!f.foreign&&castScene(f.h)&&learned(f.h.a,f.i)&&slot(f)
            &&TensuraStorages.getExistenceFrom(f.h.a)==f.energy;
    }
    private static boolean live(Cast f){return f.authorized&&f.entered&&valid(f);}
    private static boolean roster(BladeTigerEntity a,List<LivingEntity> roster){
        return roster!=null&&roster.size()==1&&roster.getFirst()==a;
    }
    // The evolved input can append a party Melody when calm. Require its native damage
    // callback to have recorded this very combat tick. Never initialize a stage on demand.
    private static boolean battleAria(Hit h,ManasSkillInstance i){
        if(!PERSEPHONE.equals(i.getSkillId()))return true;
        var active=dev.tensura.aci.mixin.ScopedConcertoAriaMixins.Stages.aci$stages().get(h.a.getUUID());
        if(!(active instanceof BattleStage stage)||stage.aci$performer()!=h.a||stage.aci$fever()||
            stage.aci$lastCombat()!=h.at||StockCastOwnership.blocksAci(h.foe))return false;
        var config=com.github.hvnbael.trnightmare.config.ability.skill.PersephoneConfig.get();
        return config!=null&&config.melody!=null&&config.melody.calmSeconds==30;
    }
    private static boolean cast(Hit h){
        var a=h.a;var i=ownedSkill(a);var ability=TensuraStorages.getAbilityFrom(a);
        if(!willing(a,i)||!battleAria(h,i)||WINDOWS.containsKey(a)||WINDOWS.size()>=LIMIT||ability==null||ability.isAbilityInActivePreset(i.getSkill()))return false;
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return false;
        return plan.perform(a,i,MODE,()->{
            var s=TensuraStorages.getAbilityFrom(a);var e=TensuraStorages.getExistenceFrom(a);int k=plan.index();
            if(s==null||s.getActivePreset()!=plan.preset()||e==null||!castScene(h)||!willing(a,i)
                ||!Double.isFinite(e.getMagicule())||e.getMagicule()<COST||!Double.isFinite(e.getAura())||e.getAura()<0D)return false;
            var v=s.getAbilitySlots(plan.preset());if(k<0||k>=v.size())return false;
            var f=new Cast(h,i,plan,v.get(k),e);ACTIVE.set(f);
            try{
                if(!valid(f))return false;
                var q=Changeable.of(i);
                if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(q,a,k,MODE).isFalse()||q.get()!=i||!valid(f)
                    ||!willing(a,i)||f.mp!=e.getMagicule()||f.aura!=e.getAura())return false;
                f.authorized=true;
                i.onPressed(a,k,MODE);
                if(!live(f)||!f.paid||!f.nativeRoster||!f.bonus||!f.deadline||!f.singing||!f.cooled
                    ||!actualBuff(f,true)||e.getMagicule()!=f.mp-COST||e.getAura()!=f.aura)return false;
                f.committed=true;WINDOWS.put(a,f);
                return true;
            }catch(Decline denied){return false;}
            finally{if(!f.committed)clearOwn(f);ACTIVE.remove();}
        });
    }
    public static void press(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.h.a!=a||f.i!=i){stock.run();return;}
        if(!f.authorized||f.entered||!valid(f)||!battleAria(f.h,i)||key!=f.slot.index()||mode!=MODE||!willing(f.h.a,i))return;
        f.entered=true;stock.run();
    }
    public static boolean mode(ManasSkillInstance i,LivingEntity a,ServerLevel w,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.h.a!=a||f.i!=i)return stock.getAsBoolean();
        if(f.modeEntered||w!=f.h.w||!live(f)||!battleAria(f.h,i)||!willing(f.h.a,i))return false;
        f.modeEntered=true;return stock.getAsBoolean();
    }
    public static boolean charge(LivingEntity a,double aura,double mp,Supplier<List<LivingEntity>> nativeAllies,
              Map<?,?> buffs,Map<?,?> singers,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!f.modeEntered||f.h.a!=a)return stock.getAsBoolean();
        if(f.asked||!live(f)||!willing(f.h.a,f.i)||aura!=0D||mp!=COST||f.mp!=f.energy.getMagicule()||f.aura!=f.energy.getAura())return true;
        f.asked=true;f.buffs=buffs;f.singers=singers;
        if(!vacant(f)||!roster(f.h.a,nativeAllies.get())||!live(f)||!vacant(f))return true;
        f.paying=true;
        try{return stock.getAsBoolean()||!f.paid||f.energy.getMagicule()!=f.mp-COST||f.energy.getAura()!=f.aura;}
        catch(Decline ignored){return true;}
        finally{f.paying=false;}
    }
    public static void debit(LivingEntity a,IExistence e,double value,boolean mp,double aura,double cost,Runnable stock){
        var f=ACTIVE.get();if(f==null||!f.paying||f.h.a!=a){stock.run();return;}
        if(!live(f)||!vacant(f)||e!=f.energy||aura!=0D||cost!=COST||f.mp!=e.getMagicule()||f.aura!=e.getAura())throw new Decline();
        if(mp){
            if(f.paid||!f.auraNeutral||value!=f.mp-COST)throw new Decline();
            stock.run();f.paid=e.getMagicule()==value;
        }else{
            if(f.auraNeutral||value!=f.aura)throw new Decline();
            stock.run();f.auraNeutral=e.getAura()==value;
        }
    }
    public static int authorizedSong(LivingEntity a,ServerLevel w,IntSupplier stock){
        var f=ACTIVE.get();if(f==null||f.h.a!=a)return stock.getAsInt();
        if(f.waitingSongs||!f.modeEntered||!f.paid||!live(f)||f.h.w!=w||!vacant(f))throw new Decline();
        f.waitingSongs=true;
        try{return stock.getAsInt();}finally{f.waitingSongs=false;}
    }
    public static int song(LivingEntity a,ServerLevel w,IntSupplier stock){
        var previous=SONG.get();var f=ACTIVE.get();
        if(f!=null&&f.h.a==a&&(!f.waitingSongs||previous!=null||!live(f)||w!=f.h.w))throw new Decline();
        SONG.set(a);
        try{return stock.getAsInt();}finally{if(previous==null)SONG.remove();else SONG.set(previous);}
    }
    private static Cast activeSong(LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.waitingSongs&&f.h.a==a&&SONG.get()==a?f:null;
    }
    public static List<LivingEntity> allies(LivingEntity a,Supplier<List<LivingEntity>> stock){
        var f=activeSong(a);var list=stock.get();
        if(f!=null){
            if(f.nativeRoster||!live(f)||!vacant(f)||!roster(f.h.a,list))throw new Decline();
            f.nativeRoster=true;
        }
        return list;
    }
    public static long readDeadline(Object value,LivingEntity source,java.util.function.LongSupplier stock){
        // This is the first ariaUntil read inside Aria itself, never the shared buff() or singer() helpers.
        if(!(value instanceof Buff b))return stock.getAsLong();
        var a=b.aci$body();var f=activeSong(source);
        if(f==null){
            if(a instanceof BladeTigerEntity actor){
                var p=WINDOWS.get(actor);
                if(p!=null&&p.buff==b&&windowOwnsBuff(p))clearOwn(p);
                var pending=ACTIVE.get();
                if(pending!=null&&pending.h.a==actor){
                    clearOwn(pending);pending.foreign=true;
                }
            }
            return stock.getAsLong();
        }
        if(a!=source||!f.nativeRoster||!live(f)||f.buff!=null||f.buffs.get(a.getUUID())!=b
            ||b.aci$ariaBonus()!=0D||b.aci$ariaUntil()!=0L)throw new Decline();
        f.buff=b;return stock.getAsLong();
    }
    public static void bonus(Object b,double n,Runnable stock,LivingEntity a){
        var f=activeSong(a);if(f==null){stock.run();return;}
        if(!live(f)||f.bonus||b!=f.buff||!actualBuff(f,false)||n!=BONUS)throw new Decline();
        stock.run();f.bonus=f.buff.aci$ariaBonus()==BONUS;if(!f.bonus)throw new Decline();
    }
    public static void deadline(Object b,long n,Runnable stock,LivingEntity a){
        var f=activeSong(a);if(f==null){stock.run();return;}
        if(!live(f)||f.deadline||!f.bonus||b!=f.buff||!actualBuff(f,false)||n!=f.until)throw new Decline();
        stock.run();f.deadline=actualBuff(f,true);if(!f.deadline)throw new Decline();
    }
    public static void sing(Object singer,long n,Runnable stock,LivingEntity a){
        var f=activeSong(a);if(f==null){stock.run();return;}
        if(!live(f)||!f.deadline||!actualBuff(f,true)||f.singing||!(singer instanceof Singer r)
            ||f.singers.get(a.getUUID())!=r||!quietSinger(r,a,f.h.at)||n!=f.until)throw new Decline();
        f.singer=r;f.priorSing=r.aci$singUntil();
        stock.run();f.singing=r.aci$singUntil()==f.until;if(!f.singing)throw new Decline();
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,Runnable stock,LivingEntity a){
        var f=ACTIVE.get();if(f==null||f.i!=i||f.h.a!=a){stock.run();return;}
        if(!live(f)||f.cooled||!f.singing||!actualBuff(f,true)||seconds!=CD||mode!=MODE)throw new Decline();
        stock.run();f.cooled=i.onCoolDown(mode);
    }
    public static void incoming(LivingIncomingDamageEvent e,Runnable stock){
        var last=READ.get();READ.set(new Read(e));
        try{stock.run();}finally{if(last==null)READ.remove();else READ.set(last);}
    }
    private static boolean original(Cast f,LivingIncomingDamageEvent e){
        var h=HIT.get();
        return h!=null&&!h.inbound&&h.a==f.h.a&&h.foe==f.h.foe&&h.w==f.h.w&&h.at==h.w.getGameTime()
            &&h.foe==e.getEntity()&&h.source==e.getSource()&&physical(h.a,h.source)&&!e.isCanceled()&&open(f);
    }
    public static Object read(Map<?,?> map,Object key,LivingIncomingDamageEvent e,Supplier<Object> stock){
        Object b=stock.get();var actor=e.getSource().getEntity();
        if(!(actor instanceof BladeTigerEntity a))return b;
        var f=WINDOWS.get(a);var pending=ACTIVE.get();
        if(pending!=null&&pending.h.a==a&&pending.buffs==map&&pending.buff!=null&&pending.buff==b)return null;
        if(f==null||f.buffs!=map||f.buff==null||f.buff!=b||!a.getUUID().equals(key))return b;
        var r=READ.get();float amount=e.getAmount();
        if(r==null||r.event!=e||r.owner!=null||!Float.isFinite(amount)||amount<=0F||!original(f,e))return null;
        r.owner=f;r.original=amount;return b;
    }
    public static void scalar(LivingIncomingDamageEvent e,float amount,Runnable stock){
        var r=READ.get();if(r==null||r.owner==null||r.event!=e){stock.run();return;}
        if(!r.applied&&original(r.owner,e)&&e.getAmount()==r.original
            &&Float.isFinite(amount)&&amount==(float)((double)r.original*(1D+BONUS))){
            r.applied=true;stock.run();
        }
    }
    static void tick(EntityTickEvent.Post e){
        if(e.getEntity() instanceof BladeTigerEntity a){
            var f=WINDOWS.get(a);if(f!=null&&!open(f))clearOwn(f);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(WINDOWS.values()))
            if(f.h.w==w&&(e.getEntity()==f.h.a||e.getEntity()==f.h.foe))clearOwn(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(WINDOWS.values()))if(f.h.w.getServer()==e.getServer())clearOwn(f);
    }
    private ScopedConcertoAria(){}
}
