package interfaces;

import java.util.List;

/**
 * Generic interface for searching domain records by a text query.
 * // OOP: Generic Interface
 */
public interface Searchable<T> {

    List<T> search(String query);
}
