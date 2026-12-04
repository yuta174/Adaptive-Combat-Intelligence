package net.neoforged.bus.api;
public interface IEventBus {<T> void addListener(java.util.function.Consumer<T> listener); <T> void addListener(EventPriority p,java.util.function.Consumer<T> listener);}
