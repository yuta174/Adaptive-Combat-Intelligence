package dev.tensura.aci;

/** Runtime-only history for one loaded actor, not saved or synchronized to clients. */
public interface StockClaimMemory {
    boolean aci$hasSeenStockClaim();
    void aci$rememberStockClaim();
}
