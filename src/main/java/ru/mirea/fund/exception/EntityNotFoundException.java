package ru.mirea.fund.exception;

public class EntityNotFoundException extends RuntimeException {

    public EntityNotFoundException(String entity, int id) {
        super(entity + " с ID " + id + " не найден(о)");
    }
}
