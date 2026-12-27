package de.photon.anticheataddition.util.datastructure.batch;

import com.google.common.base.Preconditions;
import com.google.common.eventbus.EventBus;
import de.photon.anticheataddition.user.User;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Arrays;
import java.util.List;

/**
 * A thread safe class to save up a certain amount to elements which are then processed by {@link BatchProcessor}s.
 */
public class Batch<T>
{
    @NotNull private final EventBus eventBus;
    @NotNull private final User user;
    @NotNull private final T[] values;

    private int index = 0;
    private T lastAdded;

    @SuppressWarnings("unchecked") // The private array only stores T values and never escapes.
    public Batch(EventBus eventBus, User user, int capacity)
    {
        Preconditions.checkArgument(capacity > 0, "Invalid batch size specified.");
        this.eventBus = Preconditions.checkNotNull(eventBus, "Tried to create batch with null EventBus.");
        this.user = Preconditions.checkNotNull(user, "Tried to create batch with null user.");
        this.values = (T[]) new Object[capacity];
    }

    public Batch(EventBus eventBus, User user, int capacity, T dummyLastAdded)
    {
        this(eventBus, user, capacity);
        this.lastAdded = Preconditions.checkNotNull(dummyLastAdded, "Tried to create batch with null dummy.");
    }

    /**
     * This will add a datapoint to the {@link Batch}.
     */
    public synchronized void addDataPoint(T value)
    {
        Preconditions.checkNotNull(value, "Tried to add null value to batch");
        this.lastAdded = value;
        this.values[this.index++] = value;

        if (this.index >= this.values.length) {
            final var snapshot = new Snapshot<>(this);
            // A synchronous subscriber may add data to the next batch.
            this.clear();
            eventBus.post(snapshot);
        }
    }

    /**
     * Returns the last value added or the initial value, even after clearing the batch.
     *
     * @throws IllegalStateException if no initial value was supplied and no value has been added
     */
    @NotNull
    public synchronized T peekLastAdded()
    {
        Preconditions.checkState(lastAdded != null, "Batch has no previous value.");
        return lastAdded;
    }

    /**
     * Releases buffered values while preserving {@link #peekLastAdded()}.
     */
    public synchronized void clear()
    {
        Arrays.fill(values, 0, index, null);
        this.index = 0;
    }

    /**
     * Represents a snapshot of a {@link Batch}, e.g. for broadcasting.
     */
    public record Snapshot<T>(@NotNull User user, @NotNull @Unmodifiable List<T> values)
    {
        public Snapshot(User user, List<T> values)
        {
            this.user = user;
            this.values = List.copyOf(values);
        }

        public Snapshot(@NotNull Batch<T> batch)
        {
            this(batch.user, List.of(batch.values));
        }
    }
}