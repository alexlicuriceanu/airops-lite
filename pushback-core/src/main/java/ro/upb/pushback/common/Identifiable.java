package ro.upb.pushback.common;

/**
 * An entity with a unique, unchanging identifier.
 *
 * @param <K> the type of the identifier
 */
public interface Identifiable<K> {

    K id();
}
