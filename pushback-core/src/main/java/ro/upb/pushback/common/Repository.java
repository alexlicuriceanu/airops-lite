package ro.upb.pushback.common;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * An in-memory collection of entities, looked up by their identifier.
 * Entities are kept in the order in which they were added.
 *
 * @param <K> the type of the identifiers
 * @param <T> the type of the entities
 */
public final class Repository<K, T extends Identifiable<K>> {

    private final String entityName;
    private final Map<K, T> entities = new LinkedHashMap<>();

    /**
     * @param entityName what the entities are called in error messages, such as "airport"
     */
    public Repository(String entityName) {
        this.entityName = Objects.requireNonNull(entityName, "entityName");
    }

    /**
     * @throws DuplicateEntityException if an entity with the same identifier is already stored
     */
    public void add(T entity) throws DuplicateEntityException {
        if (entities.putIfAbsent(entity.id(), entity) != null) {
            throw new DuplicateEntityException(entityName, entity.id());
        }
    }

    /**
     * @throws DuplicateEntityException if two entities share an identifier; those before the duplicate stay stored
     */
    public void addAll(Collection<? extends T> newEntities) throws DuplicateEntityException {
        for (T entity : newEntities) {
            add(entity);
        }
    }

    public Optional<T> find(K id) {
        return Optional.ofNullable(entities.get(id));
    }

    /**
     * @throws EntityNotFoundException if no entity has this identifier
     */
    public T require(K id) throws EntityNotFoundException {
        return find(id).orElseThrow(() -> new EntityNotFoundException(entityName, id));
    }

    /**
     * Returns a read-only view of all entities.
     */
    public Collection<T> all() {
        return Collections.unmodifiableCollection(entities.values());
    }

    public int size() {
        return entities.size();
    }
}
