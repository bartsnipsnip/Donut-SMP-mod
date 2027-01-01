package com.donutprofit.model;

/**
 * A single buy order observed passively inside a manually opened /orders container.
 *
 * @param itemId          Registry identifier (e.g. "minecraft:emerald_block")
 * @param pricePerItem    Unit payout price per single item
 * @param remainingAmount Items still requested by this buy order
 * @param totalAmount     Original requested quantity (equals remainingAmount when unknown)
 * @param capturedAtMs    Epoch timestamp when the player viewed this listing
 * @param sourceLabel     Short label for tooltip transparency (e.g. "Orders GUI")
 */
public record OrderListing(
        String itemId,
        double pricePerItem,
        int remainingAmount,
        int totalAmount,
        long capturedAtMs,
        String sourceLabel
) {
    public boolean meetsVolume(int minVolume) {
        return remainingAmount >= minVolume;
    }

    /** Deduplication key so re-viewing the same listing updates its timestamp instead of duplicating. */
    public String fingerprint() {
        long roundedPrice = Math.round(pricePerItem * 100.0);
        return itemId + "|" + roundedPrice + "|" + remainingAmount;
    }
}
