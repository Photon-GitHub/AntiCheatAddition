package de.photon.anticheataddition.modules.checks.inventory;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import de.photon.anticheataddition.modules.ModuleLoader;
import de.photon.anticheataddition.modules.ViolationModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.batch.InventoryBatch.InventoryClick;
import de.photon.anticheataddition.util.protocol.PacketAdapterBuilder;
import de.photon.anticheataddition.util.violationlevels.Flag;
import de.photon.anticheataddition.util.violationlevels.ViolationLevelManagement;
import de.photon.anticheataddition.util.violationlevels.ViolationManagement;

import java.util.List;

/** Detects a fixed click delay with independently sampled uniform noise. */
public final class InventoryStatistical extends ViolationModule
{
    public static final InventoryStatistical INSTANCE = new InventoryStatistical();

    private long enabledAt;

    private InventoryStatistical()
    {
        super("Inventory.parts.Statistical");
    }

    @Override
    protected ModuleLoader createModuleLoader()
    {
        // Bukkit can process several packets in the same tick. Only capture arrival time here.
        // Leave permissions, inventory access and flagging on the server thread.
        return ModuleLoader.of(this, PacketAdapterBuilder.of(this, PacketType.Play.Client.CLICK_WINDOW)
                .priority(PacketListenerPriority.MONITOR)
                .onReceivingRaw(event -> {
                    if (event.isCancelled()) return;
                    final var uuid = event.getUser().getUUID();
                    if (uuid == null) return;
                    final var user = User.getUser(uuid);
                    if (user != null) user.getData().object.inventoryTiming.receive(System.nanoTime());
                }).build());
    }

    @Override
    protected void enable()
    {
        enabledAt = System.nanoTime();
    }

    @Override
    protected void disable()
    {
        for (User user : User.getUsersUnwrapped()) user.getData().object.inventoryTiming.reset();
    }

    /**
     * Only compare neighboring accepted clicks in the same top inventory. Keep all measured
     * delays, including the extremes that distinguish bounded noise from ordinary variation.
     */
    void checkDelays(User user, List<InventoryClick> batch)
    {
        if (!this.isEnabled()) return;
        final var timing = user.getData().object.inventoryTiming;
        if (User.isUserInvalid(user, this)) {
            timing.reset();
            return;
        }

        for (int i = 1; i < batch.size(); ++i) {
            final var previous = batch.get(i - 1);
            final var current = batch.get(i);
            // A partial batch can survive a module disable and re-enable.
            if (previous.arrivalNanos() - enabledAt < 0 || !previous.inventory().equals(current.inventory())) continue;
            // A filtered click in between would combine several delays into one long outlier.
            if (current.clickNumber() != previous.clickNumber() + 1) continue;
            // A single window provides weak evidence. Give more weight to a stable, repeated pattern.
            final int vl = switch (timing.record(previous.arrivalNanos(), current.arrivalNanos())) {
                case NONE -> 0;
                case INITIAL -> 10;
                case CONFIRMED -> 30;
            };
            if (vl > 0) {
                getManagement().flag(Flag.of(user)
                                         .setAddedVl(vl)
                                         .setDebug(() -> "Inventory-Debug | Player: " + user.getPlayer().getName() + " has uniformly distributed click delays. (VL: " + vl + ")"));
            }
        }
    }

    @Override
    protected ViolationManagement createViolationManagement()
    {
        return ViolationLevelManagement.builder(this)
                                       .emptyThresholdManagement()
                                       .withDecay(160, 1).build();
    }
}
