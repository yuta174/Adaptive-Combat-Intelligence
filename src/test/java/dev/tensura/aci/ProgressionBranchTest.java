package dev.tensura.aci;

import java.util.List;
import java.util.Objects;

public final class ProgressionBranchTest {
    public static void main(String[] args) {
        equal(Progression.selectReady(List.<String>of(),"native"),null);
        equal(Progression.selectReady(List.of("only"),"not-ready"),"only");
        equal(Progression.selectReady(List.of("a","b"),"b"),"b");
        equal(Progression.selectReady(List.of("a","b"),"not-ready"),null);
        equal(Progression.selectReady(List.of("a","b"),null),null);
        System.out.println("5 progression branch policy checks passed");
    }

    private static void equal(Object actual,Object expected) {
        if (!Objects.equals(actual,expected)) throw new AssertionError(actual + " != " + expected);
    }
}
