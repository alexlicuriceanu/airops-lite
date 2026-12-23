package airops.network;

import java.time.Duration;

/**
 * A flight of more than 3,500 km.
 */
public final class LongHaul extends Flight {

    private static final int EU261_AMOUNT_EUROS = 600;
    private static final int EU261_AMOUNT_WITHIN_EU_EUROS = 400;
    private static final Duration FULL_AMOUNT_FROM = Duration.ofHours(4);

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

    /**
     * Outside the EU, half the amount is enough if the flight arrives less than four hours late
     * (Article 7(2)(c), applied to delays by the Court of Justice in the Sturgeon case).
     */
    @Override
    public int eu261AmountEuros(Duration arrivalDelay) {
        boolean reduced = !route().isWithinEu() && arrivalDelay.compareTo(FULL_AMOUNT_FROM) < 0;
        return reduced ? eu261AmountEuros() / 2 : eu261AmountEuros();
    }
}
