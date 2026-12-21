package de.photon.anticheataddition.util.protocol;

import com.github.retrooper.packetevents.event.*;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.google.common.base.Preconditions;
import de.photon.anticheataddition.AntiCheatAddition;
import de.photon.anticheataddition.modules.Module;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.util.log.Log;
import lombok.AccessLevel;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class PacketAdapterBuilder
{
    @NotNull private final Module module;
    @NotNull private final Set<PacketTypeCommon> types;

    private PacketListenerPriority priority = PacketListenerPriority.NORMAL;
    private BiConsumer<PacketReceiveEvent, User> onReceiving = null;
    private BiConsumer<PacketSendEvent, User> onSending = null;
    private Consumer<PacketReceiveEvent> onReceivingRaw = null;
    private Consumer<PacketSendEvent> onSendingRaw = null;

    public static boolean checkSync(@NotNull Callable<Boolean> task)
    {
        // Dummy timeout that will be caught in the method.
        return checkSync(-1, TimeUnit.NANOSECONDS, task);
    }

    /**
     * This method uses the {@link org.bukkit.scheduler.BukkitScheduler#callSyncMethod(Plugin, Callable)} method to calculate a certain boolean expression on the main server thread.
     * This is necessary for all potentially chunk-loading operations.
     *
     * @param task    the boolean expression to evaluate
     * @param timeout the timeout after which the calculation shall be stopped. Negative timeout will wait indefinitely.
     * @param unit    the {@link TimeUnit} for timeout.
     */
    public static boolean checkSync(long timeout, TimeUnit unit, @NotNull Callable<Boolean> task)
    {
        try {
            // If the timeout is smaller than or equal to 0, wait indefinitely.
            return timeout <= 0 ? Boolean.TRUE.equals(Bukkit.getScheduler().callSyncMethod(AntiCheatAddition.getInstance(), task).get()) : Boolean.TRUE.equals(Bukkit.getScheduler().callSyncMethod(AntiCheatAddition.getInstance(), task).get(timeout, unit));

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.error("Interrupted while waiting for synchronous calculations.", e);
        } catch (ExecutionException e) {
            Log.error("Unable to complete the synchronous calculations.", e);
        } catch (CancellationException ignored) {
            // The scheduler can cancel pending tasks during shutdown.
            return false;
        } catch (TimeoutException e) {
            Log.severe(() -> "Unable to finish synchronous calculations. If this message appears frequently please consider upgrading your server.");
        }
        return false;
    }

    public static PacketAdapterBuilder of(@NotNull Module module, @NotNull PacketTypeCommon... types)
    {
        return of(module, Set.of(types));
    }

    public static PacketAdapterBuilder of(@NotNull Module module, @NotNull Set<PacketTypeCommon> types)
    {
        Preconditions.checkNotNull(types, "Tried to create PacketAdapterBuilder with null types.");
        Preconditions.checkArgument(!types.isEmpty(), "Tried to create PacketAdapterBuilder without types.");
        return new PacketAdapterBuilder(module, Set.copyOf(types));
    }

    public PacketAdapterBuilder priority(PacketListenerPriority priority)
    {
        Preconditions.checkNotNull(priority, "Tried to set PacketAdapterBuilder ListenerPriority to null.");
        this.priority = priority;
        return this;
    }

    public PacketAdapterBuilder onReceiving(@NonNull BiConsumer<PacketReceiveEvent, User> onReceiving)
    {
        this.onReceiving = onReceiving;
        return this;
    }

    public PacketAdapterBuilder onSending(@NonNull BiConsumer<PacketSendEvent, User> onSending)
    {
        this.onSending = onSending;
        return this;
    }

    /**
     * This method does not guarantee a valid {@link User} exists and needs to be used for server join protocols.
     */
    public PacketAdapterBuilder onReceivingRaw(@NonNull Consumer<PacketReceiveEvent> onReceivingRaw)
    {
        this.onReceivingRaw = onReceivingRaw;
        return this;
    }

    /**
     * This method does not guarantee a valid {@link User} exists and needs to be used for server join protocols.
     */
    public PacketAdapterBuilder onSendingRaw(@NonNull Consumer<PacketSendEvent> onSendingRaw)
    {
        this.onSendingRaw = onSendingRaw;
        return this;
    }

    private void runPacketReceiveEventBiConsumer(PacketReceiveEvent event, BiConsumer<PacketReceiveEvent, User> biConsumer)
    {
        final User user = User.getUser(event);
        if (!User.isUserInvalid(user, module)) biConsumer.accept(event, user);
    }

    private void runPacketSendEventBiConsumer(PacketSendEvent event, BiConsumer<PacketSendEvent, User> biConsumer)
    {
        final User user = User.getUser(event);
        if (!User.isUserInvalid(user, module)) biConsumer.accept(event, user);
    }

    public PacketListenerCommon build()
    {
        // A built listener must keep its callbacks even if the builder is reused.
        final var onReceiving = this.onReceiving;
        final var onSending = this.onSending;
        final var onReceivingRaw = this.onReceivingRaw;
        final var onSendingRaw = this.onSendingRaw;

        final boolean hasReceive = onReceiving != null;
        final boolean hasSend = onSending != null;
        final boolean hasReceiveRaw = onReceivingRaw != null;
        final boolean hasSendRaw = onSendingRaw != null;
        Preconditions.checkArgument(hasReceive || hasSend || hasReceiveRaw || hasSendRaw, "Tried to create PacketAdapter without receiving or sending actions.");

        // Enumerate all the different possibilities for improved performance.
        if (hasReceive && hasSend && hasReceiveRaw && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasReceive && hasSend && hasReceiveRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasReceive && hasSend && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasReceive && hasSend) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasReceive && hasReceiveRaw && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                }
            };
        } else if (hasReceive && hasReceiveRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }
            };
        } else if (hasReceive && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                }
            };
        } else if (hasReceive) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketReceiveEventBiConsumer(event, onReceiving);
                }
            };
        } else if (hasSend && hasReceiveRaw && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasSend && hasReceiveRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasSend && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasSend) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    runPacketSendEventBiConsumer(event, onSending);
                }
            };
        } else if (hasReceiveRaw && hasSendRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                }

                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                }
            };
        } else if (hasReceiveRaw) {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketReceive(@NonNull PacketReceiveEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onReceivingRaw.accept(event);
                }
            };
        } else {
            return new PacketListenerAbstract(this.priority)
            {
                @Override
                public void onPacketSend(@NonNull PacketSendEvent event)
                {
                    if (!types.contains(event.getPacketType())) return;
                    onSendingRaw.accept(event);
                }
            };
        }
    }
}