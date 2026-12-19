package dev.tensura.aci;
public final class AddonPressLanesTest {
    public static void main(String[] args) {
        check(AddonPressLanes.boundedEnding(44,44));
        check(AddonPressLanes.boundedEnding(128,1200));
        check(!AddonPressLanes.boundedEnding(0,44));
        check(!AddonPressLanes.boundedEnding(129,44));
        check(!AddonPressLanes.boundedEnding(44,0));
        check(AddonPressLanes.boundedMithril(1200,3,5));
        check(AddonPressLanes.boundedMithril(3600,8,8));
        check(!AddonPressLanes.boundedMithril(3601,3,5));
        check(!AddonPressLanes.boundedMithril(1200,0,5));
        check(!AddonPressLanes.boundedMithril(1200,3,9));
        System.out.println("AddonPressLanesTest: 10 assertions passed");
    }
    private static void check(boolean test){if(!test)throw new AssertionError();}
}
