package repository;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Generic persistence contract for domain entities.
 * // OOP: Generics (Repository<T, ID>) and Collections
 */
public interface Repository<T, ID> {

    void saveAll(List<T> items) throws IOException;

    List<T> loadAll() throws IOException;

    Optional<T> findById(ID id) throws IOException;
}
