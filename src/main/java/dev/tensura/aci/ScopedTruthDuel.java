package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.TruthConfig;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.human.DwarfEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.Difficulty;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Truth's actual NPC auto-accept duel lease, never the player question or preset domain. */
public final class ScopedTruthDuel {
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.unique.TruthSkill";
    public static final String HELP="com.github.hvnbael.trnightmare.ability.skill.unique.TruthHelper";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:truth");
    private static final int MODE=0, CD=60,TICKS=1200,PUNISH=200,AMP=2;
    private static final double RANGE=16D,LEASH=32D,CHAT=48D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    public interface BondRead {UUID aci$holder();boolean aci$duel();long aci$until();}
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final class Duel {
        final DwarfEntity a;final Zombie t;final ManasSkillInstance i;final NativeSlot slot;
        final ServerLevel w;final long birth;final Map<UUID,?> bonds,questions;AbilitySlot placed;
        Object nativeBond;MobEffectInstance penalty;
        boolean pressing,authorized,checkedCost,asked,picking,put,inSetter,entered,assigned,finished,cooldown,judge,applied,revoked;
        int setterDepth;
        Duel(DwarfEntity a,Zombie t,ManasSkillInstance i,NativeSlot slot,Map<UUID,?> bonds,Map<UUID,?> questions){
            this.a=a;this.t=t;this.i=i;this.slot=slot;this.bonds=bonds;this.questions=questions;
            w=(ServerLevel)a.level();birth=w.getGameTime();
        }
    }
    private static final Map<Object,Duel> OWNED=new IdentityHashMap<>();
    private static final ThreadLocal<Duel> PRESS=new ThreadLocal<>(),JUDGE=new ThreadLocal<>();
    private static final class NativeTick{final MinecraftServer server;Object row;NativeTick(MinecraftServer server){this.server=server;}}
    private static final ThreadLocal<NativeTick> TICK=new ThreadLocal<>();
    public static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedTruthDuel&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean config(){
        var c=TruthConfig.get();
        return c.questionRange==RANGE&&c.questionCost==0D&&c.questionCooldown==CD&&c.duelTicks==TICKS&&c.duelLeash==LEASH
            &&c.punishTicks==PUNISH&&c.petrifyLevel==AMP;
    }
    private static boolean learns(DwarfEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=1||!SKILL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof TensuraSkill sk)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null
            ||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||!sk.canLearnSkill(i,a)||sk.getMagiculeCost(a,i,MODE)!=0D||sk.getAuraCost(a,i,MODE)!=0D)return false;
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getOwner()==a&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty();
    }
    private static boolean custody(DwarfEntity a,Zombie t,ManasSkillInstance i,ServerLevel w){
        return enabled()&&w.getServer().isSameThread()&&a.getClass()==DwarfEntity.class&&t.getClass()==Zombie.class
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()
            &&w.getDifficulty()!=Difficulty.HARD&&w.hasChunkAt(a.blockPosition())&&w.hasChunkAt(t.blockPosition())
            &&w.getWorldBorder().isWithinBounds(a.getBoundingBox())&&w.getWorldBorder().isWithinBounds(t.getBoundingBox())
            &&!a.isInLiquid()&&!t.isInLiquid()&&!t.isOnFire()&&!t.isBaby()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&t.getMainHandItem().isEmpty()&&t.getOffhandItem().isEmpty()&&!t.canPickUpLoot()
            &&!a.isInvulnerable()&&!t.isInvulnerable()&&a.shouldDoGuarding()&&a.canAttack(t)&&t.canAttack(a)
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&!a.isTame()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()&&!a.isBaby()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.hasInfiniteMaterials()&&!Combat.operatorDisabled(a)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!AstralLightHelper.hasDirectiveImprint(a)&&!AstralLightHelper.hasDeepStorage(a)&&AstralLightHelper.getDirectiveSlot(a)==null
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<=CHAT*CHAT||p.distanceToSqr(t)<=CHAT*CHAT)
            &&learns(a,i)&&config();
    }
    private static boolean same(Duel f){
        return !f.revoked&&custody(f.a,f.t,f.i,f.w)
            &&(f.a.getTarget()==null||f.a.getTarget()==f.t)&&(f.t.getTarget()==null||f.t.getTarget()==f.a);
    }
    private static boolean aim(DwarfEntity a,Zombie t,ServerLevel w){
        if(a.getTarget()!=t||!a.hasLineOfSight(t)||a.distanceToSqr(t)>RANGE*RANGE)return false;
        var eye=a.getEyePosition();var end=eye.add(a.getViewVector(1F).scale(RANGE));
        if(!Double.isFinite(eye.x)||!Double.isFinite(eye.y)||!Double.isFinite(eye.z)
            ||!Double.isFinite(end.x)||!Double.isFinite(end.y)||!Double.isFinite(end.z))return false;
        var b=new AABB(eye,end).inflate(1D);
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean installed(Duel f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||s.getActivePreset()!=f.slot.preset()||f.placed==null)return false;
        var p=s.getAbilitySlots(f.slot.preset());int k=f.slot.index();
        return k>=0&&k<p.size()&&p.get(k)==f.placed&&s.isAbilityInActivePreset(k,f.i.getSkill(),MODE);
    }
    private static boolean casting(Duel f){
        return PRESS.get()==f&&f.pressing&&f.w.getGameTime()==f.birth&&same(f)&&aim(f.a,f.t,f.w)&&installed(f);
    }
    @SuppressWarnings("unchecked")
    private static void remove(Duel f){
        if(f.nativeBond==null)return;
        if(f.bonds.get(f.t.getUUID())==f.nativeBond)((Map<UUID,Object>)f.bonds).remove(f.t.getUUID());
        OWNED.remove(f.nativeBond,f);
    }
    public static void tick(Mob raw,Map<UUID,?> bonds,Map<UUID,?> questions){
        if(PRESS.get()!=null||OWNED.size()>=16||!enabled()||!(raw instanceof DwarfEntity a)||a.getClass()!=DwarfEntity.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||(a.tickCount+a.getId())%20!=0
            ||!(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class||t.getTarget()!=null
            ||bonds.containsKey(t.getUUID())||questions.containsKey(t.getUUID())||!a.shouldDoGuarding()
            ||!t.getActiveEffects().isEmpty())return;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(ID).orElse(null);
        if(!custody(a,t,i,w)||!aim(a,t,w)||i.onCoolDown(MODE)||ObjectSelectionHelper.getTargetingEntity(a,RANGE,false)!=t)return;
        var ability=TensuraStorages.getAbilityFrom(a);
        if(ability==null||ability.isAbilityInActivePreset(i.getSkill()))return;
        var plan=NativeSlot.choose(a,i,MODE,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return;
        var f=new Duel(a,t,i,plan,bonds,questions);
        PRESS.set(f);
        try{
            plan.perform(a,i,MODE,()->{
                var s=TensuraStorages.getAbilityFrom(a);
                if(s==null||s.getActivePreset()!=plan.preset())return false;
                var p=s.getAbilitySlots(plan.preset());int k=plan.index();
                if(k<0||k>=p.size())return false;
                f.placed=p.get(k);f.pressing=true;
                try{
                    if(!casting(f)||t.getTarget()!=null||bonds.containsKey(t.getUUID())||questions.containsKey(t.getUUID()))return false;
                    var choose=Changeable.of(i);
                    if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(choose,a,k,MODE).isFalse()||choose.get()!=i
                        ||!casting(f)||t.getTarget()!=null||bonds.containsKey(t.getUUID())||questions.containsKey(t.getUUID())
                        ||i.onCoolDown(MODE))return false;
                    f.authorized=true;
                    try{i.onPressed(a,k,MODE);}catch(Decline refused){return false;}
                    return f.finished&&f.cooldown;
                }finally{f.pressing=false;f.placed=null;}
            });
        }finally{
            if(!f.finished||!f.cooldown){f.revoked=true;remove(f);}
            PRESS.remove();
        }
    }
    public static boolean nativeCost(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.authorized||f.checkedCost||i!=f.i||mode!=MODE||!casting(f))return true;
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null)return true;
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(!Double.isFinite(mp)||!Double.isFinite(ap)||mp<0D||ap<0D||stock.getAsBoolean())return true;
        if(TensuraStorages.getExistenceFrom(a)!=ep||ep.getMagicule()!=mp||ep.getAura()!=ap||!casting(f))return true;
        f.checkedCost=true;return false;
    }
    public static boolean ask(LivingEntity a,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.authorized||!f.checkedCost||f.asked||!casting(f)||f.t.getTarget()!=null||f.bonds.containsKey(f.t.getUUID())||f.questions.containsKey(f.t.getUUID()))
            return false;
        f.asked=true;
        try{
            boolean accepted=stock.getAsBoolean();
            f.finished=accepted&&f.assigned&&casting(f)&&f.t.getTarget()==a&&f.nativeBond!=null&&f.bonds.get(f.t.getUUID())==f.nativeBond;
            return f.finished;
        }catch(Decline refused){return false;}
    }
    public static LivingEntity originalRay(LivingEntity a,double r,boolean b,Supplier<LivingEntity> stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.get();
        if(r!=RANGE||b||!f.asked||f.picking||!casting(f)||f.t.getTarget()!=null)return null;
        f.picking=true;
        var t=stock.get();
        return t==f.t&&casting(f)&&f.t.getTarget()==null?f.t:null;
    }
    public static Object put(Map<?,?> m,Object k,Object row,ServerLevel w,LivingEntity a,LivingEntity t,boolean duel,Supplier<Object> stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.get();
        if(f.put||!f.picking||!casting(f)||t!=f.t||w!=f.w||!duel||m!=f.bonds||!t.getUUID().equals(k)
            ||m.containsKey(k)||f.questions.containsKey(t.getUUID())||f.t.getTarget()!=null
            ||!(row instanceof BondRead record)||!record.aci$duel()||record.aci$until()!=f.birth+TICKS
            ||!f.a.getUUID().equals(record.aci$holder()))throw new Decline();
        f.put=true;
        var prev=stock.get();
        if(prev!=null||m.get(k)!=row)throw new Decline();
        f.nativeBond=row;OWNED.put(row,f);return null;
    }
    public static void assign(Mob t,LivingEntity a,Runnable stock){
        var f=PRESS.get();if(f==null||f.a!=a){stock.run();return;}
        if(t!=f.t||f.inSetter||!f.put||!casting(f)||f.nativeBond==null||f.bonds.get(f.t.getUUID())!=f.nativeBond||t.getTarget()!=null)
            throw new Decline();
        f.inSetter=true;try{stock.run();}finally{f.inSetter=false;}
        if(!f.assigned||t.getTarget()!=a)throw new Decline();
    }
    public static void setter(Mob t,LivingEntity requested,Runnable stock){
        var f=PRESS.get();if(f==null||!f.inSetter||f.t!=t){stock.run();return;}
        if(f.setterDepth==0){
            if(f.entered||requested!=f.a||!casting(f)||t.getTarget()!=null)throw new Decline();
            f.entered=true;f.setterDepth=1;try{stock.run();}finally{f.setterDepth=0;}
        }else{
            ++f.setterDepth;try{stock.run();}finally{--f.setterDepth;}
        }
    }
    public static void targetWrite(Mob t,LivingEntity requested,LivingEntity actual,Runnable stock){
        var f=PRESS.get();if(f==null||!f.inSetter||f.t!=t||f.setterDepth!=1){stock.run();return;}
        if(requested!=f.a||actual!=f.a||f.assigned||!casting(f)||t.getTarget()!=null||f.bonds.get(t.getUUID())!=f.nativeBond)return;
        stock.run();f.assigned=t.getTarget()==actual;
    }
    public static void cooldown(ManasSkillInstance i,LivingEntity a,int seconds,int mode,Runnable stock){
        var f=PRESS.get();if(f==null||f.i!=i||f.a!=a){stock.run();return;}
        if(!f.finished||!casting(f)||f.cooldown||seconds!=CD||mode!=MODE||i.onCoolDown(MODE))throw new Decline();
        stock.run();f.cooldown=i.onCoolDown(MODE);
    }
    public static boolean mastery(ManasSkillInstance i,LivingEntity a){
        var f=PRESS.get();return f==null||f.i!=i||f.a!=a||f.finished&&f.cooldown&&casting(f);
    }
    public static void nativeTick(MinecraftServer s,Runnable stock){
        var previous=TICK.get();
        for(var f:java.util.List.copyOf(OWNED.values()))
            if(f.w.getServer()==s&&(f.bonds.get(f.t.getUUID())!=f.nativeBond||!same(f))){
                f.revoked=true;remove(f);
            }
        TICK.set(new NativeTick(s));
        try{stock.run();}finally{
            for(var f:java.util.List.copyOf(OWNED.values()))
                if(f.w.getServer()==s&&f.bonds.get(f.t.getUUID())!=f.nativeBond)OWNED.remove(f.nativeBond,f);
            if(previous==null)TICK.remove();else TICK.set(previous);
        }
    }
    public static Object nativeEntry(Object row){
        var n=TICK.get();
        if(n!=null)n.row=row instanceof Map.Entry<?,?> e?e.getValue():null;
        return row;
    }
    public static void judge(LivingEntity a,LivingEntity t,String why,TruthConfig c,Runnable stock){
        var n=TICK.get();var f=n==null?null:OWNED.get(n.row);
        if(f==null){stock.run();return;}
        OWNED.remove(f.nativeBond,f);
        if(f.a!=a||f.t!=t||n.server!=f.w.getServer()||!f.finished||!f.cooldown||f.judge||!same(f)
            ||f.bonds.containsKey(t.getUUID())||f.w.getGameTime()>f.birth+TICKS||t.distanceTo(a)<=LEASH
            ||!"trnightmare.truth.judged.fled".equals(why)||c.punishTicks!=PUNISH||c.petrifyLevel!=AMP
            ||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PETRIFICATION))||JUDGE.get()!=null)return;
        f.judge=true;JUDGE.set(f);
        try{stock.run();}finally{JUDGE.remove();}
    }
    static boolean penaltyOwner(Object o){return o instanceof Duel;}
    public static boolean petrify(LivingEntity t,MobEffectInstance effect,BooleanSupplier stock){
        var f=JUDGE.get();if(f==null)return stock.getAsBoolean();
        if(f.t!=t||f.penalty!=null||!f.judge||!same(f)||t.distanceTo(f.a)<=LEASH||f.bonds.containsKey(t.getUUID())
            ||!effect.is(TensuraMobEffects.getReference(TensuraMobEffects.PETRIFICATION))||effect.getAmplifier()!=AMP
            ||effect.getDuration()!=PUNISH)return false;
        f.penalty=effect;
        if(effect.isAmbient()||!effect.isVisible()||!effect.showIcon()
            ||!(effect instanceof TensuraMobEffectInstance meta)||meta.tensura$getSource()!=null||meta.tensura$getSourceAbility()!=null||t.hasEffect(effect.getEffect()))return false;
        f.applied=ScopedNativeFrost.install(f,f.a,f.t,t,effect,null,PUNISH,false,()->same(f)&&f.judge
            &&(f.applied||t.distanceTo(f.a)>LEASH&&!f.bonds.containsKey(t.getUUID())),stock);
        return f.applied;
    }
    public static void stopped(ServerStoppedEvent e){stop(e.getServer());}
    private static void stop(MinecraftServer s){
        for(var f:java.util.List.copyOf(OWNED.values()))if(f.w.getServer()==s){f.revoked=true;remove(f);}
    }
    private ScopedTruthDuel(){}
}
