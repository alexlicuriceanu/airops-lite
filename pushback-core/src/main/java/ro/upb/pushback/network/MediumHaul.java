package ro.upb.pushback.network;

/**
 * A flight of more than 1,500 km and up to 3,500 km.
 */
public final class MediumHaul extends Flight {

    static final double MAX_DISTANCE_KM = 3_500;

    private static final int EU261_AMOUNT_EUROS = 400;

    MediumHaul(Builder builder) {
        super(builder);
    }

    @Override
    public int eu261AmountEuros() {
        return EU261_AMOUNT_EUROS;
    }
}
