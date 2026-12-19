package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.space.ShrinkMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.monster.WingedCatEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Low-cover evasion using native Shrink. Never moves the cat or changes projectile collision/damage. */
public final class WingedCatCover {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:shrink");
    static final ResourceLocation MODIFIER=ResourceLocation.parse("tensura:shrink");
    private static final double RANGE=9, COST=300, SCALE=.2;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,0,89,false,true,
        (a,i)->RANGE,(a,i,r)->a.getTarget(),(a,t,i)->t instanceof Skeleton k&&candidate(a,k,i),t->null);
    private static final Map<Mob,Threat> HIT=new WeakHashMap<>();
    private static final Map<Mob,Long> USED=new WeakHashMap<>();
    private static final ThreadLocal<Scope> OPEN=new ThreadLocal<>();
    private record Threat(WeakReference<Skeleton> foe,long time){}
    private static final class Scope {
        final Mob actor;final Skeleton foe;final ManasSkillInstance skill;final BlockPos cover;
        boolean claimed,checked,paid;
        Scope(Mob a,Skeleton t,ManasSkillInstance i,BlockPos b){actor=a;foe=t;skill=i;cover=b;}
    }
    private WingedCatCover(){}
    static boolean shape(ManasSkillInstance i){
        return Settings.wingedCatCover&&i!=null&&ID.equals(i.getSkillId())
            &&i.getSkill().getClass()==ShrinkMagic.class&&i.getModes()==1;
    }
    static boolean shrunk(Mob a){
        var s=a.getAttribute(Attributes.SCALE);return s!=null&&s.getModifier(MODIFIER)!=null;
    }
    static void wounded(LivingDamageEvent.Post e){
        if(!Settings.wingedCatCover||e.getNewDamage()<=0||e.getEntity().getClass()!=WingedCatEntity.class
            ||!(e.getEntity() instanceof WingedCatEntity a)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!(e.getSource().getDirectEntity() instanceof Arrow arrow)||arrow.getClass()!=Arrow.class
            ||!(arrow.getOwner() instanceof Skeleton k)||k.getClass()!=Skeleton.class||e.getSource().getEntity()!=k
            ||a.getTarget()!=k||k.getTarget()!=a)return;
        HIT.put(a,new Threat(new WeakReference<>(k),l.getGameTime()));
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        var cfg=ConfigRegistry.getConfig(SpiritualMagicConfig.class).Shrink;
        var s=(ShrinkMagic)i.getSkill();
        return cfg.castTime==60&&cfg.shrinkDuration==60&&cfg.shrinkSize==.2F&&cfg.fragilityLevel==5
            &&s.getCastingTime(i,a)==60&&s.getMagiculeCost(a,i,0)==COST&&s.getAuraCost(a,i,0)==0;
    }
    private static boolean base(Mob a,Skeleton t,ManasSkillInstance i){
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||a.getClass()!=WingedCatEntity.class||t.getClass()!=Skeleton.class
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString().equals("tensura:winged_cat")
            ||!(a.level() instanceof ServerLevel l)||t.level()!=l||!l.getServer().isSameThread()
            ||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||a.isBaby()||!a.onGround()||a.isSleeping()||a.isPassenger()
            ||a.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||a.isInWaterOrRain()||a.isOnFire()||a.isInLava()
            ||!t.isAlive()||t.isNoAi()||!t.onGround()||t.isInWaterOrBubble()||t.isBaby()
            ||!t.getMainHandItem().is(Items.BOW)&&!t.getOffhandItem().is(Items.BOW)
            ||a.distanceToSqr(t)<20.25||a.distanceToSqr(t)>RANGE*RANGE||Math.abs(a.getY()-t.getY())>.15
            ||a.getHealth()<a.getMaxHealth()*.3F||a.getHealth()>a.getMaxHealth()*.8F
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<144||p.distanceToSqr(t)<144)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a)||shrunk(a)
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FRAGILITY))||!tune(a,i))return false;
        var shot=HIT.get(a);long now=l.getGameTime();var used=USED.get(a);
        if(shot==null||shot.foe.get()!=t||now<shot.time||now-shot.time>160||used!=null&&shot.time<=used)return false;
        var b=SkillAPI.getSkillsFrom(a);var s=TensuraStorages.getSpiritFrom(a);var cat=(WingedCatEntity)a;
        var grade=s==null?null:s.getSpiritLevel(Element.SPACE);var nativeGrade=((ShrinkMagic)i.getSkill()).getLevel();
        return b!=null&&b.getSkill(ID).orElse(null)==i&&cat.getElemental()==Element.SPACE
            &&cat.getSpiritLevel().compareTo(nativeGrade)>=0&&(grade==null||grade.compareTo(nativeGrade)>=0);
    }
    private static boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return x!=null&&Double.isFinite(max)&&Double.isFinite(x.getMagicule())&&x.getMagicule()>=COST+Math.max(1,.1*max);
    }
    private static BlockHitResult ray(ServerLevel l,Skeleton foe,Vec3 to){
        return l.clip(new ClipContext(foe.getEyePosition(),to,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,foe));
    }
    static BlockPos cover(Mob a,Skeleton t){
        if(!(a.level() instanceof ServerLevel l)||!l.hasChunksAt(a.blockPosition().offset(-2,-1,-2),a.blockPosition().offset(2,2,2))
            ||!l.hasChunksAt(a.blockPosition(),t.blockPosition())||!l.getWorldBorder().isWithinBounds(a.getBoundingBox()))return null;
        var feet=a.blockPosition();var floor=l.getBlockState(feet.below());
        if(!floor.isFaceSturdy(l,feet.below(),Direction.UP)||!floor.getFluidState().isEmpty()
            ||Math.abs(a.getY()-feet.getY())>.035||!l.getBlockState(feet).isAir()
            ||!l.noCollision(a,a.getBoundingBox())||!l.getEntities(a,a.getBoundingBox().inflate(.12),e->e.isAlive()&&!e.isSpectator()).isEmpty()
            ||ray(l,t,a.getEyePosition()).getType()!=HitResult.Type.MISS)return null;
        double x=a.getX(),z=a.getZ(),y=a.getY()+a.getBbHeight()*SCALE+.08,w=a.getBbWidth()*SCALE/2+.05;
        var low=ray(l,t,new Vec3(x,y,z));var c=low.getBlockPos();
        if(low.getType()!=HitResult.Type.BLOCK||c.getY()!=feet.getY()||c.distManhattan(feet)!=1)return null;
        var block=l.getBlockState(c);
        if(!block.is(BlockTags.SLABS)||!(block.getBlock() instanceof SlabBlock)||block.getValue(SlabBlock.TYPE)!=SlabType.BOTTOM
            ||!block.getFluidState().isEmpty())return null;
        for(double dx:new double[]{-w,w})for(double dz:new double[]{-w,w}){
            var edge=ray(l,t,new Vec3(x+dx,y,z+dz));
            if(edge.getType()!=HitResult.Type.BLOCK||!edge.getBlockPos().equals(c))return null;
        }
        return c;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Skeleton t&&candidate(a,t,i);
    }
    private static boolean candidate(Mob a,Skeleton t,ManasSkillInstance i){return base(a,t,i)&&budget(a)&&cover(a,t)!=null;}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,Runnable nativeRelease){
        if(OPEN.get()!=null||!(t instanceof Skeleton k)||!candidate(a,k,i))return false;
        var f=new Scope(a,k,i,cover(a,k));if(f.cover==null)return false;
        var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule();OPEN.set(f);
        try{
            nativeRelease.run();
            return f.claimed&&f.paid&&shrunk(a);
        }finally{
            if(f.paid&&before>x.getMagicule())USED.put(a,a.level().getGameTime());
            OPEN.remove();
        }
    }
    private static boolean authorized(Scope s,LivingEntity a,ManasSkillInstance i,int mode){
        return a==s.actor&&i==s.skill&&mode==0&&candidate(s.actor,s.foe,i)&&s.cover.equals(cover(s.actor,s.foe));
    }
    public static boolean claim(LivingEntity a,ManasSkillInstance i,int ticks,int mode){
        var s=OPEN.get();if(s==null||a!=s.actor)return true;
        if(s.claimed||ticks<60||!authorized(s,a,i,mode))return false;
        s.claimed=true;return true;
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier n){
        var s=OPEN.get();if(s==null||a!=s.actor)return n.getAsBoolean();
        if(!s.claimed||s.checked||!authorized(s,a,i,mode))return true;
        s.checked=true;s.paid=!n.getAsBoolean();return !s.paid;
    }
}
