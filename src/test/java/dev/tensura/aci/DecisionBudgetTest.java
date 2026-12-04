package dev.tensura.aci;

public final class DecisionBudgetTest {
    public static void main(String[] args) {
        var budget = new DecisionBudget(100);
        require(budget.take(100, 3, 500), "first decision");
        budget.recordDecision(100, 750_000);
        require(!budget.take(100, 3, 500), "elapsed cutoff");
        budget.recordHold(100, 100_000);
        require(budget.take(101, 1, 500), "new tick resets the budget");
        require(!budget.take(101, 1, 500), "hard decision count");
        require(budget.take(102, 3, 0), "time cutoff can be disabled");
        budget.recordDecision(102, 9_000_000);
        require(budget.take(102, 3, 0), "disabled time cutoff permits a second decision");
        var snapshot = budget.snapshot(102);
        require(snapshot.ticks() == 2 && snapshot.decisions() == 2 && snapshot.deferred() == 2,
            "active tick excluded from snapshot");
        require(snapshot.peakNanos() == 850_000 && snapshot.holds() == 1, "held and decision time tracked separately");
        require(budget.snapshot(303).decisions() == 0, "expired samples are ignored");
        System.out.println("Decision budget assertions passed: 9");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
