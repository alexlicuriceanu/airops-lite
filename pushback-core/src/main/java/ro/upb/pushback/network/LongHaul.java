package ro.upb.pushback.network;

/**
 * A flight of more than 3,500 km.
 */
public final class LongHaul extends Flight {

    private static final int EU261_AMOUNT_EUROS = 600;
    private static final int EU261_AMOUNT_WITHIN_EU_EUROS = 400;

    LongHaul(Builder builder) {
        super(builder);
    }

    /**
     * Flights within the EU stay at the medium-haul amount, however long they are.
     */
    @Override
    public int eu261AmountEuros() {
        return route().isWithinEu() ? EU261_AMOUNT_WITHIN_EU_EUROS : EU261_AMOUNT_EUROS;
    }
}
