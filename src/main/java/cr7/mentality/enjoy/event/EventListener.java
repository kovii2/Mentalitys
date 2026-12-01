package cr7.mentality.enjoy.event;


@FunctionalInterface
public interface EventListener<T extends Event> {
    void onEvent(T event);
}