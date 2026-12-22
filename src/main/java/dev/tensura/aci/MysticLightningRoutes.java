package dev.tensura.aci;
import java.lang.reflect.Field;
import java.util.Optional;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

public final class MysticLightningRoutes {
    public static final String D="io.github.Memoires.mysticism.ability.skill.intrinsic.DischargeSkill",
        N="io.github.Memoires.mysticism.ability.skill.intrinsic.DissonanceSkill",
        Z="io.github.Memoires.mysticism.ability.skill.unique.ZekromSkill";
    public interface Hook {}
    enum Lane {
        DISCHARGE("discharge",D,1,1000,15,3,2,5,5,24,false,"magiculeCost","boltDamage","boltRange","cooldown","selectionRange"),
        DISSONANCE("dissonance",N,1,10000,30,5,2,5,5,4,true,"magiculeCost","boltDamage","boltRange","cooldown","selectionRange","radius"),
        ZEKROM("zekrom",Z,4,800,150,7.5F,8,20,10,24,false,
            "boltStrikeMPCost","boltStrikeDamage","boltStrikeRadius","boltStrikeCooldown","boltStrikeCooldownMastered","boltStrikeAdditionalVisual");
        final String id,type;final int modes,visual,cd,masterCd,reach;
        final double mp;final float damage,radius;final boolean area;final String[] fields;
        Lane(String id,String type,int modes,double mp,float damage,float radius,int visual,int cd,int masterCd,int reach,boolean area,String... fields){
            this.id="mysticism:"+id;this.type=type;this.modes=modes;this.mp=mp;this.damage=damage;this.radius=radius;
            this.visual=visual;this.cd=cd;this.masterCd=masterCd;this.reach=reach;this.area=area;this.fields=fields;
        }
        double expected(int at){return switch(at){case 0->mp;case 1->damage;case 2->radius;case 3->cd;case 4->this==ZEKROM?masterCd:30;case 5->this==ZEKROM?visual:5;default->Double.NaN;};}
    }
    private record Config(Field conf,Field[] fields){}
    private static final ClassValue<Optional<Config>> CONFIG=new ClassValue<>(){
        protected Optional<Config> computeValue(Class<?> type){
            for(var r:Lane.values())if(r.type.equals(type.getName()))try{
                var f=type.getDeclaredField("CONFIG");if(!f.trySetAccessible())return Optional.empty();
                var fs=new Field[r.fields.length];for(int i=0;i<fs.length;i++)fs[i]=f.getType().getField(r.fields[i]);
                return Optional.of(new Config(f,fs));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return Optional.empty();}
            return Optional.empty();
        }
    };
    static Lane lane(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!"mysticism".equals(i.getSkillId().getNamespace())||!(i.getSkill() instanceof Hook)
            ||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.mysticLightningBolts
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair())return null;
        for(var r:Lane.values())if(r.modes==i.getModes()&&r.id.equals(i.getSkillId().toString())&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    static boolean config(Mob a,ManasSkillInstance i,Lane r){
        if(lane(i)!=r||!(i.getSkill() instanceof TensuraSkill skill)||skill.getMagiculeCost(a,i,0)!=r.mp||skill.getAuraCost(a,i,0)!=0D)return false;
        try{
            var c=CONFIG.get(i.getSkill().getClass()).orElse(null);if(c==null)return false;
            var v=c.conf().get(null);if(v==null)return false;
            for(int n=0;n<c.fields().length;n++)if(!(c.fields()[n].get(v) instanceof Number value)||value.doubleValue()!=r.expected(n))return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)
        &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(r==null||a.getClass()!=Zombie.class||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||AddonPressLanes.opponent(a,i)!=t||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||a.distanceToSqr(t)>r.reach*r.reach
            ||!a.hasLineOfSight(t)||foe.getTarget()!=a||a.isBaby()||a.isNoAi()||a.isSleeping()||a.isVehicle()||a.isUsingItem()||a.isInWaterOrBubble()||t.isInWaterOrBubble()||!t.isPickable()||t.isInvulnerable()
            ||w.getNearestPlayer(a,32)!=null||w.getNearestPlayer(t,32)!=null||!config(a,i,r))return false;
        return loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(r.radius+1D));
    }
    static boolean ready(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(!live(a,t,i,r)||i.isTemporarySkill()||i.isToggled()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a)||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())
            &&ep.getMagicule()>=r.mp+Math.max(1D,max*.10);
    }
    static boolean selection(Mob a,LivingEntity t,Lane r){
        if(!(a.level() instanceof ServerLevel w))return false;
        if(r.area){var box=a.getBoundingBox().inflate(5D);return loaded(w,box)&&box.intersects(t.getBoundingBox())&&t.isAlive();}
        var from=a.getEyePosition();var to=from.add(a.getViewVector(1F).scale(30D));
        return loaded(w,new AABB(from,to).inflate(1D))&&ObjectSelectionHelper.getTargetingEntity(a,30D,false,false)==t;
    }
    private MysticLightningRoutes(){}
}
