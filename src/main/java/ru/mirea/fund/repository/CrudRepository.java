package ru.mirea.fund.repository;

import java.util.List;
import java.util.Optional;

public interface CrudRepository<T> {

    int save(T entity);

    List<T> findAll();

    Optional<T> findById(int id);

    void update(T entity);

    void delete(int id);
}
