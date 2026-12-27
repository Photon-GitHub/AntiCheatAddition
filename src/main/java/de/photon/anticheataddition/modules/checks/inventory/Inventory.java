package de.photon.anticheataddition.modules.checks.inventory;

import de.photon.anticheataddition.modules.ModuleLoader;
import de.photon.anticheataddition.modules.ViolationModule;
import de.photon.anticheataddition.user.User;
import de.photon.anticheataddition.user.data.batch.InventoryBatch;
import de.photon.anticheataddition.util.minecraft.tps.TPSProvider;
import de.photon.anticheataddition.util.minecraft.world.material.MaterialUtil;
import de.photon.anticheataddition.util.violationlevels.ViolationAggregation;
import de.photon.anticheataddition.util.violationlevels.ViolationManagement;
import de.photon.anticheataddition.util.violationlevels.threshold.ThresholdManagement;
import lombok.Getter;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.stream.Collectors;

public final class Inventory extends ViolationModule implements Listener
{
    public static final Inventory INSTANCE = new Inventory();
    public static final double MIN_TPS = 19.0D;
    public static final int TELEPORT_BYPASS_TIME = 900;
    public static final int WORLD_CHANGE_BYPASS_TIME = 2000;

    @Getter private final int maxPing = loadInt(".max_ping", 400);

    private Inventory()
    {
        super("Inventory", InventoryAverageHeuristic.INSTANCE,
              InventoryFrequency.INSTANCE,
              InventoryHit.INSTANCE,
              InventoryUseItem.INSTANCE,
              InventoryMove.INSTANCE,
              InventoryMultiInteraction.INSTANCE,
              InventoryPerfectExit.INSTANCE,
              InventoryRotation.INSTANCE,
              InventorySprinting.INSTANCE,
              InventoryStatistical.INSTANCE);
    }

    public static boolean teleportOrWorldChangeBypassed(User user)
    {
        return user.hasTeleportedRecently(TELEPORT_BYPASS_TIME) ||
               user.hasChangedWorldsRecently(WORLD_CHANGE_BYPASS_TIME);
    }

    public static boolean hasMinTPS()
    {
        return TPSProvider.INSTANCE.atLeastTPS(MIN_TPS);
    }

    private static boolean supportedClickType(ClickType type)
    {
        return switch (type) {
            case DROP, RIGHT, LEFT, SHIFT_LEFT, SHIFT_RIGHT -> true;
            default -> false;
        };
    }

    /**
     * Collects clicks before DataUpdaterEvents updates the previous material at LOW priority.
     * Empty slots count as misclicks. Repeated materials are skipped because shift-double-click
     * can generate several events for a single action.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryClick(InventoryClickEvent event)
    {
        final var user = User.getUser(event.getWhoClicked().getUniqueId());
        if (User.isUserInvalid(user, this)) return;

        // Consume the packet timestamp even for skipped clicks so it cannot be reused.
        final var timing = user.getData().object.inventoryTiming;
        final long arrival = timing.takeArrival(System.nanoTime());

        // Only consider normal inventory clicks.
        if (supportedClickType(event.getClick()) &&
            // Clearing the creative inventory can generate a lot of clicks at once.
            user.inAdventureOrSurvivalMode() &&
            // Low TPS can cause several clicks to be processed in quick succession.
            hasMinTPS()) {
            final var item = event.getCurrentItem();

            // Count clicks on empty slots as misclicks for the average heuristic.
            if (item == null || MaterialUtil.INSTANCE.isAir(item.getType())) {
                user.getData().counter.inventoryAverageHeuristicsMisclicks.increment();
            }
            // Shift-double-click can move several stacks of the same material in one action.
            else if (user.getData().object.lastMaterialClicked != item.getType() && event.getClickedInventory() != null) {
                user.getInventoryBatch().addDataPoint(InventoryBatch.InventoryClick.fromClickEvent(event, arrival, timing.getClickNumber()));
            }
        }
    }

    @Override
    protected ModuleLoader createModuleLoader()
    {
        return ModuleLoader.builder(this).batchProcessor(new InventoryBatchProcessor(this)).build();
    }

    @Override
    protected ViolationManagement createViolationManagement()
    {
        return new ViolationAggregation(this,
                                        ThresholdManagement.loadThresholds(this),
                                        this.getChildren().stream().filter(ViolationModule.class::isInstance).map(ViolationModule.class::cast).map(ViolationModule::getManagement).collect(Collectors.toUnmodifiableSet()));
    }
}
