package ro.upb.pushback.network;

/**
 * A flight of up to 1,500 km.
 */
public final class ShortHaul extends Flight {

    static final double MAX_DISTANCE_KM = 1_500;

    private static final int EU261_AMOUNT_EUROS = 250;

    ShortHaul(Builder builder) {
        super(builder);
    }

    @Override
    public int eu261AmountEuros() {
        return EU261_AMOUNT_EUROS;
    }
}
