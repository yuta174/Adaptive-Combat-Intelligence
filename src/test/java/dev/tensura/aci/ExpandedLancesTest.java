package dev.tensura.aci;

public final class ExpandedLancesTest {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("Expanded lances "+(count+1));count++;}
    public static void main(String[] args){
        String ice="io.github.manasmods.tensura.ability.magic.aspectual.ice.IcicleLanceMagic";
        String lightning="io.github.manasmods.tensura.ability.magic.spiritual.wind.LightningLanceMagic";
        check(ProjectileSpells.addedLanceShape("tensura:icicle_lance",ice,2,"icicle_lance.shot"));
        check(ProjectileSpells.addedLanceShape("tensura:lightning_lance",lightning,1,null));
        check(!ProjectileSpells.addedLanceShape("other:lightning_lance",lightning,1,null));
        check(!ProjectileSpells.addedLanceShape("tensura:icicle_lance",lightning,2,"icicle_lance.shot"));
        check(!ProjectileSpells.addedLanceShape("tensura:lightning_lance",lightning,2,null));
        check(!ProjectileSpells.addedLanceShape("tensura:icicle_lance",ice,2,"another"));
        check(!ProjectileSpells.addedLanceShape("tensura:icicle_lance",ice,1,"icicle_lance.shot"));
        System.out.println("Prepared lance identity checks: "+count);
    }
}
