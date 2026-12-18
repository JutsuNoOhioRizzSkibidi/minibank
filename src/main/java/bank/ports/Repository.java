
package bank.ports;

import bank.domain.Identifiable;

public interface Repository<ID, T extends Identifiable<ID>>
        extends ReadRepository<ID, T>, WriteRepository<ID, T>{
    default void create(T value){
        if (value == null){
            throw new IllegalArgumentException("счет не может быть null");
        }
        if (existsById(value.getId())){
            throw new IllegalArgumentException("счет уже существует");
        }
        save(value);
    }
}